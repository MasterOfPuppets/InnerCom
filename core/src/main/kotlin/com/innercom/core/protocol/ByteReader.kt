package com.innercom.core.protocol

/** Big-endian reader over the first [length] bytes of [data]. */
internal class ByteReader(
    private val data: ByteArray,
    private val length: Int,
) {

    private var position = 0

    fun readUnsignedByte(): Int {
        requireAvailable(1)
        return data[position++].toInt() and 0xFF
    }

    fun readUnsignedShort(): Int = (readUnsignedByte() shl 8) or readUnsignedByte()

    fun readInt(): Int = (readUnsignedShort() shl 16) or readUnsignedShort()

    fun readLong(): Long = (readInt().toLong() shl 32) or (readInt().toLong() and 0xFFFFFFFFL)

    fun readBytes(count: Int): ByteArray {
        requireAvailable(count)
        val bytes = data.copyOfRange(position, position + count)
        position += count
        return bytes
    }

    private fun requireAvailable(count: Int) {
        if (position + count > length) throw TruncatedPacketException()
    }
}

internal class TruncatedPacketException : Exception("Packet ended before all fields were read")
