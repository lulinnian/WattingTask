@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
package cn.wattingtask.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.toComposeEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.text.font.FontFamily
import cn.wattingtask.*
import cn.wattingtask.ui.*
import java.awt.event.KeyEvent
import java.io.File
import kotlin.test.*
import kotlinx.coroutines.flow.MutableStateFlow

class ComposerTest {
    @Test fun addFromBottom() = checkComposer(false, false, 568, "")
    @Test fun mobileAddFromBottom() = checkComposer(true, false, 800, "mobile-")
    @Test fun quickAddFromBottom() = checkComposer(true, true, 495, "quick-")

    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun checkComposer(mobile: Boolean, quick: Boolean, height: Int, prefix: String) {
        val store = Store.memory()
        val vault = object : Vault {
            override fun read(): SyncLogin? = null
            override fun save(login: SyncLogin?) = Unit
        }
        val ports = Ports(store,SyncEngine(store,vault),{},{},{},{},MutableStateFlow(""),mobile = mobile)
        val scene = ImageComposeScene(width = 394, height = height) {
            TaskTheme(FontFamily("Microsoft YaHei UI"), dark = !mobile) { Panel(ports, quick) }
        }
        val dir = File("build/preview").apply { mkdirs() }
        var time = 0L
        fun tick(name: String? = null) {
            time += 16_000_000L
            scene.render(time).use { if(name!=null) File(dir,"$prefix$name.png").writeBytes(it.encodeToData()!!.bytes) }
        }
        fun click(x: Float, y: Float) {
            scene.sendPointerEvent(PointerEventType.Press, Offset(x,y))
            scene.sendPointerEvent(PointerEventType.Release, Offset(x,y))
            tick()
        }
        try {
            repeat(4) { tick() }
            // The local-only phone footer contains just a label, without an action button.
            val footerShift = if (mobile && !quick && !cloudSyncEnabled) 21f else 0f
            click(100f,height - 118f + footerShift)
            val source=java.awt.Canvas()
            for(ch in "Test") {
                scene.sendKeyEvent(KeyEvent(source,KeyEvent.KEY_TYPED,0,0,KeyEvent.VK_UNDEFINED,ch).toComposeEvent())
                tick()
            }
            tick("typed")
            click(325f,height - 71f + footerShift)
            repeat(4) { tick() }
            tick("entering")
            repeat(25) { tick() }
            tick("added")
            assertEquals("Test",store.current.active().single().title)
            // Sample the interior of the new card, away from text and the blinking caret.
            fun card(name: String) = javax.imageio.ImageIO.read(File(dir,"$prefix$name.png"))
                .getRGB(250, if (quick) 120 else 161)
            assertNotEquals(card("entering"), card("added"))
            val original = store.current.active().single().due
            click(110f, if (quick) 120f else 161f)
            tick("task-editor")
            click(115f, 200f)
            tick("task-calendar")
            click(345f, 86f)
            click(70f, height - 32f)
            click(160f, 286f)
            repeat(5) { tick() }
            assertEquals(original, store.current.active().single().due)
            click(110f, if (quick) 120f else 161f)
            tick()
            click(115f, 200f)
            tick()
            click(345f, 86f)
            tick()
            click(248f, height - 32f)
            tick()
            click(160f, 286f)
            repeat(5) { tick() }
            assertEquals(localTime(original).plusMonths(1).withSecond(0).withNano(0).toInstant().toEpochMilli(),
                store.current.active().single().due)
        } finally { scene.close() }
    }
}

