package cn.wattingtask.desktop

import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*

class KeyboardActivityTest {
    @Test fun windowsRegistrationAndNotification() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val registered = CountDownLatch(1)
        val animated = CountDownLatch(1)
        var threadId = 0
        val pet = PetBehaviorController().apply { options=PetOptions(keyboard=true) }
        val monitor = KeyboardActivity({
            pet.activity()
            if(pet.pose==Pose.TYPE) animated.countDown()
        }, { id -> threadId=id; registered.countDown() }, { registered.countDown() })
        try {
            monitor.start()
            assertTrue(registered.await(5,TimeUnit.SECONDS))
            assertNotEquals(0,threadId)
            // Exercise the native queue without sending keys to the user's active application.
            User32.INSTANCE.PostThreadMessage(threadId,0xFF,WinDef.WPARAM(0),WinDef.LPARAM(0))
            assertTrue(animated.await(2,TimeUnit.SECONDS))
        } finally { monitor.stop() }
    }
}
