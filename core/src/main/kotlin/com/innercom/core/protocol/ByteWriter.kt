package com.innercom.core.protocol

/** Big-endian writer, kept free of java.nio so the module stays multiplatform-ready. */
internal class ByteWriter(initialCapacity: Int = DEFAULT_CAPACITY) {

    private var buffer = ByteArray(initialCapacity)
    private var size = 0

    fun writeByte(value: Int) {
        ensureCapacity(1)
        buffer[size++] = value.toByte()
    }

    fun writeShort(value: Int) {
        writeByte(value ushr 8)
        writeByte(value)
    }

    fun writeInt(value: Int) {
        writeShort(value ushr 16)
        writeShort(value)
    }

    fun writeLong(value: Long) {
        writeInt((value ushr 32).toInt())
        writeInt(value.toInt())
    }

    fun writeBytes(bytes: ByteArray) {
        ensureCapacity(bytes.size)
        bytes.copyInto(buffer, destinationOffset = size)
        size += bytes.size
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)

    private fun ensureCapacity(extra: Int) {
        val required = size + extra
        if (required <= buffer.size) return
        buffer = buffer.copyOf(maxOf(buffer.size * 2, required))
    }

    private companion object {
        const val DEFAULT_CAPACITY = 64
    }
}
