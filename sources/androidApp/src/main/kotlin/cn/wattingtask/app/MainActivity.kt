package cn.wattingtask.app

import android.Manifest
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.*
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.Gravity
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import cn.wattingtask.*
import cn.wattingtask.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class TaskTile : TileService() {
    override fun onClick() {
        super.onClick()
        val show = Runnable {
            val quick = Intent(this,QuickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this,0,quick,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(quick)
            }
        }
        if (isLocked) unlockAndRun(show) else show.run()
    }
}

class QuickActivity : MainActivity()
open class MainActivity : ComponentActivity() {
    private val appearancePrefs by lazy { getSharedPreferences("appearance", MODE_PRIVATE) }
    private var mode by mutableStateOf(Appearance.SYSTEM)
    private val quick get() = this is QuickActivity
    private val app get() = application as WattingApp
    private val listRoute = MutableStateFlow<String?>(null)
    private fun route(intent: Intent) {
        if (quick) return
        val uri=intent.data
        if(uri?.host=="list") {
            val parts=uri.pathSegments
            if(parts.size==2) lifecycleScope.launch {
                val l=app.ready.await().current.lists[parts[0]]
                listRoute.value=if(l!=null && !l.deleted && l.alarm==parts[1]) l.id else ""
            }
        } else if(intent.hasExtra("checklist")) listRoute.value=intent.getStringExtra("checklist")
        else if(uri?.host=="tasks") listRoute.value="@tasks"
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        route(intent)
    }
    private val messages = MutableStateFlow("")
    private var refreshPermissions by mutableIntStateOf(0)
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshPermissions++
        app.refresh()
    }
    private val save = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@registerForActivityResult
        app.scope.launch {
            runCatching {
                val data = app.ready.await().backup()
                checkNotNull(contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use { it.write(data) }
            }.onSuccess { messages.value = "备份已导出" }.onFailure { messages.value = "无法写入备份" }
        }
    }
    private val load = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        app.scope.launch {
            runCatching {
                val text = checkNotNull(contentResolver.openInputStream(uri)).bufferedReader().use {
                    val result = StringBuilder()
                    val block = CharArray(8192)
                    while (true) {
                        val count = it.read(block)
                        if (count < 0) break
                        require(result.length + count <= 16*1024*1024)
                        result.append(block,0,count)
                    }
                    result.toString()
                }
                app.ready.await().restore(text)
                app.refresh()
            }.onSuccess { messages.value = "备份已合并" }.onFailure { messages.value = "备份格式有误或文件过大" }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if(savedInstanceState==null) route(intent)
        if (quick) {
            val dm = resources.displayMetrics
            window.setLayout(minOf((dm.widthPixels*.94f).toInt(),(410*dm.density).toInt()),
                minOf((dm.heightPixels*.86f).toInt(),(515*dm.density).toInt()))
            window.setGravity(Gravity.CENTER)
            setFinishOnTouchOutside(true)
        }
        lifecycleScope.launch {
            val store = app.ready.await()
            val ports = Ports(store, app.engine, ::finish, app::refresh,
                { save.launch("WattingTask-${now()}.json") },
                { load.launch(arrayOf("application/json","text/plain","application/octet-stream")) }, messages,
                mobile = true, appearance = { mode }, changeTheme = {
                    mode = it
                    appearancePrefs.edit().putString("theme", it.name).apply()
                }, extras = { Permissions() },route=listRoute,
                backHandler={ back -> androidx.activity.compose.BackHandler { back() } },
                expandLists={ id ->
                    startActivity(Intent(this@MainActivity,MainActivity::class.java).putExtra("checklist",id)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    finish()
                })
            setContent {
                val dark = mode.dark(isSystemInDarkTheme())
                TaskTheme(dark = dark) {
                    val bg = Paper
                    SideEffect {
                        if (!quick) {
                            window.statusBarColor = bg.toArgb()
                            window.navigationBarColor = bg.toArgb()
                            WindowCompat.getInsetsController(window, window.decorView).apply {
                                isAppearanceLightStatusBars = !dark
                                isAppearanceLightNavigationBars = !dark
                            }
                        }
                    }
                    val padding = if (quick) Modifier else Modifier.background(bg).systemBarsPadding()
                    Surface(padding.fillMaxSize(),shape = RoundedCornerShape(if (quick) 22.dp else 0.dp)) {
                        Panel(ports,quick = quick,openAll = {
                            startActivity(Intent(this@MainActivity,MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                            finish()
                        })
                    }
                }
            }
            if (!quick && !app.allowNotifications()) {
                messages.value = "通知未启用，请在设置中开启待办提醒"
                val prefs = getSharedPreferences("guide",MODE_PRIVATE)
                if (Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("asked",false)) {
                    prefs.edit().putBoolean("asked",true).apply()
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }
    override fun onResume() {
        super.onResume()
        mode = Appearance.entries.find { it.name == appearancePrefs.getString("theme", null) } ?: Appearance.SYSTEM
        refreshPermissions++
        app.refresh()
    }
    @Composable private fun Permissions() {
        Label("手机快捷入口与提醒", size = 16, bold = true)
        val enabled = remember(refreshPermissions) { app.allowNotifications() }
        val exact = remember(refreshPermissions) { app.exact() }
        Label(if (enabled) "静默通知已开启" else "通知未开启，仅能在应用内查看到期事项",size = 13)
        Action("通知设置") {
            openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
        }
        Label(if(app.allowLists()) "清单提醒已开启，声音和横幅由系统控制" else "清单通知未开启", size=13)
        Action("清单通知与声音") {
            openSettings(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE,packageName).putExtra(Settings.EXTRA_CHANNEL_ID,LIST_CHANNEL))
        }
        if (!exact && Build.VERSION.SDK_INT >= 31) {
            Label("系统可能延迟提醒。需要准时提醒时，请允许闹钟和提醒权限。", size = 13)
            Action("允许精确提醒") {
                openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName")))
            }
        }
        Label("下拉控制中心，编辑快捷按钮，将「待办」拖入常用区域。", size = 13)
        if (Build.VERSION.SDK_INT >= 33) Action("添加控制中心按钮") {
            runCatching {
                getSystemService(StatusBarManager::class.java).requestAddTileService(
                    ComponentName(this,TaskTile::class.java),"待办",Icon.createWithResource(this,R.drawable.check),mainExecutor
                ) { result -> messages.value = when(result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "已添加待办按钮"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "已存在待办按钮"
                    else -> "请从控制中心手动添加待办按钮"
                } }
            }.onFailure { messages.value = "请从控制中心手动添加" }
        }
    }
    private fun openSettings(intent: Intent) {
        runCatching { startActivity(intent) }.onFailure { messages.value = "请从手机设置打开本应用的权限管理" }
    }
}
