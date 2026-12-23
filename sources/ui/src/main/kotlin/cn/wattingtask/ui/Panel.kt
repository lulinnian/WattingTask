package cn.wattingtask.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import cn.wattingtask.*
import cn.wattingtask.State
import kotlinx.coroutines.*


enum class Appearance(val title: String) {
    SYSTEM("跟随系统"), LIGHT("浅色"), DARK("深色");
    fun dark(systemDark: Boolean) = this == DARK || (this == SYSTEM && systemDark)
}
val Ink @Composable get() = MaterialTheme.colorScheme.onSurface
val Muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Accent @Composable get() = MaterialTheme.colorScheme.primary
val Milk @Composable get() = MaterialTheme.colorScheme.secondaryContainer
val Paper @Composable get() = MaterialTheme.colorScheme.background
val Line @Composable get() = MaterialTheme.colorScheme.outlineVariant
val Orange @Composable get() = MaterialTheme.colorScheme.error
private val Pill = RoundedCornerShape(12.dp)
private val CardShape = RoundedCornerShape(16.dp)

// Cache each finish so typing and scrolling never regenerate noise.
private val frostGrain by lazy { makeGrain(dark = false) }
private val darkFrostGrain by lazy { makeGrain(dark = true) }

private fun makeGrain(dark: Boolean): ShaderBrush {
    val tile = ImageBitmap(96, 96)
    val canvas = androidx.compose.ui.graphics.Canvas(tile)
    val paint = Paint().apply { isAntiAlias = false }
    val random = kotlin.random.Random(42)
    for (y in 0 until tile.height) for (x in 0 until tile.width) {
        val amount = random.nextInt(-7, 8)
        // Balance highlights and shadows around the dark paper's original brightness.
        paint.color = when {
            dark && amount < 0 -> Color.Black.copy(alpha = -amount * .014f)
            dark -> Color.White.copy(alpha = amount * .0028f)
            amount < 0 -> Color(0xFF50382C).copy(alpha = -amount * .005f)
            else -> Color.White.copy(alpha = amount * .021f)
        }
        canvas.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, paint)
    }
    return ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}

@Composable fun Modifier.panelFinish(stitch: Color): Modifier {
    val paper = Paper
    if (paper.luminance() < .5f) return background(paper).background(darkFrostGrain).stitched(stitch)
    return drawWithCache {
        val wash = Brush.linearGradient(
            listOf(lerp(paper, Color.White, .26f), paper, lerp(paper, Color.White, .12f)),
            end = Offset(size.width, size.height)
        )
        val grain = frostGrain
        onDrawBehind {
            drawRect(wash)
            drawRect(grain)
        }
    }.stitched(Color.White.copy(alpha = .68f))
}
private fun Modifier.stitched(color: Color) = drawWithCache {
    val inset = 8.dp.toPx()
    val stroke = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),5.dp.toPx())))
    val radius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx())
    onDrawBehind {
        if (size.minDimension > inset * 2) {
            drawRoundRect(color, Offset(inset,inset), androidx.compose.ui.geometry.Size(size.width-inset*2,size.height-inset*2),radius,style=stroke)
        }
    }
}

class Ports(
    val store: Store, val engine: SyncEngine,
    val dismiss: () -> Unit, val sync: (Boolean) -> Unit,
    val exportData: () -> Unit, val importData: () -> Unit,
    val message: kotlinx.coroutines.flow.MutableStateFlow<String>,
    val mobile: Boolean = false,
    val appearance: () -> Appearance = { Appearance.SYSTEM },
    val changeTheme: (Appearance) -> Unit = {},
    val complete: suspend (Item) -> Unit = { store.complete(it) },
    val footer: @Composable () -> Unit = {},
    val extras: @Composable () -> Unit = {},
    val route: kotlinx.coroutines.flow.MutableStateFlow<String?> = kotlinx.coroutines.flow.MutableStateFlow(null),
    val expandLists: (String) -> Unit = {},
    val celebrateList: () -> Unit = {},
    val backHandler: @Composable (() -> Unit) -> Unit = {}
)

@Composable fun TaskTheme(font: FontFamily = FontFamily.Default, dark: Boolean = false, content: @Composable () -> Unit) {
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFFFFCB85), onPrimary = Color(0xFF402811), background = Color(0xFF272832),
        surface = Color(0xFF353742), onSurface = Color(0xFFFFF3E6), onSurfaceVariant = Color(0xFFC9C4C5),
        surfaceContainer = Color(0xFF353742), surfaceContainerHighest = Color(0xFF191B23),
        secondaryContainer = Color(0xFF504132), onSecondaryContainer = Color(0xFFFFCB85),
        outlineVariant = Color(0xFF55545D), outline = Color(0xFFABA5A3), error = Color(0xFFFF9879)
    ) else lightColorScheme(
        primary = Color(0xFF915636), onPrimary = Color.White, background = Color(0xFFF4E6D5),
        surface = Color(0xFFFFFBF5), onSurface = Color(0xFF50382C), onSurfaceVariant = Color(0xFF795F50),
        surfaceContainer = Color(0xFFFFFBF5), surfaceContainerHighest = Color(0xFFFFFCF9),
        secondaryContainer = Color(0xFFF3E2CE), onSecondaryContainer = Color(0xFF854B2D),
        outlineVariant = Color(0xFFE3CFB9), outline = Color(0xFFA68870), error = Color(0xFFAD4226)
    )
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalTextStyle provides TextStyle(fontSize = 14.sp, color = Ink, fontFamily = font)) {
            content()
        }
    }
}
@Composable fun Label(text: String, modifier: Modifier = Modifier, color: Color = Ink,
                      size: Int = 14, bold: Boolean = false, lines: Int = Int.MAX_VALUE) {
    BasicText(text, modifier, style = LocalTextStyle.current.copy(color = color, fontSize = size.sp,
        lineHeight = (size + 6).sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
        maxLines = lines, overflow = TextOverflow.Ellipsis)
}
@Composable fun Action(text: String, modifier: Modifier = Modifier, filled: Boolean = false,
                       tint: Color = Accent, compact: Boolean = false, click: () -> Unit) {
    Box(modifier.defaultMinSize(minHeight = if (compact) 28.dp else 36.dp)
        .clip(if (compact) RoundedCornerShape(9.dp) else Pill)
        .background(if (filled) tint else Color.Transparent).clickable(role = Role.Button, onClick = click)
        .padding(horizontal = if (compact) 9.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp), contentAlignment = Alignment.Center) {
        Label(text, color = if (filled) MaterialTheme.colorScheme.onPrimary else tint, size = if (compact) 12 else 13, bold = true)
    }
}
@Composable fun Logo(size: Int = 30, color: Color = Accent) {
    val mark = MaterialTheme.colorScheme.onPrimary
    Canvas(Modifier.size(size.dp)) {
        val d = this.size.width
        drawCircle(Brush.linearGradient(listOf(color.copy(alpha = .76f), color)))
        drawLine(mark, Offset(d*.27f,d*.51f), Offset(d*.44f,d*.67f), d*.083f, StrokeCap.Round)
        drawLine(mark, Offset(d*.44f,d*.67f), Offset(d*.74f,d*.34f), d*.083f, StrokeCap.Round)
    }
}

@Composable fun Entry(value: String, placeholder: String, modifier: Modifier = Modifier, secret: Boolean = false,
                      submit: (() -> Unit)? = null, embedded: Boolean = false, change: (String) -> Unit) {
    BasicTextField(value, { change(it.replace("\n"," ").take(500)) },
        modifier.fillMaxWidth().heightIn(min = 44.dp)
            .semantics { contentDescription = placeholder }
            .then(if (embedded) Modifier else Modifier.clip(Pill).background(MaterialTheme.colorScheme.surfaceContainerHighest).border(1.dp, Line, Pill)).padding(horizontal = 12.dp, vertical = 11.dp),
        singleLine = true, textStyle = LocalTextStyle.current.copy(color = Ink, fontSize = 15.sp),
        cursorBrush = SolidColor(Accent),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done,
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text),
        keyboardActions = KeyboardActions(onDone = { submit?.invoke() }),
        decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Label(placeholder, color = Muted)
            inner()
        } })
}

@Composable private fun DelayMenu(minutes: Int, custom: Long?, compact: Boolean, pick: () -> Unit, select: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Action(if (custom == null) "${duration(minutes)}后  ▾" else "${readable(custom)}  ▾",
            Modifier.background(Milk, if (compact) RoundedCornerShape(9.dp) else Pill), compact = compact) { expanded = true }
        DropdownMenu(expanded, { expanded = false }) {
            for (delay in (quickDelays + minutes).distinct()) {
                DropdownMenuItem(text = { Label("${duration(delay)}后") }, onClick = {
                    select(delay); expanded = false
                })
            }
            DropdownMenuItem(text = { Label("指定日期和时间") }, onClick = {
                expanded = false; pick()
            })
        }
    }
}

@Composable internal fun PanelButton(description: String, icon: String, compact: Boolean = false, click: () -> Unit) {
    Box(Modifier.size(if (compact) 32.dp else 38.dp).clip(CircleShape).clickable(role = Role.Button, onClick = click)
        .clearAndSetSemantics { contentDescription = description; role = Role.Button; onClick { click(); true } },
        contentAlignment = Alignment.Center) {
        Label(icon, size = if (compact) 17 else 22, color = Muted)
    }
}

@Composable internal fun PanelActions(ports: Ports, compact: Boolean, settings: () -> Unit) {
    val dark = Paper.luminance() < .5f
    PanelButton(if (dark) "切换浅色" else "切换深色", if (dark) "☼" else "☾", compact) {
        ports.changeTheme(if (dark) Appearance.LIGHT else Appearance.DARK)
    }
    PanelButton("设置", "⚙", compact, settings)
    PanelButton("关闭", "×", compact, ports.dismiss)
}

@Composable fun Panel(ports: Ports, quick: Boolean = false, startSettings: Boolean = false,
                      openAll: (() -> Unit)? = null, onSettings: ((Boolean) -> Unit)? = null,
                      clockSignal: Long? = null) {
    val store = ports.store
    val state by store.state.collectAsState()
    val notice by ports.engine.notice.collectAsState()
    val message by ports.message.collectAsState()
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(startSettings) }
    var history by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Item?>(null) }
    var listId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var routeSequence by remember { mutableStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    val route by ports.route.collectAsState()
    LaunchedEffect(route) {
        route?.let {
            settings = false; selected = null; history=false; listId = it.takeUnless { routeId -> routeId=="@tasks" }
            picking = false
            routeSequence++
            ports.route.compareAndSet(it,null)
        }
    }
    var time by remember { mutableStateOf(now()) }
    LaunchedEffect(clockSignal, state.items, state.lists) {
        while (isActive) {
            val current = now()
            time = current
            if (ports.mobile) {
                delay(5000)
            } else {
                val local = localTime(current)
                val midnight = local.toLocalDate().plusDays(1).atStartOfDay(local.zone).toInstant().toEpochMilli()
                val next = state.items.values.filter { it.active && it.due > current }.minOfOrNull { it.due }
                val nextList = state.lists.values.mapNotNull { it.due }.filter { it > current }.minOrNull()
                delay(minOf(next ?: midnight, nextList ?: midnight, midnight) - current)
            }
        }
    }
    LaunchedEffect(message) {
        if (message.isNotBlank()) { delay(4500); ports.message.compareAndSet(message, "") }
    }
    fun commit(action: suspend () -> Unit) {
        scope.launch {
            try { action(); time = now(); selected = null; ports.sync(false) }
            catch (e: Exception) { ports.message.value = e.message ?: "保存失败，请重试" }
        }
    }
    fun switch(value: Boolean) { selected = null; settings = value; onSettings?.invoke(value) }
    val active = remember(state.items) { state.active() }
    val expired = active.count { it.due <= time }
    Column(Modifier.fillMaxSize().panelFinish(Color(0xFF726867)).padding(horizontal = 21.dp, vertical = 5.dp).imePadding()) {
        if (listId != null && !settings) {
            ChecklistPage(ports,state,listId!!,quick,message,time,routeSequence,
                navigate={ listId=it }, tasks={ history=it; listId=null },
                settings={ switch(true) }, save={ commit(it) })
            return@Column
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Cat("daily", 40)
            Spacer(Modifier.width(9.dp))
            if (picking) Label("选择提醒时间", size = 19, bold = true)
            else if (quick && !settings && selected == null) {
                Label("待办  ${active.size}",Modifier.padding(horizontal=8.dp),Accent,15,true)
                Action("清单  ${state.lists.values.count { !it.deleted }}",tint=Muted){ listId="" }
            } else Label(if (settings) "设置" else if (selected != null) "编辑待办" else "我的待办", size = 19, bold = true)
            Spacer(Modifier.weight(1f))
            if (picking) {
                Action("返回") { picking = false }
                return@Row
            }
            if (settings || selected != null) Action("返回") { switch(false) }
            if (ports.mobile || settings || selected != null) {
                if (!quick && !settings && selected == null) PanelActions(ports, compact = false) { switch(true) }
                else PanelButton("关闭", "×", compact = !ports.mobile, click = ports.dismiss)
            } else if (cloudSyncEnabled) {
                if (state.accountHash.isNotEmpty()) Action("同步") { ports.sync(true) }
                else Action("连接坚果云") { switch(true) }
            }
        }
        if (message.isNotEmpty()) Label(message, Modifier.padding(bottom = 6.dp), Orange, 13, lines = 3)
        var text by rememberSaveableInput()
        var minutes by remember(state.defaultMinutes) { mutableStateOf(state.defaultMinutes) }
        var custom by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
        if (settings) {
            Settings(ports, state, notice) { commit(it) }
            return@Column
        }
        val editing = selected
        if (editing != null) {
            if (state.items[editing.id]?.operation != editing.operation) {
                Label("这条待办已在其他地方更新，请返回查看。")
            } else Editor(editing, ports, picking, { picking = it }) { commit(it) }
            return@Column
        }
        if (picking) {
            TaskTimePicker(custom ?: (now() + minutes * MINUTE), ports, { picking = false }) {
                custom = it
                picking = false
            }
            return@Column
        }
        val focus = remember { FocusRequester() }
        val listState = rememberLazyListState()
        var enteringId by remember { mutableStateOf<String?>(null) }
        val entrance = remember(enteringId) { Animatable(0f) }
        var confirmation by remember { mutableStateOf("") }
        var quickAddedId by remember { mutableStateOf<String?>(null) }
        val list = when {
            history -> state.history()
            !quick -> active
            else -> {
                // Keep a later-due addition visible during the quick panel's confirmation.
                val added = quickAddedId?.let { id -> active.firstOrNull { it.id == id } }
                val first = active.take(3)
                if (added != null && added !in first) first.take(2) + added else first
            }
        }
        LaunchedEffect(enteringId, history, list.any { it.id == enteringId }) {
            val id = enteringId ?: return@LaunchedEffect
            if (history) { enteringId = null; return@LaunchedEffect }
            val position = list.indexOfFirst { it.id == id }
            if (position < 0) return@LaunchedEffect
            // Due-time groups each contribute one header to the lazy list.
            val index = position + if (list.first().due <= time && list[position].due > time) 2 else 1
            withFrameNanos { }
            val layout = listState.layoutInfo
            val row = layout.visibleItemsInfo.firstOrNull { it.key == id }
            if (row == null || row.offset < 0 || row.offset + row.size > layout.viewportEndOffset) {
                listState.scrollToItem(index)
            }
            entrance.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
            enteringId = null
        }
        LaunchedEffect(confirmation, enteringId) {
            if (confirmation.isNotEmpty()) { delay(3200); confirmation = ""; quickAddedId = null }
        }
        fun add() {
            val title = text.trim()
            if (title.isEmpty()) { focus.requestFocus(); return }
            val due = custom ?: (now() + minutes * MINUTE)
            if (due <= now()) { ports.message.value = "请选择未来的日期和时间"; return }
            commit {
                val id = store.add(title, due)
                text = ""; custom = null; minutes = state.defaultMinutes; history = false
                ports.message.value = ""
                if (quick) quickAddedId = id
                enteringId = id
                confirmation = "已添加，将于 ${readable(due)} 提醒"
                if (!ports.mobile) focus.requestFocus()
            }
        }
        LaunchedEffect(Unit) { if (!ports.mobile) focus.requestFocus() }
        if(!quick) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            for (done in listOf(false,true)) {
                val selectedTab = history == done
                val color = if (selectedTab) Accent else Muted
                val caption = if (done) "已完成  ${state.history().size}" else "待处理  ${active.size}"
                Column(Modifier.clickable { history = done }.padding(end=20.dp).width(IntrinsicSize.Max)) {
                    Label(caption, Modifier.padding(vertical=8.dp), color, 13, selectedTab)
                    Spacer(Modifier.fillMaxWidth().height(2.dp).background(if (selectedTab) color else Color.Transparent))
                }
            }
            Label("清单  ${state.lists.values.count { !it.deleted }}",Modifier.clickable { listId="" }.padding(vertical=8.dp),Muted,13)
        }
        if (list.isEmpty()) Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Cat("stars", 80)
                Spacer(Modifier.height(10.dp))
                Label(if (history) "还没有已完成的事项" else "暂时没有待办", bold = true)
                if (!history) Label("写下一件事，${duration(state.defaultMinutes)}后提醒你", color = Muted, size = 13)
            }
        } else LazyColumn(Modifier.weight(1f).padding(top = 6.dp), state = listState,
            verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
            if (history) items(list, key = { it.id }) { item ->
                TaskRow(item, state, time, { selected = item }) { commit { store.snooze(item, state.defaultMinutes) } }
            } else {
                val groups = list.groupBy { it.due <= time }
                for ((overdue,rows) in groups) {
                    item { Label(if (overdue) "已到期 · $expired" else "接下来 · ${rows.size}", Modifier.padding(4.dp),
                        if (overdue) Orange else Muted, 12, true) }
                    items(rows, key = { it.id }) { item ->
                        val motion = if (item.id == enteringId) Modifier.graphicsLayer {
                            val progress = entrance.value
                            alpha = progress
                            translationY = 16.dp.toPx() * (1f - progress)
                        } else Modifier
                        TaskRow(item, state, time, { selected = item }, motion) { commit { ports.complete(item) } }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.dp, Accent.copy(alpha = if (Paper.luminance() > .5f) .44f else .72f), CardShape).padding(bottom=9.dp)) {
            Entry(text, "有什么事想留到以后做？", Modifier.focusRequester(focus), submit = ::add, embedded = true) { text = it }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                DelayMenu(minutes, custom, compact = !ports.mobile, pick = { picking = true }) {
                    minutes = it
                    custom = null
                }
                Spacer(Modifier.weight(1f))
                Action("＋ 添加", filled = true, compact = !ports.mobile, click = ::add)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val status = when {
                !cloudSyncEnabled -> "仅保存在本机"
                notice.isNotBlank() -> notice
                state.accountHash.isEmpty() -> "仅保存在本机"
                state.pending -> "有更改待上传"
                state.lastSync > 0 -> "已同步 · ${readable(state.lastSync)}"
                else -> "等待同步"
            }
            Label(confirmation.ifEmpty { status }, Modifier.weight(1f), if (confirmation.isEmpty()) Muted else Accent, 12, lines = 2)
            if (!ports.mobile) {
                ports.footer()
                PanelActions(ports, compact = true) { switch(true) }
            }
            else if (quick) Action("查看全部  ›") { openAll?.invoke() }
            else if (cloudSyncEnabled) {
                if (state.accountHash.isNotEmpty()) Action("同步") { ports.sync(true) }
                else Action("连接坚果云") { switch(true) }
            }
        }
    }
}

@Composable private fun rememberSaveableInput() = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }

@Composable private fun TaskRow(item: Item, state: State, time: Long, edit: () -> Unit, motion: Modifier = Modifier, toggle: () -> Unit) {
    val light = Paper.luminance() > .5f
    val fill = MaterialTheme.colorScheme.surface.copy(alpha = if (light) .82f else 1f)
    val edge = if (light) Color.White.copy(alpha = .9f) else Line.copy(alpha = .55f)
    Row(motion.fillMaxWidth().clip(CardShape).background(fill).border(1.dp, edge, CardShape).clickable(onClick = edit)
        .padding(end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Checkbox, onClick = toggle)
            .semantics { contentDescription = if (item.active) "标记完成" else "恢复待办" }, contentAlignment = Alignment.Center) {
            val ring = if (item.due <= time) Orange else MaterialTheme.colorScheme.outline
            if (!item.active) Logo(21) else Canvas(Modifier.size(20.dp)) {
                drawCircle(ring, style = Stroke(1.6.dp.toPx()))
            }
        }
        Column(Modifier.weight(1f)) {
            Label(item.title, size = 15, lines = 2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(if (item.active) readable(item.due,time) else "完成于 ${readable(item.edited,time)}",
                    color = if (item.active && item.due <= time) Orange else Muted, size = 12, lines = 1)
                if (cloudSyncEnabled && state.accountHash.isNotEmpty()) Label("  ·  ${state.receipt(item)}", color = Muted, size = 11, lines = 1)
            }
        }
        Label("···", color = Muted, size = 16)
    }
}

@Composable private fun ColumnScope.Editor(item: Item, ports: Ports, picking: Boolean, pick: (Boolean) -> Unit, commit: (suspend () -> Unit) -> Unit) {
    val store = ports.store
    var title by remember { mutableStateOf(item.title) }
    var due by remember { mutableLongStateOf(item.due) }
    if (picking) {
        TaskTimePicker(due, ports, { pick(false) }) {
            due = it
            pick(false)
        }
        return
    }
    var deleting by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Label("创建于 ${readable(item.created)}", color = Muted, size = 13)
        Entry(title, "待办内容") { title = it }
        Label("提醒时间", bold = true)
        Row(Modifier.fillMaxWidth().clip(Pill).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.dp, Line, Pill).clickable(role = Role.Button) { pick(true) }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Label(fullDate(due), Modifier.weight(1f))
            Label("选择时间  ›", color = Accent, size = 13, bold = true)
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (minutes in quickDelays) Action(duration(minutes)) { due = now() + minutes * MINUTE }
        }
        Action(if (item.active) "保存修改" else "恢复待办", Modifier.fillMaxWidth(), true) {
            commit {
                require((item.active && due == item.due) || due > now()) { "请选择未来的日期和时间" }
                store.revise(item,title,due,Status.OPEN)
            }
        }
        if (item.active) Action("标记完成", Modifier.fillMaxWidth().background(Milk,Pill)) { commit { ports.complete(item) } }
        if (deleting) Row {
            Action("确认删除", filled = true, tint = Orange) { commit { store.remove(item) } }
            Action("取消") { deleting = false }
        } else Action("删除待办", tint = Orange) { deleting = true }
    }
}
