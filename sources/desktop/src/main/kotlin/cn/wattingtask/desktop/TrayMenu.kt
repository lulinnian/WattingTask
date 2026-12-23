package cn.wattingtask.desktop

import java.awt.*
import java.awt.event.*
import javax.swing.*
import cn.wattingtask.cloudSyncEnabled

internal enum class TrayCommand(val caption: String) {
    OPEN("打开待办"), VISIBILITY("隐藏 / 显示桌面助手"), SYNC("立即同步"), EXIT("退出 $APP_DISPLAY_NAME")
}

// Draw with Java2D. The Windows AWT MenuItem peer can ignore a working Chinese font.
internal fun trayContent(dark: Boolean, invoke: (TrayCommand) -> Unit): JPanel {
    val paper = Color(if (dark) 0x292A34 else 0xFFFBF5)
    val ink = Color(if (dark) 0xFFF3E6 else 0x50382C)
    val hover = Color(if (dark) 0x49404A else 0xF3E2CE)
    val line = Color(if (dark) 0x54535B else 0xE3CFB9)
    val font = trayMenuFont()
    val panel = JPanel(GridBagLayout()).apply {
        background = paper
        border = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(line),
            BorderFactory.createEmptyBorder(5,5,5,5))
    }
    val cell = GridBagConstraints().apply { gridx=0; fill=GridBagConstraints.HORIZONTAL; weightx=1.0 }
    val buttons = mutableListOf<JButton>()
    for (cmd in TrayCommand.entries) {
        if (cmd == TrayCommand.SYNC && !cloudSyncEnabled) continue
        if (cmd == TrayCommand.EXIT) {
            panel.add(JPanel().apply { background=line; preferredSize=Dimension(1,1) },
                (cell.clone() as GridBagConstraints).apply { insets=Insets(4,6,4,6) })
        }
        val button = JButton(cmd.caption).apply {
            this.font=font
            horizontalAlignment=SwingConstants.LEFT
            foreground=ink
            background=paper
            isContentAreaFilled=false
            isOpaque=true
            isFocusPainted=false
            isRolloverEnabled=true
            border=BorderFactory.createEmptyBorder(7,13,7,22)
            fun highlight() { background=if (model.isRollover || hasFocus()) hover else paper }
            model.addChangeListener { highlight() }
            addFocusListener(object: FocusAdapter() {
                override fun focusGained(e: FocusEvent) = highlight()
                override fun focusLost(e: FocusEvent) = highlight()
            })
            addActionListener { invoke(cmd) }
            addKeyListener(object: KeyAdapter() {
                override fun keyPressed(e: KeyEvent) {
                    when(e.keyCode) {
                        KeyEvent.VK_DOWN -> buttons[(cmd.ordinal+1)%buttons.size].requestFocusInWindow()
                        KeyEvent.VK_UP -> buttons[(cmd.ordinal+buttons.size-1)%buttons.size].requestFocusInWindow()
                        KeyEvent.VK_ENTER -> doClick(0)
                    }
                }
            })
        }
        buttons.add(button)
        panel.add(button,cell)
    }
    return panel
}

internal class TrayActions(private val dark: () -> Boolean, private val select: (TrayCommand)->Unit) : MouseAdapter() {
    private var menu: JDialog? = null
    fun close() { menu?.dispose(); menu=null }
    override fun mouseReleased(e: MouseEvent) {
        if (e.button != MouseEvent.BUTTON3 && !e.isPopupTrigger) return
        val cursor=MouseInfo.getPointerInfo().location
        close()
        val popup=JDialog(null as Frame?, "$APP_DISPLAY_NAME · 托盘菜单", false)
        menu=popup
        popup.isUndecorated=true
        popup.isAlwaysOnTop=true
        popup.defaultCloseOperation=WindowConstants.DISPOSE_ON_CLOSE
        popup.contentPane=trayContent(dark()) { command ->
            popup.dispose()
            SwingUtilities.invokeLater { select(command) }
        }
        popup.rootPane.registerKeyboardAction({ popup.dispose() },KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),
            JComponent.WHEN_IN_FOCUSED_WINDOW)
        popup.addWindowFocusListener(object: WindowAdapter() {
            override fun windowLostFocus(e: WindowEvent) { popup.dispose() }
        })
        popup.pack()
        val area=workArea(cursor)
        val x=cursor.x.coerceIn(area.x, maxOf(area.x,area.x+area.width-popup.width))
        val y=if(cursor.y-popup.height>=area.y) cursor.y-popup.height else area.y
        popup.setLocation(x,y)
        popup.isVisible=true
        popup.toFront()
        popup.requestFocus()
    }
}
