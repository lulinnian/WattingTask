package cn.wattingtask.desktop

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.wattingtask.ui.*

interface FloatingCharacter {
    @Composable fun Draw(open: Int, expired: Int, celebration: Boolean, pulse: Boolean)
}

object CheckmarkBall : FloatingCharacter {
    @Composable override fun Draw(open: Int, expired: Int, celebration: Boolean, pulse: Boolean) {
        val scale = remember { Animatable(1f) }
        LaunchedEffect(celebration, pulse) {
            if (celebration || pulse) repeat(if (celebration) 2 else 3) {
                scale.animateTo(1.10f, tween(240))
                scale.animateTo(1f, tween(240))
            }
            scale.snapTo(1f)
        }
        val count = if (expired > 0) expired else open
        val color = when {
            expired > 0 -> Color(0xFFCC5928)
            open > 0 -> Accent
            else -> Accent
        }
        Box(Modifier.fillMaxSize(),contentAlignment = Alignment.Center) {
            Box(Modifier.scale(scale.value).size(54.dp).clip(CircleShape).background(Paper),
                contentAlignment = Alignment.Center) { Logo(49,color) }
            if (count > 0) Box(Modifier.align(Alignment.TopEnd).padding(2.dp).clip(CircleShape)
                .background(Paper).size(24.dp),contentAlignment = Alignment.Center) {
                Label(if (count > 99) "99+" else count.toString(),color = color,size = 12,bold = true)
            }
        }
    }
}

@Composable fun StaticCat(size: Int, open: Int, expired: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Cat("daily", size)
        val count = if (expired > 0) expired else open
        if (count > 0) Box(Modifier.align(Alignment.TopEnd).padding(2.dp).clip(CircleShape)
            .background(if (expired > 0) Orange else Accent).size(22.dp), contentAlignment = Alignment.Center) {
            Label(if (count > 99) "99+" else count.toString(), color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary, size = 11, bold = true)
        }
    }
}
