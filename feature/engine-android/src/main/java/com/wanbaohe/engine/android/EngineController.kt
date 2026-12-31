package com.wanbaohe.engine.android

import android.app.Activity
import android.view.Surface
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder

object EngineCommands {
    const val POINTER_DOWN = 1
    const val POINTER_MOVE = 2
    const val POINTER_UP = 3
    const val PAUSE = 4
    const val RESUME = 5
    const val RESET = 6
    const val GAME_SPECIFIC = 256
}

class EngineSnapshot(
    var sequence: Long,
    var eventSequence: Int,
    var eventStrength: Float,
    val integers: IntArray,
    val floats: FloatArray,
)

class EngineController(gameId: String) : Closeable {
    private var handle = EngineNative.nativeCreate(gameId)
    private val snapshotBuffer = ByteBuffer.allocateDirect(SNAPSHOT_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    private val reusableSnapshot = EngineSnapshot(
        sequence = 0L,
        eventSequence = 0,
        eventStrength = 0f,
        integers = IntArray(16),
        floats = FloatArray(16),
    )
    private val commandBuffer = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)

    init {
        require(handle != 0L) { "Unknown game: $gameId" }
    }

    fun dispatch(type: Int, payload: ByteArray? = null) {
        if (handle != 0L) EngineNative.nativeDispatchCommand(handle, type, payload)
    }

    fun dispatchPayload(type: Int, payload: ByteArray? = null) {
        if (handle != 0L) EngineNative.nativeDispatchPayload(handle, type, payload)
    }

    fun dispatchPointer(type: Int, normalizedX: Float, normalizedY: Float) {
        val payload = commandBuffer.apply {
            clear()
            putFloat(normalizedX)
            putFloat(normalizedY)
        }
        dispatch(type, payload.array())
    }

    fun setPaused(paused: Boolean) {
        if (handle != 0L) EngineNative.nativeSetPaused(handle, paused)
    }

    fun surfaceCreated(surface: Surface, activity: Activity?) {
        if (handle != 0L) EngineNative.nativeSurfaceCreated(handle, surface, activity)
    }

    fun surfaceChanged(width: Int, height: Int) {
        if (handle != 0L) EngineNative.nativeSurfaceChanged(handle, width, height)
    }

    fun surfaceDestroyed() {
        if (handle != 0L) EngineNative.nativeSurfaceDestroyed(handle)
    }

    fun readSnapshot(): EngineSnapshot? = readSnapshotIfChanged(lastSequence = -1L)

    fun readSnapshotIfChanged(lastSequence: Long): EngineSnapshot? {
        val currentHandle = handle
        if (currentHandle == 0L || !EngineNative.nativeReadSnapshot(currentHandle, snapshotBuffer)) {
            return null
        }
        val sequence = snapshotBuffer.getLong(0)
        if (sequence == lastSequence) return null
        reusableSnapshot.sequence = sequence
        reusableSnapshot.eventSequence = snapshotBuffer.getInt(8)
        reusableSnapshot.eventStrength = snapshotBuffer.getFloat(12)
        val ints = reusableSnapshot.integers
        val floats = reusableSnapshot.floats
        for (index in 0 until 16) {
            ints[index] = snapshotBuffer.getInt(16 + index * 4)
            floats[index] = snapshotBuffer.getFloat(80 + index * 4)
        }
        return reusableSnapshot
    }

    override fun close() {
        if (handle == 0L) return
        EngineNative.nativeSurfaceDestroyed(handle)
        EngineNative.nativeDestroy(handle)
        handle = 0L
    }

    private companion object {
        const val SNAPSHOT_BYTES = 144

        init {
            System.loadLibrary("onebox_engine")
        }
    }
}
