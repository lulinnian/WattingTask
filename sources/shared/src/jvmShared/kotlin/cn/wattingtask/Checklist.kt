package cn.wattingtask

fun State.collections() = lists.values.filterNot { it.deleted }.sortedWith(
    compareBy<Checklist> { it.complete }.thenBy { it.due ?: Long.MAX_VALUE }.thenByDescending { it.edited })
fun State.listAlarm(l: Checklist): Long? = l.due?.takeIf {
    !l.deleted && listAlerts[l.id] != l.alarm && l.entries.any { e -> !e.checked }
}
fun State.nextListAlarm() = lists.values.mapNotNull { listAlarm(it) }.minOrNull()
fun State.dueLists(at: Long) = lists.values.filter { (listAlarm(it) ?: Long.MAX_VALUE) <= at }

internal fun State.mergeLists(incoming: List<Checklist>, at: Long): State {
    val all = lists.toMutableMap()
    val marks = listAlerts.toMutableMap()
    for (l in incoming) {
        l.validate()
        val old = all[l.id]
        if (old != null && (old.deleted || l.operation == old.operation ||
            (!l.deleted && compareValuesBy(l,old,{it.revision},{it.edited},{it.operation}) <= 0))) continue
        all[l.id] = l
        if (l.due != null && l.due <= at) marks[l.id] = l.alarm else marks.remove(l.id)
    }
    return copy(lists=all,listAlerts=marks)
}

fun parseEntries(text: String) = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.map { ChecklistEntry(it,uuid()) }.toList()
