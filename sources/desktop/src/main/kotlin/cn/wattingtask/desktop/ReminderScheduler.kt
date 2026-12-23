package cn.wattingtask.desktop

import cn.wattingtask.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect

// Interrupt only the wait. Cancelling delivery on a StateFlow emission would
// cancel the remaining batch as soon as the first fired() updates the store.
internal class ReminderScheduler(
    private val store: Store,
    private val clock: () -> Long = ::now,
    private val onTime: (Long) -> Unit = {},
    private val deliver: (List<Item>, List<Checklist>) -> Unit
) {
    private val changes = Channel<Unit>(Channel.CONFLATED)
    var waitingForAlarm = false
        private set
    fun reschedule() { changes.trySend(Unit) }

    suspend fun run(): Unit = coroutineScope {
        launch(start = CoroutineStart.UNDISPATCHED) { store.state.collect { reschedule() } }
        while (isActive) {
            changes.tryReceive()
            val state = store.current
            val time = clock()
            onTime(time)
            val next = state.nextAlarm()
            waitingForAlarm = next != null
            when {
                next == null -> changes.receive()
                // Swing timers accept only a signed 32-bit delay in milliseconds.
                next > time -> withTimeoutOrNull(minOf(next - time, Int.MAX_VALUE.toLong())) { changes.receive() }
                else -> {
                    val due = state.items.values.filter { (state.nextAlarm(it) ?: Long.MAX_VALUE) <= time }
                    val lists = state.dueLists(time)
                    if (due.isNotEmpty() || lists.isNotEmpty()) deliver(due, lists)
                    for (l in lists) store.listFired(l)
                    for (item in due) store.fired(item, time)
                }
            }
        }
    }
}
