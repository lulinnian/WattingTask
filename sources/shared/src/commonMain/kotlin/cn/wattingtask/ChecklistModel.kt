package cn.wattingtask

import kotlinx.serialization.Serializable

@Serializable data class ChecklistEntry(val name: String, val id: String, val checked: Boolean = false)

@Serializable data class Checklist(
    val name: String, val icon: Int, val entries: List<ChecklistEntry>,
    val id: String, val created: Long, val edited: Long = created,
    val revision: Long = 1, val operation: String,
    val due: Long? = null, val alarm: String, val deleted: Boolean = false
) {
    val remaining get() = entries.filterNot { it.checked }
    val complete get() = entries.isNotEmpty() && entries.all { it.checked }
    fun summary(): String {
        val left = remaining
        return "还有 ${left.size} 项未确认：" + left.take(3).joinToString("、") {
            if (it.name.length > 24) it.name.take(24) + "…" else it.name
        } + if (left.size > 3) "，另有 ${left.size - 3} 项" else ""
    }
    fun validate() {
        require(id.isNotBlank() && operation.isNotBlank() && alarm.isNotBlank() && revision in 1 until Long.MAX_VALUE)
        require(name.isNotBlank() && name.length <= 60 && icon in 0..11) { "请填写清单名称（最多 60 字）" }
        require(entries.all { it.id.isNotBlank() && it.name.isNotBlank() && it.name.length <= 500 }) { "每项请输入 1 到 500 个字" }
        require(entries.distinctBy { it.id }.size == entries.size)
        require(due == null || (due > 0 && !deleted && remaining.isNotEmpty()))
    }
}

