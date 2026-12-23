package cn.wattingtask

import kotlinx.coroutines.runBlocking
import kotlin.test.*

class ChecklistTest {
    @Test fun packAndPostpone() = runBlocking {
        var t=1800000000000L
        val store=Store.memory {t}
        val id=store.createList("过节回家",0,"证件\n衣服\n耳机\n钥匙\n礼物\n充电宝\n手机充电器\n牙刷")
        fun list()=store.current.lists.getValue(id)
        store.planList(id,t+M)
        store.changeList(id){l->l.copy(entries=l.entries.mapIndexed { i,x->x.copy(checked=i<6) })}
        t+=M
        val first=store.current.dueLists(t).single()
        assertEquals("还有 2 项未确认：手机充电器、牙刷",first.summary())
        store.listFired(first)
        assertNull(store.current.nextAlarm())
        store.postponeList(id,first.alarm,5)
        store.changeList(id){l->l.copy(entries=l.entries.map {if(it.name=="牙刷") it.copy(checked=true) else it})}
        assertEquals(t+5*M,store.current.nextAlarm())
        t+=5*M
        assertEquals("还有 1 项未确认：手机充电器",store.current.dueLists(t).single().summary())
        val old=list()
        store.planList(id,t+60*M,true)
        store.postponeList(id,old.alarm,10)
        store.listFired(old)
        assertEquals(8,list().remaining.size)
        assertEquals(t+60*M,store.current.nextAlarm())
        store.changeList(id){l->l.copy(entries=l.entries.map {it.copy(checked=true)})}
        assertNull(store.current.nextAlarm())
        assertNull(list().due)
        assertTrue(store.current.active().isEmpty())
    }

    @Test fun oldBackupAndMerge() = runBlocking {
        var t=1800000000000L
        val a=Store.memory {t}
        val id=a.createList("采购",1,"牛奶\r\n\n鸡蛋")
        a.planList(id,t+M)
        val backup=a.backup()
        val b=Store.memory {t}
        b.restore(backup)
        b.restore(backup)
        b.restore("""{"version":1,"items":[]}""")
        assertEquals(2,b.current.collections().single().entries.size)
        assertEquals(t+M,b.current.nextAlarm())
        t+=2*M
        val c=Store.memory {t}
        c.restore(backup)
        assertNull(c.current.nextAlarm())
        b.changeList(id){it.copy(deleted=true)}
        b.restore(backup)
        assertTrue(b.current.collections().isEmpty())
        assertNull(b.current.nextAlarm())
        assertEquals(0,wire.decodeFromString<State>("""{"device":"legacy"}""").lists.size)
    }
    @Test fun editAndCancelDoNotRearm() = runBlocking {
        var t=1800000000000L
        val store=Store.memory{t}
        val id=store.createList("出门",3,"锁门")
        store.planList(id,t+M)
        t+=M
        store.listFired(store.current.lists.getValue(id))
        store.changeList(id){it.copy(name="检查",entries=it.entries+parseEntries("燃气"))}
        assertNull(store.current.nextAlarm())
        store.planList(id,t+M)
        store.changeList(id){it.copy(entries=emptyList())}
        assertNull(store.current.nextAlarm())
        assertFailsWith<IllegalArgumentException>{store.createList("  ",0,"内容")}
        assertFailsWith<IllegalArgumentException>{store.planList(id,t-1)}
        Unit
    }
    companion object { const val M=MINUTE }
}
