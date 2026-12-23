package cn.wattingtask

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val wire = Json { encodeDefaults = true; ignoreUnknownKeys = true }
const val MINUTE = 60_000L
const val DAY = 1440
const val DELAY_SETTING = "default-delay"
val quickDelays = listOf(10, 60, 180, DAY)
fun duration(minutes: Int) = when {
    minutes % DAY == 0 -> "${minutes / DAY} 天"
    minutes % 60 == 0 -> "${minutes / 60} 小时"
    else -> "$minutes 分钟"
}

@Serializable enum class Status { OPEN, DONE, DELETED }

@Serializable data class Item(
    val id: String, val title: String, val created: Long, val due: Long,
    val status: Status = Status.OPEN, val edited: Long, val author: String,
    val sequence: Long, val revision: Long, val operation: String,
    val alarm: String = operation,
    val parents: Map<String,Long> = emptyMap()
) {
    val active get() = status == Status.OPEN && id != DELAY_SETTING
    val visible get() = status != Status.DELETED && id != DELAY_SETTING
    fun lineage() = parents + (author to sequence)
}

private val versionOrder = compareBy<Item>({ it.status.ordinal }, { it.revision }, { it.edited }, { it.operation })
private fun wins(candidate: Item, current: Item): Boolean = when {
    candidate.operation == current.operation -> false
    candidate.status == Status.DELETED && current.status != Status.DELETED -> true
    current.status == Status.DELETED && candidate.status != Status.DELETED -> false
    // Only an edit that saw the completion may reopen it. More offline edits on
    // the other device do not, on their own, imply causality.
    (candidate.parents[current.author] ?: 0) >= current.sequence -> true
    (current.parents[candidate.author] ?: 0) >= candidate.sequence -> false
    else -> versionOrder.compare(candidate,current) > 0
}
fun mergeItems(existing: Map<String,Item>, incoming: List<Item>): Map<String,Item> {
    val result = existing.toMutableMap()
    for (item in incoming) {
        require(item.id.isNotBlank() && item.title.isNotBlank() && item.title.length <= 500)
        require(item.sequence > 0 && item.revision > 0 && item.due > 0)
        if (item.id == DELAY_SETTING) require(item.title.toIntOrNull() in 1..525600)
        val current = result[item.id]
        if (current == null || wins(item,current)) result[item.id] = item
    }
    return result
}

@Serializable data class AlertMark(val alarm: String, val firstAt: Long, val finished: Boolean)
@Serializable data class State(
    val device: String,
    val sequence: Long = 0,
    val items: Map<String,Item> = emptyMap(),
    val alerts: Map<String,AlertMark> = emptyMap(),
    val downloaded: Map<String,Long> = emptyMap(),
    val published: Long = 0,
    val acknowledged: Long = 0,
    val lastSync: Long = 0,
    val accountHash: String = "",
    val lists: Map<String, Checklist> = emptyMap(),
    val listAlerts: Map<String, String> = emptyMap()
) {
    val defaultMinutes get() = items[DELAY_SETTING]?.title?.toIntOrNull() ?: DAY
    val pending get() = items.values.any { it.author == device && it.sequence > published }
    fun active() = items.values.filter { it.active }.sortedBy { it.due }
    fun history() = items.values.filter { it.visible && !it.active }.sortedByDescending { it.edited }
    fun receipt(item: Item) = when {
        accountHash.isEmpty() -> "仅本机"
        item.author != device -> "已接收"
        item.sequence <= acknowledged -> "另一设备已接收"
        item.sequence <= published -> "已上传"
        else -> "待上传"
    }
}
@Serializable data class Backup(val version: Int = 1, val items: List<Item>, val lists: List<Checklist> = emptyList())
@Serializable data class SyncLogin(val user: String, val password: String, val recovery: String)
@Serializable data class Head(
    val device: String, val blocks: Long = 0, val through: Long = 0,
    val seen: Map<String,Long> = emptyMap()
)
@Serializable data class Block(val changes: List<Item>)
interface SyncProvider {
    suspend fun heads(): List<Head>
    suspend fun block(device: String, index: Long): Block
    suspend fun send(device: String, index: Long, data: Block)
    suspend fun publish(head: Head)
}
