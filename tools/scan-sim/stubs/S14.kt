package com.swordfish.lemuroid.common.kotlin
import java.io.InputStream
import java.util.zip.*
fun InputStream.calculateCrc32():String=use{val c=CRC32();val b=ByteArray(16384);while(true){val r=it.read(b);if(r<0)break;c.update(b,0,r)};c.value.toStringCRC32()}
