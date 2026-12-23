package cn.wattingtask.desktop

import com.sun.jna.platform.win32.*
import java.lang.ref.Reference
import kotlin.concurrent.thread

// A top-level, never-shown window receives broadcasts that a message-only HWND misses.
internal class DesktopEvents(
    private val name: String = CLASS,
    private val ready: (WinDef.HWND?) -> Unit,
    private val changed: () -> Unit,
    private val open: () -> Unit
) : AutoCloseable {
    companion object {
        private const val CLASS = "WattingTask.Events.84703bf1"
        const val SHOW = 0x8001
        fun notifyExisting() {
            val win = User32.INSTANCE
            val target = win.FindWindow(CLASS, null) ?: return
            win.PostMessage(target, SHOW, WinDef.WPARAM(0), WinDef.LPARAM(0))
        }
    }
    @Volatile private var stopped = false
    @Volatile private var threadId = 0

    fun start() = thread(isDaemon = true, name = "WattingTask events") {
        try {
            val win = User32.INSTANCE
            val wc = WinUser.WNDCLASSEX().apply {
                hInstance = Kernel32.INSTANCE.GetModuleHandle(null)
                lpszClassName = name
                lpfnWndProc = WinUser.WindowProc { hwnd, msg, w, l ->
                    when (msg) {
                        SHOW -> { open(); WinDef.LRESULT(0) }
                        0x0010 -> WinDef.LRESULT(0) // WM_CLOSE: owned by the event loop
                        else -> {
                            // WM_TIMECHANGE, WM_SETTINGCHANGE, WM_THEMECHANGED, resume
                            if (msg == 0x001E || msg == 0x001A || msg == 0x031A ||
                                (msg == 0x0218 && w.toInt() in listOf(6, 7, 18))) changed()
                            win.DefWindowProc(hwnd, msg, w, l)
                        }
                    }
                }
            }
            check(win.RegisterClassEx(wc).toInt() != 0)
            try {
                val hwnd = checkNotNull(win.CreateWindowEx(0, name, "", 0, 0, 0, 0, 0,
                    null, null, wc.hInstance, null))
                try {
                    threadId = Kernel32.INSTANCE.GetCurrentThreadId()
                    ready(hwnd)
                    val msg = WinUser.MSG()
                    while (!stopped) {
                        val result = win.GetMessage(msg, null, 0, 0)
                        if (result == 0) break
                        check(result > 0)
                        win.DispatchMessage(msg)
                    }
                } finally {
                    threadId = 0
                    win.DestroyWindow(hwnd)
                }
            } finally {
                win.UnregisterClass(name, wc.hInstance)
                Reference.reachabilityFence(wc)
            }
        } catch (_: Exception) { ready(null) }
          catch (_: LinkageError) { ready(null) }
    }
    override fun close() {
        stopped = true
        val id = threadId
        if (id != 0) User32.INSTANCE.PostThreadMessage(id, 0x0012, WinDef.WPARAM(0), WinDef.LPARAM(0))
    }
}
