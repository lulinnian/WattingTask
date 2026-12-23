package cn.wattingtask.desktop

import com.sun.jna.*
import com.sun.jna.platform.win32.*
import com.sun.jna.win32.StdCallLibrary
import javax.swing.SwingUtilities
import kotlin.concurrent.thread

private interface RawDevices : StdCallLibrary {
    fun RegisterRawInputDevices(devices: Pointer, count: Int, size: Int): Boolean
}

// A message-only window subscribes to the keyboard device class. We only count WM_INPUT
// arrivals, never request the raw packet, key code, window title or character data.
class KeyboardActivity(private val pulse: () -> Unit, private val ready: (Int) -> Unit, private val unavailable: () -> Unit) {
    private companion object { val registration = Any() }
    @Volatile private var stopped = false
    @Volatile private var id = 0
    fun start() {
        thread(isDaemon=true,name="WattingTask activity") {
            synchronized(registration) {
            if(stopped) return@thread
            try {
                val api=Native.load("user32",RawDevices::class.java)
                val win=User32.INSTANCE
                val target=win.CreateWindowEx(0,"STATIC","",0,0,0,0,0,
                    WinDef.HWND(Pointer.createConstant(-3L)),null,null,null) ?: error("No message window")
                try {
                    Memory(8L+Native.POINTER_SIZE).use { device ->
                        device.setShort(0,1)
                        device.setShort(2,6)
                        device.setInt(4,0x100) // RIDEV_INPUTSINK
                        device.setPointer(8,target.pointer)
                        check(api.RegisterRawInputDevices(device,1,device.size().toInt()))
                        try {
                            id=Kernel32.INSTANCE.GetCurrentThreadId()
                            SwingUtilities.invokeLater { if(!stopped) ready(id) }
                            val msg=WinUser.MSG()
                            while(!stopped) {
                                val result=win.GetMessage(msg,null,0,0)
                                if(result==0) break
                                check(result>0)
                                if(msg.message==0xFF) SwingUtilities.invokeLater { if(!stopped) pulse() }
                                win.DispatchMessage(msg)
                            }
                        } finally {
                            id=0
                            device.setInt(4,1) // RIDEV_REMOVE
                            device.setPointer(8,null)
                            api.RegisterRawInputDevices(device,1,device.size().toInt())
                        }
                    }
                } finally { win.DestroyWindow(target) }
            } catch (_: Exception) { failed() } catch (_: LinkageError) { failed() }
            }
        }
    }
    private fun failed() { SwingUtilities.invokeLater { if(!stopped) unavailable() } }
    fun stop() {
        stopped=true
        val target=id
        if(target!=0) User32.INSTANCE.PostThreadMessage(target,0x12,WinDef.WPARAM(0),WinDef.LPARAM(0))
    }
}


