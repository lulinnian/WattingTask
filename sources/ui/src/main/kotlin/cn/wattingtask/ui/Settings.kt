package cn.wattingtask.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import cn.wattingtask.*
import cn.wattingtask.State
import kotlinx.coroutines.*

@Composable internal fun ColumnScope.Settings(ports: Ports, state: State, notice: String,
                                              commit: (suspend () -> Unit) -> Unit) {
    var minutes by remember(state.defaultMinutes) { mutableStateOf(state.defaultMinutes.toString()) }
    val muted = Muted
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Label("外观主题", bold = true, size = 16)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (mode in Appearance.entries) Action(mode.title, filled = ports.appearance() == mode) { ports.changeTheme(mode) }
        }
        Label("默认提醒间隔（分钟）", bold = true, size = 16)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Entry(minutes, "1440", Modifier.weight(1f)) { minutes = it.filter(Char::isDigit).take(6) }
            Action("保存间隔") {
                val m = minutes.toIntOrNull()
                if (m == null || m !in 1..525600) ports.message.value = "可设置 1 到 525600 分钟"
                else commit { ports.store.defaultDelay(m); ports.message.value = "已保存，仅影响新待办" }
            }
        }
        Label("当前为 ${duration(state.defaultMinutes)}。未处理时，一小时后在当天补提醒一次。", color = muted, size = 12)
        ports.extras()
        if (cloudSyncEnabled) CloudSettings(ports, state, notice)
        Label("本地备份", bold = true, size = 16)
        Label("备份是明文 JSON，不含账号和密钥。导入按版本合并，请妥善保存。", color = muted, size = 12)
        Row { Action("导出备份", click = ports.exportData); Action("导入备份", click = ports.importData) }
    }
}

@Composable private fun CloudSettings(ports: Ports, state: State, notice: String) {
    val scope = rememberCoroutineScope()
    val active = state.accountHash.isNotEmpty()
    val initial = remember(active) { runCatching { ports.engine.login() }.getOrNull() }
    var user by remember(initial) { mutableStateOf(initial?.user.orEmpty()) }
    var password by remember(initial) { mutableStateOf(initial?.password.orEmpty()) }
    var recovery by remember(initial) { mutableStateOf(initial?.recovery.orEmpty()) }
    var reveal by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val muted = Muted
    fun configure(login: SyncLogin?) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ports.engine.configure(login) }
                ports.sync(login != null)
                ports.message.value = if (login == null) "同步已断开，本机数据已保留" else "配置已保存，正在核对云端"
                confirm = false
            } catch (e: Exception) { ports.message.value = e.message ?: "保存配置失败" }
        }
    }
    Label("坚果云同步", bold = true, size = 16)
    Label(if (notice.isNotEmpty()) notice else if (state.lastSync != 0L) "上次同步  ${fullDate(state.lastSync)}"
        else "可选。两端使用相同账号和恢复码，应用密码可分别生成。", color = muted, size = 13)
    Entry(user,"坚果云账号") { user = it }
    Entry(password,"第三方应用密码", secret = true) { password = it }
    Entry(recovery,"粘贴另一台设备的恢复码", secret = !reveal) { recovery = it }
    Row {
        if (!active && recovery.isBlank()) Action("首次生成恢复码") { recovery = newCode(); reveal = true }
        if (recovery.isNotEmpty()) Action(if (reveal) "隐藏恢复码" else "显示恢复码") { reveal = !reveal }
    }
    if (reveal && recovery.isNotBlank()) androidx.compose.foundation.text.selection.SelectionContainer {
        Label(recovery, color = Accent, size = 13)
    }
    Label("恢复码是云端数据的解密密钥，请离线备份。第二台设备请直接填写已有恢复码。", color = muted, size = 12)
    Action("保存并同步", Modifier.fillMaxWidth(), true) { configure(SyncLogin(user.trim(),password.trim(),recovery.trim())) }
    if (active) Row {
        if (confirm) {
            Action("确认断开", tint = Orange) { configure(null) }
            Action("取消") { confirm = false }
        } else Action("断开同步") { confirm = true }
    }
}
