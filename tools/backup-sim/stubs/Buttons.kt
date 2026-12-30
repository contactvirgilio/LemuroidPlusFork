package com.swordfish.lemuroid.app.shared.input
object ButtonMapping { private fun f(c: android.content.Context) = java.io.File(c.filesDir, "button_mapping.properties"); fun export(c: android.content.Context) = f(c).takeIf { it.isFile }?.readBytes() ?: ByteArray(0); fun import(c: android.content.Context, d: ByteArray) = f(c).writeBytes(d) }
