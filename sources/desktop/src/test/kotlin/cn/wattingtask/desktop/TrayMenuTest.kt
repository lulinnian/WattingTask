package cn.wattingtask.desktop

import java.awt.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.*
import kotlin.test.*

class TrayMenuTest {
    @Test fun renderAndInvoke() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        SwingUtilities.invokeAndWait {
            for (dark in listOf(false,true)) {
                val invoked=mutableListOf<TrayCommand>()
                val panel=trayContent(dark) { invoked.add(it) }
                panel.size=panel.preferredSize
                panel.doLayout()
                val image=BufferedImage(panel.width,panel.height,BufferedImage.TYPE_INT_RGB)
                val g=image.createGraphics()
                panel.printAll(g)
                g.dispose()
                val folder=File("build/preview").apply { mkdirs() }
                ImageIO.write(image,"png",File(folder,if(dark) "tray-dark.png" else "tray.png"))
                for(button in panel.components.filterIsInstance<JButton>()) {
                    assertEquals(-1,button.font.canDisplayUpTo(button.text))
                    assertTrue(button.width>=button.preferredSize.width)
                    button.doClick(0)
                }
                assertEquals(TrayCommand.entries.filter { it != TrayCommand.SYNC || cn.wattingtask.cloudSyncEnabled }, invoked)
            }
        }
    }
}

// Interactive comparison fixture. No database, global input or real tray commands.
fun main() = SwingUtilities.invokeLater {
    val frame=JFrame("WattingTask Tray QA")
    val label=JLabel("Right-click either icon",SwingConstants.CENTER)
    val legacy=java.awt.PopupMenu().apply { font=trayMenuFont() }
    for(cmd in TrayCommand.entries) {
        if(cmd==TrayCommand.EXIT) legacy.addSeparator()
        legacy.add(MenuItem(cmd.caption).apply { font=trayMenuFont() })
    }
    val old=JLabel("1.2.3",ImageIcon(appIcon()),SwingConstants.CENTER)
    old.add(legacy)
    old.addMouseListener(object: java.awt.event.MouseAdapter(){
        override fun mouseReleased(e: java.awt.event.MouseEvent) {
            if (SwingUtilities.isRightMouseButton(e)) legacy.show(old,e.x,e.y)
        }
    })
    val current=JLabel("1.2.4",ImageIcon(appIcon()),SwingConstants.CENTER)
    current.addMouseListener(TrayActions({true}) { label.text=it.name })
    frame.add(JPanel(GridLayout(1,2)).apply { add(old); add(current) })
    frame.add(label,BorderLayout.SOUTH)
    frame.defaultCloseOperation=JFrame.DISPOSE_ON_CLOSE
    frame.setSize(460,260)
    frame.setLocationRelativeTo(null)
    frame.isVisible=true
}
