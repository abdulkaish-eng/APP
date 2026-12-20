package com.example.audio

import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper

/**
 * Hardware MIDI controller integration using Android MidiManager.
 * Automatically detects connected DJ controllers and maps standard CC / Note messages
 * (crossfader, deck volume, 3-band EQ, play/pause, sync).
 */
class MidiControllerManager(
    private val context: Context,
    private val onDevicesChanged: (List<String>) -> Unit,
    private val onCrossfader: (Float) -> Unit,
    private val onVolume: (DeckId, Float) -> Unit,
    private val onEqLow: (DeckId, Float) -> Unit,
    private val onEqMid: (DeckId, Float) -> Unit,
    private val onEqHigh: (DeckId, Float) -> Unit,
    private val onTogglePlay: (DeckId) -> Unit,
    private val onSync: (DeckId) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var midiManager: MidiManager? = null
    private val openDevices = mutableListOf<MidiDevice>()
    private val deviceNames = mutableMapOf<Int, String>()

    private val receiver = object : MidiReceiver() {
        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            if (count < 3) return
            val status = msg[offset].toInt() and 0xFF
            val type = status and 0xF0
            val channel = status and 0x0F
            val data1 = msg[offset + 1].toInt() and 0x7F
            val data2 = msg[offset + 2].toInt() and 0x7F
            val norm = data2 / 127f

            when (type) {
                0xB0 -> { // Control Change
                    when {
                        data1 == 0x08 || data1 == 0x0A -> onCrossfader((norm * 2f) - 1f)
                        channel == 0 && data1 == 0x07 -> onVolume(DeckId.A, norm)
                        channel == 1 && data1 == 0x07 -> onVolume(DeckId.B, norm)
                        channel == 0 && data1 == 0x10 -> onEqLow(DeckId.A, (norm * 2f) - 1f)
                        channel == 0 && data1 == 0x11 -> onEqMid(DeckId.A, (norm * 2f) - 1f)
                        channel == 0 && data1 == 0x12 -> onEqHigh(DeckId.A, (norm * 2f) - 1f)
                        channel == 1 && data1 == 0x10 -> onEqLow(DeckId.B, (norm * 2f) - 1f)
                        channel == 1 && data1 == 0x11 -> onEqMid(DeckId.B, (norm * 2f) - 1f)
                        channel == 1 && data1 == 0x12 -> onEqHigh(DeckId.B, (norm * 2f) - 1f)
                    }
                }
                0x90 -> { // Note On
                    if (data2 > 0) {
                        when (data1) {
                            0x0B -> onTogglePlay(DeckId.A)
                            0x0C -> onTogglePlay(DeckId.B)
                            0x58 -> onSync(DeckId.A)
                            0x59 -> onSync(DeckId.B)
                        }
                    }
                }
            }
        }
    }

    private val callback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            attachDevice(device)
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            deviceNames.remove(device.id)
            mainHandler.post { onDevicesChanged(deviceNames.values.toList()) }
        }
    }

    fun start() {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI)) {
            onDevicesChanged(emptyList())
            return
        }
        val manager = context.getSystemService(Context.MIDI_SERVICE) as? MidiManager ?: return
        midiManager = manager
        manager.registerDeviceCallback(callback, mainHandler)
        @Suppress("DEPRECATION")
        manager.devices.forEach { attachDevice(it) }
        onDevicesChanged(deviceNames.values.toList())
    }

    private fun attachDevice(info: MidiDeviceInfo) {
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?: info.properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
            ?: "MIDI Device ${info.id}"
        deviceNames[info.id] = name
        mainHandler.post { onDevicesChanged(deviceNames.values.toList()) }

        midiManager?.openDevice(info, { device ->
            if (device != null) {
                openDevices.add(device)
                for (i in 0 until info.outputPortCount) {
                    runCatching { device.openOutputPort(i)?.connect(receiver) }
                }
            }
        }, mainHandler)
    }

    fun release() {
        runCatching { midiManager?.unregisterDeviceCallback(callback) }
        openDevices.forEach { runCatching { it.close() } }
        openDevices.clear()
        deviceNames.clear()
    }
}
