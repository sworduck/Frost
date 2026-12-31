package org.snowdial.frost

import java.io.DataInputStream
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64

// Some Android media providers expose Vorbis comments but omit embeddedPicture.
// Strip Ogg page headers before reading the length-prefixed comment packet.
internal fun oggPicture(input:InputStream):ByteArray? {
    val stream=DataInputStream(input.buffered())
    val packet=ByteArrayOutputStream()
    val header=ByteArray(27)
    val part=ByteArray(255)
    val prefix="METADATA_BLOCK_PICTURE="
    repeat(160) {
        stream.readFully(header)
        if(String(header,0,4,Charsets.US_ASCII)!="OggS") return null
        val sizes=ByteArray(header[26].toInt() and 255)
        stream.readFully(sizes)
        for(size in sizes) {
            val n=size.toInt() and 255
            stream.readFully(part,0,n)
            packet.write(part,0,n)
            if(packet.size()>8*1024*1024) return null
            if(n==255) continue
            val bytes=packet.toByteArray()
            packet.reset()
            val offset=when {
                bytes.size>=7 && bytes[0]==3.toByte() && String(bytes,1,6)=="vorbis" -> 7
                bytes.size>=8 && String(bytes,0,8)=="OpusTags" -> 8
                else -> continue
            }
            val tags=ByteBuffer.wrap(bytes,offset,bytes.size-offset).order(ByteOrder.LITTLE_ENDIAN)
            fun skip(buf:ByteBuffer,len:Int) {
                require(len in 0..buf.remaining())
                buf.position(buf.position()+len)
            }
            skip(tags,tags.int)
            repeat(tags.int.coerceIn(0,10000)) {
                val len=tags.int
                require(len in 0..tags.remaining())
                if (len>prefix.length && String(bytes,tags.position(),prefix.length).equals(prefix,true)) {
                    skip(tags,prefix.length)
                    val value=ByteArray(len-prefix.length)
                    tags.get(value)
                    val block=ByteBuffer.wrap(Base64.getDecoder().decode(value))
                    skip(block,4)
                    skip(block,block.int)
                    skip(block,block.int)
                    skip(block,16)
                    val length=block.int
                    require(length in 1..block.remaining())
                    return ByteArray(length).also { block.get(it) }
                }
                skip(tags,len)
            }
            return null
        }
    }
    return null
}
