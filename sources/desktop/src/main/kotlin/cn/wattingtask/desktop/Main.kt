package cn.wattingtask.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import cn.wattingtask.*
import cn.wattingtask.ui.*
import java.awt.*
import java.awt.event.*
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption.*
import javax.swing.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.system.exitProcess

internal const val APP_DISPLAY_NAME = "记事簿"

private fun database(folder: File): LocalDb = Room.databaseBuilder<LocalDb>(
    name = File(folder,"tasks.db").absolutePath, factory = { LocalDb_Impl() }
).setDriver(BundledSQLiteDriver()).build()

fun main(args: Array<String>) {
    val checkUi = args.firstOrNull() == "--ui-check"
    val selfCheck = checkUi || args.firstOrNull() == "--self-check"
    val folder = if (selfCheck) File(args[1]) else File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"),"WattingTask")
    folder.mkdirs()
    val channel = FileChannel.open(File(folder,"running.lock").toPath(), CREATE, WRITE)
    val fileLock = channel.tryLock()
    if (fileLock == null) {
        File(folder,"show.request").writeText("show")
        if (!selfCheck) runCatching { DesktopEvents.notifyExisting() }
        channel.close()
        return
    }
    Runtime.getRuntime().addShutdownHook(Thread { fileLock.release(); channel.close() })
    try {
        val db = database(folder)
        val store = runBlocking { Store.open(db) }
        val vault = WindowsVault(File(folder,"credentials.dat"))
        if (checkUi) {
            Thread.setDefaultUncaughtExceptionHandler { _, error ->
                File(folder,"ui-error.log").writeText(error.stackTraceToString())
                exitProcess(1)
            }
            SwingUtilities.invokeLater { DesktopApp(folder,db,store,SyncEngine(store,vault),true).verifyWindows() }
            return
        }
        if (selfCheck) {
            runBlocking {
                store.add("便携环境验证")
                check(store.current.active().isNotEmpty())
                check(CipherBox(newCode()).seal("test",byteArrayOf(1)).size == 29)
                db.close()
            }
            File(folder,"ok.txt").writeText("Room / SQLite / AES-GCM OK")
            return
        }
        SwingUtilities.invokeLater { DesktopApp(folder,db,store,SyncEngine(store,vault)).start() }
    } catch (err: Throwable) {
        File(folder,"startup-error.log").writeText(err.stackTraceToString())
        if (!selfCheck) JOptionPane.showMessageDialog(null,"启动失败，请检查 $folder 中的启动日志。",APP_DISPLAY_NAME,JOptionPane.ERROR_MESSAGE)
        exitProcess(1)
    }
}

private class DesktopApp(val folder: File, val db: LocalDb, val store: Store, val engine: SyncEngine,
                         private val verifying: Boolean = false) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val prefs = Preferences(File(folder,"desktop.properties"))
    val icon = appIcon()
    val shortcut = Shortcut { showPanel() }
    val message = MutableStateFlow("")
    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
    val font = FontFamily("Microsoft YaHei UI")
    var mode by mutableStateOf(Appearance.entries.getOrNull(prefs.number("theme",0)) ?: Appearance.SYSTEM)
    var systemDark by mutableStateOf(windowsDark())
    var cat by mutableStateOf(prefs.number("cat",1) != 0)
    var petSize by mutableIntStateOf(prefs.number("size",88).coerceIn(56,128))
    val ball = window(APP_DISPLAY_NAME, petSize, petSize, false)
    var panel: ComposeWindow? = null
    var card: ComposeWindow? = null
    var tray: TrayIcon? = null
    var displayed = emptyList<Item>()
    private var displayedLists = emptyList<Checklist>()
    private val listRoute = MutableStateFlow<String?>(null)
    private var listSound by mutableStateOf(prefs.number("listSound",1)!=0)
    var cardTimer: Job? = null
    var tick by mutableLongStateOf(now())
    private val reminders = ReminderScheduler(store, onTime = { tick = it }, deliver = ::showReminder)
    private val request = File(folder, "show.request")
    private fun checkRequest() {
        if (request.delete()) showPanel()
    }
    private fun refreshSystem() {
        reminders.reschedule()
        if (mode == Appearance.SYSTEM) scope.launch {
            systemDark = withContext(Dispatchers.IO) { windowsDark() }
        }
    }
    private val events = DesktopEvents(
        ready = { hwnd -> scope.launch {
            checkRequest()
            refreshSystem()
            // Only fall back to frequent file checks if the native listener failed.
            if (hwnd == null) while (isActive) { delay(2500); checkRequest() }
        } },
        changed = { scope.launch { refreshSystem() } },
        open = { scope.launch { checkRequest() } }
    )
    var celebration by mutableStateOf(false)
    var pulse by mutableStateOf(false)
    var hidden by mutableStateOf(false)
    var syncJob: Job? = null
    val pet = PetBehaviorController().apply { options = PetOptions.load(prefs) }
    private var monitor: KeyboardActivity? = null
    private var ready by mutableStateOf(false)
    private var lastInput = 0L
    private fun typingPulse() {
        val now = System.nanoTime()
        if (now-lastInput < 22_000_000L) return
        lastInput = now
        if (cat && !hidden) pet.activity()
    }
    private fun configurePet(options: PetOptions) {
        val old = pet.options
        pet.options = options
        options.save(prefs)
        if (old.keyboard != options.keyboard || old.animate != options.animate) {
            pet.reset()
            refreshMonitor()
        }
    }
    private var award: Job? = null
    private suspend fun finishTask(item: Item) {
        if (store.current.items[item.id]?.operation != item.operation) return
        store.complete(item)
        val current = store.current
        if (current.items[item.id]?.status != Status.DONE) return
        celebration = current.active().isEmpty()
        award?.cancel()
        award = scope.launch { delay(1500); celebration = false }
        if (!hidden && cat && pet.options.animate) pet.completed(celebration)
    }
    private fun refreshMonitor() {
        monitor?.stop()
        monitor = null
        ready = false
        if (!hidden && cat && pet.options.animate && pet.options.keyboard && !verifying) {
            monitor = KeyboardActivity(::typingPulse, { ready=true }) {
                pet.options = pet.options.copy(keyboard=false)
                pet.options.save(prefs)
                message.value = "无法启用键盘互动，已恢复普通待机"
            }.also { it.start() }
        }
    }
    private fun setPet(value: Boolean) {
        cat=value
        prefs.set("cat" to if(value) 1 else 0)
        pet.reset()
        refreshMonitor()
    }

    private fun window(name: String, w: Int, h: Int, focus: Boolean): ComposeWindow = ComposeWindow().apply {
        title = name
        isUndecorated = true
        isTransparent = true
        type = Window.Type.UTILITY
        isAlwaysOnTop = !verifying
        focusableWindowState = focus && !verifying
        setAutoRequestFocus(focus && !verifying)
        defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
        iconImage = icon
        setSize(w,h)
    }
    private fun arrange(win: Window) {
        if (verifying) { win.setLocation(-12000,-12000); return }
        val area = workArea(ball.location)
        val x = if (ball.x > area.centerX) ball.x - win.width - 6 else ball.x + ball.width + 6
        win.setLocation(x.coerceIn(area.x, maxOf(area.x,area.x+area.width-win.width)),
            (ball.y + ball.height/2 - win.height/2).coerceIn(area.y, maxOf(area.y,area.y+area.height-win.height)))
    }
    // Packaged smoke test: isolated DB, no tray, no global hotkey, all windows off screen.
    fun verifyWindows() {
        scope.launch {
            ball.setLocation(-12000,-12000)
            ball.setContent { TaskTheme(font, mode.dark(systemDark)) { Orb() } }
            ball.isVisible = true
            delay(1300)
            check(ball.isShowing && !ball.focusableWindowState)
            store.add("界面自检",now()-MINUTE)
            showPanel()
            delay(1800)
            check(panel?.isShowing == true)
            closePanel()
            showReminder(store.current.active())
            delay(1200)
            check(card?.isShowing == true && card?.focusableWindowState == false)
            closeCard()
            finishTask(store.current.active().first())
            check(pet.pose == Pose.STARS)
            delay(1600)
            pet.show(Pose.FISH)
            check(pet.pose == Pose.FISH)
            File(folder,"ui-ok.txt").writeText("Orb / panel / reminder OK")
            delay(7000)
            quit()
        }
    }
    fun start() {
        val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
        val p = Point(prefs.number("x",screen.x+screen.width-petSize-12), prefs.number("y",screen.y+screen.height/2))
        val area = workArea(p)
        ball.setLocation(p.x.coerceIn(area.x,area.x+area.width-ball.width),p.y.coerceIn(area.y,area.y+area.height-ball.height))
        ball.opacity = prefs.number("opacity",100).coerceIn(35,100)/100f
        ball.setContent { TaskTheme(font, mode.dark(systemDark)) { Orb() } }
        ball.isVisible = true
        refreshMonitor()
        installTray()
        bind(prefs.number("shortcut",32))
        scope.launch {
            store.state.collect { state ->
                if (card != null && displayed.none { state.items[it.id]?.operation == it.operation } &&
                    displayedLists.none { state.lists[it.id]?.alarm == it.alarm }) closeCard()
            }
        }
        if (cloudSyncEnabled) scope.launch {
            sync(true)
            while (isActive) { delay(5*MINUTE); sync(false) }
        }
        events.start()
        scope.launch {
            // Allow a bounded first pull before reporting tasks overdue while the PC was off.
            withTimeoutOrNull(5000) { syncJob?.join() }
            reminders.run()
        }
        scope.launch {
            // Safety net for a missed OS broadcast or a launch from an older client.
            while (isActive) {
                delay(5 * MINUTE)
                checkRequest()
                if (mode == Appearance.SYSTEM) systemDark = withContext(Dispatchers.IO) { windowsDark() }
                if (reminders.waitingForAlarm) reminders.reschedule()
            }
        }
    }
    fun sync(force: Boolean) {
        if (!cloudSyncEnabled || syncJob?.isActive == true) return
        syncJob = scope.launch(Dispatchers.IO) {
            engine.run(force)
            if (store.current.pending && store.current.accountHash.isNotEmpty()) engine.run()
        }
    }
    fun bind(code: Int) {
        shortcut.bind(code) { if (!it) message.value = "快捷键已被占用，可在设置中更换" }
    }
    private val trayActions = TrayActions({ mode.dark(systemDark) }) { command ->
        when (command) {
            TrayCommand.OPEN -> showPanel()
            TrayCommand.VISIBILITY -> {
                hidden = !hidden
                if (hidden) closePanel()
                ball.isVisible = !hidden
                pet.reset()
                refreshMonitor()
            }
            TrayCommand.SYNC -> sync(true)
            TrayCommand.EXIT -> quit()
        }
    }
    fun installTray() {
        if (!SystemTray.isSupported()) return
        runCatching {
            tray = TrayIcon(icon, APP_DISPLAY_NAME).apply {
                addMouseListener(trayActions)
                isImageAutoSize = true
                addActionListener { showPanel() }
                SystemTray.getSystemTray().add(this)
            }
        }
    }
    fun quit() {
        if (cloudSyncEnabled && store.current.pending && store.current.accountHash.isNotEmpty() &&
            JOptionPane.showConfirmDialog(panel,"还有更改未上传，退出后将在下次打开时重试。仍要退出吗？",
                "退出 $APP_DISPLAY_NAME",JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return
        monitor?.stop()
        events.close()
        scope.cancel()
        trayActions.close()
        shortcut.release()
        tray?.let { SystemTray.getSystemTray().remove(it) }
        closeCard(); closePanel(); ball.dispose()
        db.close()
        exitProcess(0)
    }
    fun closePanel() { panel?.dispose(); panel = null }
    fun showPanel() {
        if (hidden) { hidden = false; pet.reset(); refreshMonitor() }
        ball.isVisible = true
        closeCard()
        panel?.let { it.toFront(); it.requestFocus(); return }
        val area = workArea(ball.location)
        val win = window("我的待办 · $APP_DISPLAY_NAME",minOf(394, area.width),minOf(568,area.height),true)
        panel = win
        val ports = Ports(store,engine,::closePanel,::sync,{ backup(true) },{ backup(false) },message,
            appearance = { mode }, changeTheme = {
                if (it == Appearance.SYSTEM) systemDark = windowsDark()
                mode = it
                prefs.set("theme" to it.ordinal)
            }, complete = ::finishTask, footer = {
                if (cat && pet.options.animate) KeyboardToggle(pet.options.keyboard,ready) {
                    configurePet(pet.options.copy(keyboard = !pet.options.keyboard))
                }
            }, extras = { Extras() }, route=listRoute,
            celebrateList={ if(!hidden && cat && pet.options.animate) pet.completed(true) })
        win.setContent {
            TaskTheme(font, mode.dark(systemDark)) {
                Surface(Modifier.fillMaxSize().onPreviewKeyEvent {
                    if (pet.options.keyboard && it.type == KeyEventType.KeyDown) typingPulse()
                    false
                },shape = RoundedCornerShape(26.dp), border = BorderStroke(1.dp, Line)) {
                    Panel(ports, clockSignal = tick)
                }
            }
        }
        win.addWindowListener(object: WindowAdapter() { override fun windowClosing(e: WindowEvent?) = closePanel() })
        win.rootPane.registerKeyboardAction({ closePanel() },KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW)
        arrange(win)
        win.isVisible = true
        if (!verifying) {
            win.toFront()
            win.requestFocus()
            sync(false)
        }
    }

    private fun backup(export: Boolean) {
        val dialog = FileDialog(panel as Frame, if (export) "导出明文备份" else "选择备份文件",
            if (export) FileDialog.SAVE else FileDialog.LOAD)
        dialog.file = if (export) "WattingTask-${now()}.json" else "*.json"
        dialog.isVisible = true
        val file = dialog.files.firstOrNull() ?: return
        scope.launch(Dispatchers.IO) {
            try {
                if (export) file.writeText(store.backup())
                else {
                    require(file.length() <= 32*1024*1024)
                    store.restore(file.readText())
                    withContext(Dispatchers.Main) { sync(false) }
                }
                message.value = if (export) "已导出明文备份" else "备份已合并"
            } catch (_: Exception) { message.value = "操作失败，请检查文件或权限" }
        }
    }
    @Composable private fun Extras() {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Label("清单提醒提示音",Modifier.weight(1f))
            Switch(listSound,{ listSound=it; prefs.set("listSound" to if(it)1 else 0) })
        }
        Label("桌面", bold = true, size = 16)
        Row {
            Action("小黑猫", filled = cat) { setPet(true) }
            Action("悬浮球", filled = !cat) { setPet(false) }
        }
        Label("悬浮大小  $petSize")
        Slider(value = petSize.toFloat(), onValueChange = {
            val area = workArea(ball.location)
            val right = ball.x + ball.width/2 >= area.centerX
            petSize = it.toInt()
            ball.setSize(petSize, petSize)
            ball.setLocation(if (right) area.x+area.width-petSize-6 else area.x+6,
                ball.y.coerceIn(area.y, area.y+area.height-petSize))
            panel?.let(::arrange)
            card?.let(::arrange)
        }, onValueChangeFinished = { prefs.set("size" to petSize, "x" to ball.x, "y" to ball.y) }, valueRange = 56f..128f)
        var alpha by remember { mutableFloatStateOf(ball.opacity) }
        Label("不透明度  ${(alpha*100).toInt()}%")
        Slider(value = alpha, onValueChange = { alpha = it; ball.opacity = it },
            onValueChangeFinished = { prefs.set("opacity" to (alpha*100).toInt()) }, valueRange = .35f..1f)
        if (cat) PetSettings(pet, ::configurePet)
        var key by remember { mutableIntStateOf(prefs.number("shortcut",32)) }
        Label("快捷键  Alt + Shift + ${if(key==0) "未启用" else KeyEvent.getKeyText(key)}")
        Row {
            for ((code, title) in listOf(32 to "空格", 84 to "T", 87 to "W", 0 to "关闭"))
                Action(title,filled = key == code) { key = code; prefs.set("shortcut" to code); bind(code) }
        }
        if (isPackaged()) {
            var startup by remember { mutableStateOf(isStartup()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("登录 Windows 时启动", Modifier.weight(1f))
                Switch(startup, { v ->
                    runCatching { setStartup(v); startup = isStartup() }
                        .onFailure { message.value = "无法更新开机启动设置" }
                })
            }
        }
        Action("退出 $APP_DISPLAY_NAME", tint = Orange) { quit() }
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Composable private fun Orb() {
        val state by store.state.collectAsState()
        val open = remember(state.items) { state.active() }
        val expired by remember(open) { derivedStateOf { open.count { it.due <= tick } } }
        if (hidden) return
        if (cat && pet.options.animate) {
            LaunchedEffect(pet) { withContext(Dispatchers.Default) { sheet(Pose.TYPE) } }
            LaunchedEffect(pet.hovering, pet.dragging, pet.options) { pet.update() }
            LaunchedEffect(pet.transitionAt) {
                while (isActive) {
                    val wait = pet.transitionDelay() ?: break
                    delay(wait)
                    pet.update()
                }
            }
        }
        Box(Modifier.fillMaxSize()
            .onPointerEvent(PointerEventType.Enter) { pet.hovering=true }
            .onPointerEvent(PointerEventType.Exit) { pet.hovering=false }
            .pointerInput(Unit) {
            var origin = Point()
            var cursor = Point()
            detectDragGestures(
                onDragStart = { pet.dragging=true; pet.update(); origin = ball.location; cursor = MouseInfo.getPointerInfo().location },
                onDragCancel = { pet.dragging=false },
                onDragEnd = {
                    pet.dragging=false
                    val area = workArea(ball.location)
                    val x = if (ball.x+ball.width/2 < area.centerX) area.x+6 else area.x+area.width-ball.width-6
                    val y = ball.y.coerceIn(area.y,area.y+area.height-ball.height)
                    ball.setLocation(x,y)
                    prefs.set("x" to x, "y" to y)
                    panel?.let(::arrange); card?.let(::arrange)
                }
            ) { change,_ ->
                change.consume()
                val p = MouseInfo.getPointerInfo().location
                ball.setLocation(origin.x+p.x-cursor.x,origin.y+p.y-cursor.y)
            }
        }.clickable { pet.click(); if (panel == null) showPanel() else closePanel() }, contentAlignment = Alignment.Center) {
            if (cat && pet.options.animate) AnimatedCat(pet,open.size,expired,ring=displayedLists.isEmpty())
            else if (cat) StaticCat(petSize, open.size, expired)
            else CheckmarkBall.Draw(open.size, expired, celebration, pulse)
        }
    }
    fun closeCard() { pet.dismissReminder(); cardTimer?.cancel(); card?.dispose(); card = null; displayed = emptyList(); displayedLists = emptyList() }
    private fun showReminder(tasks: List<Item>, arriving: List<Checklist> = emptyList()) {
        val group = (tasks + displayed).distinctBy { it.id }
        val lists = (arriving + displayedLists).distinctBy { it.id }
        closeCard()
        displayed = group
        displayedLists = lists
        if (arriving.isNotEmpty() && listSound) runCatching { Toolkit.getDefaultToolkit().beep() }
        pet.remind()
        pulse = true
        scope.launch { delay(1550); pulse = false }
        val win = window(if(lists.isEmpty()) "待办提醒" else "清单提醒",344,if(lists.isEmpty())164 else 203,false)
        card = win
        fun change(task:Item,done: Boolean, minutes: Int = 60) {
            closeCard()
            scope.launch { if (done) finishTask(task) else store.snooze(task,minutes); sync(false) }
        }
        win.setContent {
            TaskTheme(font, mode.dark(systemDark)) {
                Surface(Modifier.fillMaxSize(), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Line)) {
                    Column(Modifier.fillMaxSize().panelFinish(Muted.copy(alpha=.45f)).padding(horizontal = 18.dp, vertical = 12.dp)) {
                        val snapshot by store.state.collectAsState()
                        val pendingLists = lists.mapNotNull { old -> snapshot.lists[old.id]?.takeIf { it.alarm==old.alarm && !it.deleted && it.due!=null } }
                        val pendingTasks = group.filter { snapshot.items[it.id]?.operation==it.operation }
                        val list = pendingLists.firstOrNull()
                        val task = pendingTasks.firstOrNull()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Cat("alert", 34)
                            Label(if(list==null)" 待办提醒" else " ${list.name} · 清单提醒", Modifier.weight(1f), Accent,13,true,1)
                            Action("收起") { closeCard() }
                        }
                        if (list!=null) {
                            Label(list.summary(),Modifier.weight(1f),size=15,bold=true,lines=3)
                            if(pendingLists.size>1 || task!=null) Row {
                                if(pendingLists.size>1) Action("全部清单 (${pendingLists.size})",compact=true){listRoute.value="";showPanel()}
                                if(task!=null) Action("到期待办 (${pendingTasks.size})",compact=true){listRoute.value="@tasks";showPanel()}
                            }
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                Action("立即核对",filled=true){listRoute.value=list.id;showPanel()}
                                for(m in listOf(5,10)) Action("$m 分钟后"){scope.launch {store.postponeList(list.id,list.alarm,m)}}
                            }
                        } else if(task!=null) {
                            Label(task.title,Modifier.weight(1f),size = 17,bold = true,lines = 2)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                                if (pendingTasks.size == 1) {
                                    Action("完成",filled = true) { change(task,true) }
                                    Action("10 分钟") { change(task,false,10) }
                                    Action("1 小时") { change(task,false) }
                                    Action("明天") { change(task,false,DAY) }
                                } else Action("查看 ${pendingTasks.size} 条到期待办",filled = true) { listRoute.value="@tasks";showPanel() }
                            }
                        }
                    }
                }
            }
        }
        arrange(win)
        win.isVisible = true
        cardTimer = scope.launch { delay(if(lists.isEmpty())10000L else 15000L); closeCard() }
    }
}
