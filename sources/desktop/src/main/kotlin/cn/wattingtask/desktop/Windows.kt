package cn.wattingtask.desktop

import cn.wattingtask.*
import com.sun.jna.platform.win32.*
import java.awt.*
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.*
import java.util.Properties
import javax.swing.SwingUtilities
import kotlinx.serialization.encodeToString
import kotlin.concurrent.thread

class WindowsVault(private val file: File) : Vault {
    override fun read(): SyncLogin? = if (!file.exists()) null else wire.decodeFromString<SyncLogin>(
        Crypt32Util.cryptUnprotectData(file.readBytes()).decodeToString())
    override fun save(login: SyncLogin?) {
        if (login == null) Files.deleteIfExists(file.toPath())
        else {
            val temp = Files.createTempFile(file.parentFile.toPath(),"credentials",".tmp")
            Files.write(temp, Crypt32Util.cryptProtectData(wire.encodeToString(login).toByteArray()))
            Files.move(temp,file.toPath(), StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)
        }
    }
}

class Preferences(private val file: File) {
    private val props = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
    fun number(name: String, default: Int) = props.getProperty(name)?.toIntOrNull() ?: default
    fun set(vararg values: Pair<String,Int>) {
        for ((key,n) in values) props.setProperty(key, n.toString())
        file.outputStream().use { props.store(it, "WattingTask") }
    }
}

private const val RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
private const val NAME = "WattingTask"
private val exePath = ProcessHandle.current().info().command().orElse("")
fun isPackaged() = exePath.endsWith("WattingTask.exe",true)
fun isStartup() = isPackaged() && runCatching {
    Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER,RUN_KEY,NAME) == "\"$exePath\""
}.getOrDefault(false)
// Called exclusively by a user click in Settings. No startup registration on install.
fun setStartup(enable: Boolean) {
    check(isPackaged())
    if (enable) Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER,RUN_KEY,NAME,"\"$exePath\"")
    else if (isStartup()) Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER,RUN_KEY,NAME)
}

class Shortcut(private val open: () -> Unit) {
    private var threadId = 0
    fun bind(key: Int, report: (Boolean) -> Unit) {
        release()
        if (key == 0) return
        thread(isDaemon = true, name = "WattingTask shortcut") {
            val win = User32.INSTANCE
            val id = Kernel32.INSTANCE.GetCurrentThreadId()
            val msg = WinUser.MSG()
            win.PeekMessage(msg,null,0,0,0)
            val registered = win.RegisterHotKey(null, 1, 0x4000 or 0x0001 or 0x0004, key)
            SwingUtilities.invokeLater { report(registered) }
            if (!registered) return@thread
            threadId = id
            try {
                while (win.GetMessage(msg, null, 0, 0) > 0) {
                    if (msg.message == 0x0312) SwingUtilities.invokeLater(open)
                }
            } finally { win.UnregisterHotKey(null, 1) }
        }
    }
    fun release() {
        if (threadId != 0) User32.INSTANCE.PostThreadMessage(threadId, 0x0012, WinDef.WPARAM(0), WinDef.LPARAM(0))
        threadId = 0
    }
}

fun appIcon(): BufferedImage = javax.imageio.ImageIO.read(Preferences::class.java.getResource("/cat_daily.png"))

fun windowsDark() = runCatching {
    Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER,
        "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", "AppsUseLightTheme") == 0
}.getOrDefault(false)

fun workArea(point: Point): Rectangle {
    val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val config = env.screenDevices.map { it.defaultConfiguration }.firstOrNull { it.bounds.contains(point) }
        ?: env.defaultScreenDevice.defaultConfiguration
    val b = config.bounds
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(config)
    return Rectangle(b.x+insets.left,b.y+insets.top,b.width-insets.left-insets.right,b.height-insets.top-insets.bottom)
}

// Resolve the menu font separately from Compose.
internal fun trayMenuFont(): Font {
    val labels = TrayCommand.entries.joinToString(" ") { it.caption }
    val system = Toolkit.getDefaultToolkit().getDesktopProperty("win.menu.font") as? Font
    val size = maxOf(13, system?.size ?: 13)
    val preferred = listOf("Microsoft YaHei UI", "Microsoft YaHei", "DengXian", "SimSun",
        "Microsoft JhengHei UI", "Noto Sans CJK SC", "Source Han Sans SC")
    val families = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(java.util.Locale.ENGLISH)
    return (preferred.asSequence() + families.asSequence())
        .filter { name -> families.any { it.equals(name, ignoreCase = true) } }
        .map { Font(it, Font.PLAIN, size) }
        .firstOrNull { it.canDisplayUpTo(labels) == -1 }
        ?: Font(Font.DIALOG, Font.PLAIN, size)
}

