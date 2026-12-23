package cn.wattingtask

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString

private class FakeCloud : SyncProvider {
    val headers = mutableMapOf<String,Head>()
    val blocks = mutableMapOf<Pair<String,Long>,Block>()
    var fail = false
    override suspend fun heads() = headers.values.toList()
    override suspend fun block(device: String, index: Long) = blocks.getValue(device to index)
    override suspend fun send(device: String, index: Long, data: Block) { blocks[device to index] = data }
    override suspend fun publish(head: Head) {
        if (fail) throw IOException("interrupted")
        headers[head.device] = head
    }
}

class TaskTest {
    @Test fun localOnlySkipsSavedCredentials() = runBlocking {
        if (cloudSyncEnabled) return@runBlocking
        val store = Store.memory()
        store.update { it.copy(accountHash = "previous-account") }
        val engine = SyncEngine(store, object : Vault {
            override fun read(): SyncLogin? = fail("Unexpected credential read")
            override fun save(login: SyncLogin?) = fail("Unexpected credential write")
        })
        store.add("本地提醒")
        assertTrue(engine.run())
        assertTrue(engine.run(force = true))
        assertEquals("previous-account", store.current.accountHash)
        assertEquals("本地提醒", store.current.active().single().title)
    }


    private val morning = LocalDate.of(2026,5,5).atTime(9,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    @Test fun oneDayThenExactlyOneRetry() = runBlocking {
        var clock = morning
        val store = Store.memory { clock }
        store.add("  回电话  ")
        val task = store.current.active().single()
        assertEquals("回电话",task.title)
        assertEquals(morning + 24*60*MINUTE, task.due)
        store.fired(task)
        assertTrue(store.current.alerts.isEmpty())
        clock = task.due
        store.fired(task)
        assertEquals(clock + 60*MINUTE,store.current.nextAlarm())
        store.fired(task)
        assertEquals(false,store.current.alerts[task.id]?.finished)
        clock += 60*MINUTE
        store.fired(task)
        assertNull(store.current.nextAlarm())
        assertEquals(1,store.current.active().size)
        store.snooze(task,10)
        assertEquals(clock+10*MINUTE,store.current.nextAlarm())
        store.complete(task)
        assertEquals(1,store.current.active().size,"obsolete notification must not finish a rescheduled task")
        store.complete(store.current.active().single())
        assertNull(store.current.nextAlarm())
    }
    @Test fun midnightAndLateResume() = runBlocking {
        val time = morning + 14*60*MINUTE
        val store = Store.memory { time }
        store.add("跨天",time)
        store.fired(store.current.active().single())
        assertNull(store.current.nextAlarm())
        store.add("休眠遗漏",morning - DAY * MINUTE)
        store.fired(store.current.active().first())
        assertNull(store.current.nextAlarm())
    }
    @Test fun settingsAndBackup() = runBlocking {
        val s = Store.memory { morning }
        s.add("原事项")
        s.defaultDelay(30)
        s.add("新事项")
        assertEquals(morning+30*MINUTE,s.current.nextAlarm())
        assertEquals(morning+DAY*MINUTE,s.current.active().last().due)
        assertFailsWith<IllegalArgumentException> { s.add("   ") }
        val fresh = Store.memory { morning }
        val backup = s.backup()
        fresh.restore(backup); fresh.restore(backup)
        assertEquals(2,fresh.current.active().size)
        assertEquals(30,fresh.current.defaultMinutes)
        assertFails { fresh.restore("corrupt") }
        assertEquals(2,fresh.current.active().size)
    }
    @Test fun conflictCompletionDeletionAndRestore() = runBlocking {
        val a = Store.memory { morning }
        val b = Store.memory { morning + 50 }
        val cloud = FakeCloud()
        suspend fun sync(s: Store) = synchronize(s, cloud, "account")
        a.add("离线任务"); a.defaultDelay(180)
        sync(a)
        assertEquals("已上传",a.current.receipt(a.current.active().single()))
        sync(b); sync(a)
        assertEquals("另一设备已接收",a.current.receipt(a.current.active().single()))
        assertEquals(180,b.current.defaultMinutes)
        val task = a.current.active().single()
        a.complete(task); b.snooze(task, 10)
        b.snooze(b.current.active().single(), 30)
        sync(b); sync(a); sync(b)
        assertEquals(a.current.items,b.current.items)
        assertTrue(b.current.active().isEmpty())
        b.snooze(b.current.history().single(),60)
        sync(b); sync(a)
        val new = a.current.active().single()
        a.remove(new); b.complete(new)
        sync(a); sync(b); sync(a)
        assertEquals(Status.DELETED,b.current.items.getValue(task.id).status)
        assertEquals(a.current.items,b.current.items)
    }
    @Test fun missingConnectionAndInterruptedWrite() = runBlocking {
        val a = Store.memory()
        val b = Store.memory()
        val cloud = FakeCloud()
        a.add("不要丢失")
        cloud.fail = true
        assertFailsWith<IOException> { synchronize(a,cloud,"hash") }
        assertTrue(a.current.pending)
        assertTrue(cloud.headers.isEmpty())
        cloud.fail = false
        repeat(2) { synchronize(a,cloud,"hash"); synchronize(b,cloud,"hash") }
        assertEquals(1,cloud.blocks.size)
        assertEquals(1,b.current.active().size)
        assertFailsWith<SyncFailure> { synchronize(a,cloud,"other") }
        assertFalse(a.current.pending)
    }
    @Test fun independentDevicesDoNotShareFiredFlags() = runBlocking {
        val a = Store.memory()
        val b = Store.memory()
        val cloud = FakeCloud()
        a.add("独立提醒",morning)
        a.fired(a.current.active().single(),morning)
        synchronize(a,cloud,"hash"); synchronize(b,cloud,"hash")
        assertEquals(morning,b.current.nextAlarm())
        assertTrue(b.current.alerts.isEmpty())
        assertEquals(morning+60*MINUTE,a.current.nextAlarm())
    }
    @Test fun cipherDetectsCorruptionAndWrongPath() {
        val code = newCode()
        val cipher = CipherBox(code)
        val original = "不应泄露".toByteArray()
        val first = cipher.seal("a",original)
        val second = cipher.seal("a",original)
        assertFalse(first.contentEquals(second))
        assertContentEquals(original,CipherBox(code).open("a",first))
        assertFailsWith<SyncFailure> { cipher.open("b",first) }
        assertFailsWith<SyncFailure> { CipherBox(newCode()).open("a",first) }
        first[15] = (first[15]+1).toByte()
        assertFailsWith<SyncFailure> { cipher.open("a",first) }
    }
    @Test fun davListing() {
        val id = uuid()
        val xml = """<d:multistatus><d:href>/dav/WattingTask/$id.head</d:href><href>/bad.head</href></d:multistatus>"""
        assertEquals(setOf(id),headFiles(xml))
        assertFails { headFiles("<html>error</html>") }
    }
    @Test fun roomPersistenceAndConcurrentEdits() = runBlocking {
        val dir = Files.createTempDirectory("room-check")
        fun openDb() = Room.databaseBuilder<LocalDb>(name = dir.resolve("test.db").toString(),factory = { LocalDb_Impl() })
            .setDriver(BundledSQLiteDriver()).build()
        val db = openDb()
        val store = Store.open(db)
        coroutineScope { repeat(25) { i -> launch(Dispatchers.Default) { store.add("条目$i") } } }
        val trip = store.createList("出行",0,"证件\n充电器")
        store.planList(trip,now()+60*MINUTE)
        store.changeList(trip){ l->l.copy(entries=l.entries.mapIndexed { i,e->e.copy(checked=i==0) }) }
        val saved = store.current
        assertEquals(25,saved.items.size)
        db.close()
        val db2 = openDb()
        assertEquals(saved,Store.open(db2).current)
        db2.close()
    }
}
