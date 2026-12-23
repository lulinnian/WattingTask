package cn.wattingtask.desktop

import cn.wattingtask.*
import com.sun.jna.platform.win32.*
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlin.test.*

class SchedulerTest {
    @Test fun noPollingWhenEmptyOrScheduled() = runBlocking {
        val store = Store.memory()
        var checks = 0
        val scheduler = ReminderScheduler(store, onTime = { checks++ }) { _, _ -> fail("Too early") }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { scheduler.run() }
        try {
            assertFalse(scheduler.waitingForAlarm)
            store.add("future", now() + 45L * DAY * MINUTE)
            withTimeout(2000) { while (!scheduler.waitingForAlarm) yield() }
            val before = checks
            delay(2700)
            assertEquals(before,checks)
            store.complete(store.current.active().single())
            withTimeout(2000) { while (scheduler.waitingForAlarm) yield() }
        } finally { job.cancelAndJoin() }
    }

    @Test fun emptyThenEarlierAndBatch() = runBlocking {
        val store = Store.memory()
        val delivered = Channel<List<Item>>(Channel.UNLIMITED)
        val scheduler = ReminderScheduler(store) { items, _ -> delivered.trySend(items) }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { scheduler.run() }
        try {
            val later = store.add("later", now()+MINUTE)
            yield()
            val at = now()+350
            val first = store.add("A", at)
            val second = store.add("B", at)
            val stale = store.add("remove", at-50)
            store.remove(store.current.items.getValue(stale))
            val changed = store.add("changed", at-50)
            store.snooze(store.current.items.getValue(changed), 10)
            val batch = withTimeout(2000) { delivered.receive() }
            assertTrue(now() >= at)
            assertEquals(setOf(first,second), batch.map { it.id }.toSet())
            assertEquals(setOf(first,second),store.current.alerts.keys)
            store.complete(store.current.items.getValue(later))
            scheduler.reschedule()
            yield()
            assertTrue(delivered.tryReceive().isFailure)
        } finally { job.cancelAndJoin() }
    }

    @Test fun resumeAndClockChange() = runBlocking {
        var time = 1800000000000L
        val store = Store.memory { time }
        val target = time + 10*MINUTE
        store.add("clock",target)
        val received = Channel<Long>(Channel.UNLIMITED)
        val scheduler = ReminderScheduler(store,{time}) { _, _ -> received.trySend(time) }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { scheduler.run() }
        try {
            time -= MINUTE
            scheduler.reschedule()
            yield()
            assertTrue(received.tryReceive().isFailure)
            time = target + MINUTE
            scheduler.reschedule()
            assertEquals(time,withTimeout(2000) { received.receive() })
            scheduler.reschedule()
            yield()
            assertTrue(received.tryReceive().isFailure)
        } finally { job.cancelAndJoin() }
    }

    @Test fun mixedDelivery() = runBlocking {
        var t=1800000000000L
        val store=Store.memory { t }
        val id=store.createList("出门",0,"钥匙")
        store.planList(id,t+MINUTE)
        store.add("普通待办",t+MINUTE)
        val deliveries=mutableListOf<String>()
        val scheduler=ReminderScheduler(store,{t}) { items, lists ->
            deliveries += items.single().title
            deliveries += lists.single().name
        }
        val job=launch(start=CoroutineStart.UNDISPATCHED){scheduler.run()}
        try {
            t+=MINUTE
            scheduler.reschedule()
            withTimeout(2000){while(deliveries.size<2)yield()}
            assertEquals(listOf("普通待办","出门"),deliveries)
            assertNull(store.current.nextListAlarm())
            assertEquals(1,store.current.alerts.size)
        } finally {job.cancelAndJoin()}
    }

    @Test fun nativeEvents() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val handles = LinkedBlockingQueue<WinDef.HWND>()
        val events = LinkedBlockingQueue<String>()
        val listener = DesktopEvents("WattingTask.Test." + uuid(),
            { if (it != null) handles.add(it) }, { events.add("changed") }, { events.add("open") })
        val thread = listener.start()
        try {
            val hwnd = assertNotNull(handles.poll(5,TimeUnit.SECONDS))
            for (msg in listOf(0x001E,0x001A,0x031A,0x0218,DesktopEvents.SHOW)) {
                // WM_SETTINGCHANGE can carry a pointer and must be sent synchronously.
                if (msg == DesktopEvents.SHOW)
                    User32.INSTANCE.PostMessage(hwnd,msg,WinDef.WPARAM(0),WinDef.LPARAM(0))
                else User32.INSTANCE.SendMessage(hwnd,msg,WinDef.WPARAM(18),WinDef.LPARAM(0))
                assertEquals(if(msg == DesktopEvents.SHOW) "open" else "changed",events.poll(2,TimeUnit.SECONDS), "message $msg")
            }
        } finally { listener.close(); thread.join(2000) }
        assertFalse(thread.isAlive)
    }
}
