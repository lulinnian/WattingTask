package cn.wattingtask

import androidx.room.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString

// Single-user document: one atomic Room write includes data, tombstones and sync cursors.
@Entity(tableName = "local_state")
data class Stored(@PrimaryKey val key: Int = 1, val payload: String)
@Dao interface DocumentDao {
    @Query("SELECT payload FROM local_state WHERE `key`=1") suspend fun load(): String?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(row: Stored)
}
@Database(entities = [Stored::class], version = 1, exportSchema = false)
abstract class LocalDb : RoomDatabase() { abstract fun document(): DocumentDao }

fun uuid() = UUID.randomUUID().toString()
fun now() = System.currentTimeMillis()
fun localTime(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
private val inputFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT)
fun fullDate(ms: Long): String = localTime(ms).format(inputFormat)
fun readable(ms: Long, time: Long = now()): String {
    val date = localTime(ms)
    val today = localTime(time).toLocalDate()
    val label = when (date.toLocalDate()) {
        today -> "今天"
        today.plusDays(1) -> "明天"
        today.minusDays(1) -> "昨天"
        else -> date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "M月d日" else "yyyy年M月d日"))
    }
    return "$label " + date.format(DateTimeFormatter.ofPattern("HH:mm"))
}

fun State.nextAlarm(item: Item): Long? {
    if (!item.active) return null
    val mark = alerts[item.id]?.takeIf { it.alarm == item.alarm } ?: return item.due
    val retry = mark.firstAt + 60 * MINUTE
    return retry.takeIf { !mark.finished && localTime(it).toLocalDate() == localTime(item.due).toLocalDate() }
}
fun State.nextTaskAlarm(): Long? = items.values.mapNotNull { nextAlarm(it) }.minOrNull()
fun State.nextAlarm(): Long? = listOfNotNull(nextTaskAlarm(), nextListAlarm()).minOrNull()

class Store private constructor(
    private val dao: DocumentDao?, initial: State, private val clock: () -> Long
) {
    companion object {
        suspend fun open(db: LocalDb): Store {
            val dao = db.document()
            val state = dao.load()?.let { wire.decodeFromString<State>(it) } ?: State(uuid()).also {
                dao.save(Stored(payload = wire.encodeToString(it)))
            }
            return Store(dao, state, ::now)
        }
        fun memory(time: () -> Long = ::now) = Store(null, State(uuid()), time)
    }
    private val lock = Mutex()
    private val data = MutableStateFlow(initial)
    val state = data.asStateFlow()
    val current get() = state.value
    internal suspend fun update(change: (State) -> State) = lock.withLock {
        val next = change(current)
        if (next != current) {
            dao?.save(Stored(payload = wire.encodeToString(next)))
            data.value = next
        }
    }

    private fun State.write(id: String, title: String, due: Long, status: Status, created: Long): State {
        val text = title.trim()
        require(text.isNotEmpty() && text.length <= 500) { "请输入 1 到 500 个字" }
        require(due > 0)
        val old = items[id]
        val op = uuid()
        val sameAlarm = old != null && old.due == due && old.status == status
        val item = Item(id, text, created, due, status, clock(), device, sequence + 1,
            (old?.revision ?: 0) + 1, op, if (sameAlarm) old!!.alarm else op, old?.lineage().orEmpty())
        return copy(sequence = sequence + 1, items = items + (id to item),
            alerts = if (sameAlarm) alerts else alerts - id)
    }
    suspend fun add(title: String, due: Long? = null): String {
        val id = uuid()
        update { it.write(id, title, due ?: clock() + it.defaultMinutes * MINUTE, Status.OPEN, clock()) }
        return id
    }
    suspend fun defaultDelay(minutes: Int) = update {
        require(minutes in 1..525600)
        it.write(DELAY_SETTING, minutes.toString(), 1L, Status.OPEN, 1L)
    }
    suspend fun revise(item: Item, title: String = item.title, due: Long = item.due, status: Status = item.status) = update {
        if (it.items[item.id]?.operation != item.operation) it
        else it.write(item.id, title, due, status, item.created)
    }
    suspend fun snooze(item: Item, minutes: Int) = revise(item, due = clock() + minutes * MINUTE, status = Status.OPEN)
    suspend fun complete(item: Item) = revise(item, status = Status.DONE)
    suspend fun remove(item: Item) = revise(item, status = Status.DELETED)
    suspend fun fired(item: Item, time: Long = clock()) = update { s ->
        val next = s.nextAlarm(item)
        if (s.items[item.id]?.alarm != item.alarm || next == null || next > time) s
        else {
            val first = s.alerts[item.id]?.takeIf { it.alarm == item.alarm }
            s.copy(alerts = s.alerts + (item.id to AlertMark(item.alarm, first?.firstAt ?: time, first != null)))
        }
    }
    suspend fun createList(name: String, icon: Int, text: String): String {
        val l = Checklist(name.trim(),icon,parseEntries(text),id=uuid(),created=clock(),operation=uuid(),alarm=uuid())
        l.validate()
        update { it.copy(lists=it.lists + (l.id to l)) }
        return l.id
    }
    // Transform the latest snapshot under the store lock, so rapid checks compose.
    suspend fun changeList(id: String, change: (Checklist) -> Checklist) = update { s ->
        val old = s.lists[id]?.takeUnless { it.deleted } ?: return@update s
        val draft = change(old)
        if (draft == old) return@update s
        val due = draft.due?.takeIf { !draft.deleted && draft.entries.any { e -> !e.checked } }
        val alarm = if (old.due == due) draft.alarm else uuid()
        val fresh = draft.copy(id=id, due=due, alarm=alarm, edited=clock(), operation=uuid(), revision=old.revision+1)
        fresh.validate()
        s.copy(lists=s.lists + (id to fresh), listAlerts=if (alarm == old.alarm) s.listAlerts else s.listAlerts-id)
    }
    suspend fun planList(id: String, due: Long?, reset: Boolean = false) = changeList(id) { l ->
        require(due == null || due > clock()) { "请选择未来时间" }
        l.copy(entries=if (reset) l.entries.map { it.copy(checked=false) } else l.entries, due=due,alarm=uuid())
    }
    suspend fun postponeList(id: String, token: String, minutes: Int) = changeList(id) { l ->
        require(minutes == 5 || minutes == 10)
        if (token != l.alarm || l.due == null || l.due > clock()) l
        else l.copy(due=clock()+minutes*MINUTE,alarm=uuid())
    }
    suspend fun listFired(l: Checklist) = update { s ->
        if (s.lists[l.id]?.alarm != l.alarm || l.due == null) s
        else s.copy(listAlerts=s.listAlerts + (l.id to l.alarm))
    }
    fun backup(): String = current.let { wire.encodeToString(Backup(2,it.items.values.toList(),it.lists.values.toList())) }
    suspend fun restore(text: String) = update { s ->
        val backup = wire.decodeFromString<Backup>(text)
        require(backup.version in 1..2 && backup.items.size <= 100000 && backup.lists.size <= 100000) { "备份版本或大小不支持" }
        val all = mergeItems(s.items, backup.items)
        var out = s
        for ((id, item) in all) if (item != s.items[id]) {
            val fresh = item.copy(author = s.device, operation = uuid(), sequence = out.sequence + 1,
                revision = item.revision + 1, edited = clock(), parents = item.lineage())
            out = out.copy(sequence = fresh.sequence, items = out.items + (id to fresh))
        }
        if (backup.version == 2) out.mergeLists(backup.lists,clock()) else out
    }
}
