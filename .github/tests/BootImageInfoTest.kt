package com.xflasher.app

import java.nio.ByteBuffer
import java.nio.ByteOrder

// Synthetic headers only. No device, root or partition access.
fun main() {
    for (version in 0..4) {
        val header = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        header.put("ANDROID!".toByteArray())
        header.putInt(40, version)
        header.putInt(8, 4096)
        header.putInt(36, 2048)
        check(BootImageInfo.payloadOffset(header.array()) == if (version >= 3) 4096L else 2048L)
        header.putInt(8, 0)
        check(BootImageInfo.payloadOffset(header.array()) == null)
        header.putInt(if (version >= 3) 12 else 16, 1024)
        check(BootImageInfo.payloadOffset(header.array()) != null)
        header.putInt(40, 99)
        check(BootImageInfo.payloadOffset(header.array()) == null)
    }
    check(BootImageInfo.payloadOffset(ByteArray(64)) == null)
    check(BootImageInfo.payloadOffset(ByteArray(8)) == null)
    check(BootImageInfo.compression(byteArrayOf(2, 33, 76, 24)) == "lz4_legacy")
    check(BootImageInfo.compression(byteArrayOf(4, 34, 77, 24)) == "lz4")
    check(BootImageInfo.compression(byteArrayOf(31, -117)) == "gzip")
    check(BootImageInfo.compression(ByteArray(64)) == null)
}
