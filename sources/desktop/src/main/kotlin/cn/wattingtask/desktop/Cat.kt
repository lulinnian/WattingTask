package cn.wattingtask.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp

@Composable fun Cat(face: String, size: Int) {
    val bitmap = remember(face) {
        val bytes = Appearance::class.java.getResourceAsStream("/cat_$face.png")!!.use { it.readBytes() }
        org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }
    Image(bitmap, "小黑猫", Modifier.size(size.dp))
}
