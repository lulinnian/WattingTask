package cn.wattingtask.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import cn.wattingtask.*
import cn.wattingtask.State
import java.time.*

private val card = RoundedCornerShape(16.dp)
private val tints = listOf(0xc17a3d,0x71987e,0x728ebc,0xca816b,0xa384c4,0xb18d57,0x548d87,0xc66d86,0xbf902c,0x7896bb,0xc77655,0x887c8b)
private fun tint(i:Int) = Color(0xff000000L + tints[i])
@Composable private fun Art(i:Int, size:Int) {
    Box(Modifier.size(size.dp).background(tint(i).copy(alpha=.18f), RoundedCornerShape((size/3).dp)),contentAlignment=Alignment.Center) {
        Cat(if(i==11) "daily" else "list$i", size*4/5)
    }
}
@Composable private fun Bar(l:Checklist) {
    val ratio by animateFloatAsState(l.entries.count { it.checked }.toFloat()/l.entries.size.coerceAtLeast(1))
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Muted.copy(alpha=.17f))) {
        Box(Modifier.fillMaxWidth(ratio).fillMaxHeight().background(tint(l.icon),CircleShape))
    }
}
private fun Checklist.stamp(time:Long) = when {
    complete -> "全部已确认"
    due == null -> "未设置提醒"
    else -> (if (due!! <= time) "已到期 · " else "") + readable(due!!)
}
private data class Edit(val mode:String, val list:Checklist?=null,val entry:ChecklistEntry?=null)

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun ColumnScope.ChecklistPage(ports:Ports,state:State,id:String,quick:Boolean,message:String,time:Long,routeSequence:Int,
    navigate:(String)->Unit,tasks:(Boolean)->Unit,settings:()->Unit,save:(suspend ()->Unit)->Unit) {
    val store=ports.store
    val lists=remember(state.lists){state.collections()}
    val l=state.lists[id]?.takeUnless { it.deleted }
    var edit by remember(id,routeSequence) { mutableStateOf<Edit?>(null) }
    var folded by rememberSaveable(id) { mutableStateOf(false) }
    var draft by rememberSaveable(id) { mutableStateOf("") }
    val scroll=key(id) { rememberLazyListState() }
    var reveal by remember(id) { mutableStateOf<String?>(null) }
    val back = { if(edit!=null) edit=null else if(l!=null) navigate("") else tasks(false) }
    ports.backHandler(back)
    if(message.isNotBlank()) Label(message,color=Orange,size=12,lines=2)
    val dialog=edit
    if(dialog!=null) {
        key(dialog) {
            EditPage(dialog,store,{edit=it},{ target ->
                if (dialog.mode=="重新使用" && target==id) {
                    folded=false
                    scroll.requestScrollToItem(0)
                }
                navigate(target)
            },save)
        }
        return
    }
    if(l==null) {
        Row(Modifier.fillMaxWidth().padding(top=9.dp),verticalAlignment=Alignment.CenterVertically) {
            Cat("daily",38)
            if(quick) {
                Action("待办  ${state.active().size}",tint=Muted){tasks(false)}
                Label("清单  ${lists.size}",Modifier.weight(1f),Accent,15,true)
            } else Label("我的清单",Modifier.weight(1f).padding(start=7.dp),size=19,bold=true)
            if(quick) Action("关闭",click=ports.dismiss)
            else if(ports.mobile) PanelActions(ports,false,settings)
        }
        if(!quick) Row(verticalAlignment=Alignment.CenterVertically) {
            Action("待处理  ${state.active().size}",tint=Muted,compact=true){tasks(false)}
            Action("已完成  ${state.history().size}",tint=Muted,compact=true){tasks(true)}
            Column {
                Label("清单  ${lists.size}",Modifier.padding(8.dp),Accent,13,true)
                Spacer(Modifier.width(54.dp).height(2.dp).background(Accent))
            }
        }
        if(lists.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            Column(horizontalAlignment=Alignment.CenterHorizontally){Cat("daily",75);Label("还没有清单",bold=true)}
        } else LazyColumn(Modifier.weight(1f).padding(vertical=8.dp),state=scroll,verticalArrangement=Arrangement.spacedBy(10.dp)){
            items(lists,key={it.id}) { row ->
                val manage={edit=Edit("管理清单",row)}
                Row(Modifier.fillMaxWidth().clip(card).background(MaterialTheme.colorScheme.surface)
                    .combinedClickable(onLongClick=if(quick)null else manage,onClick={navigate(row.id)})
                    .padding(horizontal=13.dp,vertical=if(quick) 8.dp else 12.dp),verticalAlignment=Alignment.CenterVertically){
                    Art(row.icon,if(quick)46 else 56)
                    Column(Modifier.weight(1f).padding(start=13.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Label(row.name,Modifier.weight(1f),size=16,bold=true,lines=1)
                            if(!quick) Action("•••",compact=true,tint=Muted,click=manage)
                        }
                        Row(Modifier.padding(top=3.dp,bottom=8.dp)){
                            Label(row.stamp(time),Modifier.weight(1f),if((row.due?:Long.MAX_VALUE)<=time)Orange else Muted,12,lines=1)
                            Label("${row.entries.count{it.checked}} / ${row.entries.size}",color=Muted,size=12,bold=true)
                        }
                        Bar(row)
                    }
                }
            }
        }
        Action(if(quick)"查看全部  ›" else "＋  新建清单",Modifier.fillMaxWidth(),true){
            if(quick) ports.expandLists("") else edit=Edit("新建清单")
        }
        Row(Modifier.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
            Label("仅保存在本机",Modifier.weight(1f),Muted,12)
            if(!ports.mobile)PanelActions(ports,true,settings)
        }
        return
    }
    val left=l.remaining
    val done=l.entries.filter { it.checked }
    val count=l.entries.size
    Row(Modifier.padding(top=9.dp),verticalAlignment=Alignment.CenterVertically){
        Action("‹ 返回",compact=true){navigate("")}
        Art(l.icon,34)
        Label(l.name,Modifier.weight(1f).padding(start=7.dp),size=17,bold=true,lines=1)
        if(quick) Action("完整编辑",compact=true){ports.expandLists(id)}
        else Action("•••"){edit=Edit("管理清单",l)}
    }
    Row(Modifier.padding(vertical=7.dp)){
        Label("已确认  ${done.size} / $count",Modifier.weight(1f),size=13)
        Label("${(done.size*100+count/2)/count.coerceAtLeast(1)}%",size=13,bold=true)
    }
    Bar(l)
    if(left.isNotEmpty()) Row(Modifier.padding(top=10.dp).fillMaxWidth().clip(card)
        .background(MaterialTheme.colorScheme.surface).clickable { edit=Edit("清单提醒",l) }.padding(11.dp)){
        Label(l.stamp(time),Modifier.weight(1f),if((l.due?:Long.MAX_VALUE)<=time)Orange else Accent,13)
        Label(if(l.due==null)"设置提醒" else "修改",color=Accent,size=13,bold=true)
    }
    LaunchedEffect(reveal,l.entries){
        val target=reveal ?: return@LaunchedEffect
        val i=left.indexOfFirst { it.id==target }
        if(i>=0){scroll.scrollToItem(i+1);reveal=null}
    }
    fun LazyListScope.rows(entries: List<ChecklistEntry>){
        items(entries,key={it.id}) { x ->
            val green=if(Paper.luminance()>.5f)Color(0xff427356) else Color(0xff98d3b4)
            Row(Modifier.animateItem().fillMaxWidth().clip(card).background(MaterialTheme.colorScheme.surface.copy(alpha=if(x.checked).45f else 1f)),
                verticalAlignment=Alignment.CenterVertically){
                Row(Modifier.weight(1f).heightIn(min=46.dp).clickable(role=Role.Checkbox){
                    save {
                        store.changeList(id){ list -> list.copy(entries=list.entries.map { if(it.id==x.id) it.copy(checked=!x.checked) else it }) }
                        if(!x.checked && store.current.lists[id]?.complete==true)ports.celebrateList()
                    }
                }.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(21.dp).border(1.5.dp,if(x.checked)green else Muted,CircleShape)
                        .background(if(x.checked)green else Color.Transparent,CircleShape),contentAlignment=Alignment.Center){
                        if(x.checked)Label("✓",color=Paper,bold=true)
                    }
                    androidx.compose.foundation.text.BasicText(x.name,Modifier.padding(start=10.dp),style=LocalTextStyle.current.copy(
                        color=if(x.checked)Muted else Ink,textDecoration=if(x.checked)androidx.compose.ui.text.style.TextDecoration.LineThrough else null))
                }
                if(!quick)Action("•••",compact=true,tint=Muted){edit=Edit("编辑清单项",l,x)}
            }
        }
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical=8.dp),state=scroll,verticalArrangement=Arrangement.spacedBy(6.dp)){
        item {
            if(count==0)Label("还没有清单项",color=Muted)
            else if(l.complete) Row(verticalAlignment=Alignment.CenterVertically){
                Cat("stars",48)
                Label(if(l.icon==0)"全部确认，安心出发！" else "全部确认，做得好！",Modifier.weight(1f),size=13,bold=true)
                Action("重新使用",compact=true){edit=Edit("重新使用",l)}
            } else Label("未确认 · ${left.size}",Modifier.padding(4.dp),Muted,13,true)
        }
        rows(left)
        if(done.isNotEmpty()) item { Action("已确认 · ${done.size}  "+if(folded)"›" else "⌄",tint=Muted){folded=!folded} }
        if(!folded)rows(done)
    }
    if(!quick) {
        val focus=remember{FocusRequester()}
        fun add(){
            val batch=parseEntries(draft)
            if(batch.isEmpty()){focus.requestFocus();return}
            val input=draft
            save {
                store.changeList(id){it.copy(entries=it.entries+batch)}
                if(draft==input)draft=""
                reveal=batch.first().id
            }
        }
        Row(Modifier.padding(bottom=10.dp).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHighest,card)
            .border(1.dp,Line,card).padding(6.dp),verticalAlignment=Alignment.CenterVertically){
            Multi(draft,"添加清单项，可粘贴多行",Modifier.weight(1f).focusRequester(focus)
                .onPreviewKeyEvent { if(it.type==KeyEventType.KeyDown && it.key==Key.Enter && !it.isShiftPressed){add();true}else false },submit=::add){draft=it}
            Action("＋",filled=true,click=::add)
        }
    }
}

@Composable private fun Multi(value:String,hint:String,mod:Modifier,submit:(()->Unit)?=null,change:(String)->Unit){
    BasicTextField(value,change,mod.padding(8.dp),maxLines=4,
        keyboardOptions=KeyboardOptions(imeAction=if(submit==null)ImeAction.Default else ImeAction.Done),
        keyboardActions=KeyboardActions(onDone={submit?.invoke()}),
        textStyle=LocalTextStyle.current.copy(color=Ink),
        cursorBrush=SolidColor(Accent),decorationBox={inner->Box{if(value.isEmpty())Label(hint,color=Muted,size=13);inner()}})
}


@Composable private fun ColumnScope.EditPage(e:Edit,store:Store,show:(Edit?)->Unit,navigate:(String)->Unit,save:(suspend ()->Unit)->Unit){
    val l=e.list
    val x=e.entry
    var name by remember { mutableStateOf(x?.name?:l?.name.orEmpty()) }
    var icon by remember { mutableIntStateOf(l?.icon?:0) }
    var batch by remember { mutableStateOf("") }
    val reset=e.mode=="重新使用"
    val initial=remember { if(!reset)l?.due?.takeIf { it>now() } else null }
    var choice by remember { mutableIntStateOf(if(initial==null)0 else -1) }
    var date by remember { mutableStateOf(localTime(initial?:now()+60*MINUTE).toLocalDateTime().withSecond(0).withNano(0)) }
    var saving by remember { mutableStateOf(false) }
    val form=e.mode!="管理清单"
    Row(Modifier.padding(top=12.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically){
        Label(e.mode,Modifier.weight(1f),size=18,bold=true)
        Action("取消"){show(null)}
    }
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
        if(l!=null)Label(l.name,color=Muted,lines=2)
        when(e.mode){
            "管理清单" -> {
                Action("修改名称和图标",Modifier.fillMaxWidth()){show(Edit("编辑清单",l))}
                if(l!!.remaining.isNotEmpty())Action("设置或取消提醒",Modifier.fillMaxWidth()){show(Edit("清单提醒",l))}
                Action("重新使用",Modifier.fillMaxWidth()){show(Edit("重新使用",l))}
                Action("删除清单",Modifier.fillMaxWidth(),tint=Orange){show(Edit("删除清单",l))}
            }
            "编辑清单","新建清单" -> {
                Entry(name,"清单名称，例如周末露营"){name=it.take(60)}
                Label("选择图标",color=Muted,size=13)
                for(r in 0..1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    for(i in 6*r until 6*r+6) Box(Modifier.weight(1f).aspectRatio(1f).clip(card).clickable{icon=i}
                        .then(if(i==icon)Modifier.border(2.dp,Accent,card) else Modifier),contentAlignment=Alignment.Center){Art(i,43)}
                }
                if(l==null){
                    Label("清单项（选填）",color=Muted,size=13)
                    Multi(batch,"一行一项，可批量粘贴",Modifier.fillMaxWidth().heightIn(min=82.dp).background(MaterialTheme.colorScheme.surface,card)){batch=it}
                }
            }
            "编辑清单项" -> {
                Entry(name,"清单项名称"){name=it}
                Action("删除此项",tint=Orange){show(e.copy(mode="删除清单项"))}
            }
            "删除清单" -> Label("将删除清单和其中全部 ${l!!.entries.size} 项，并取消提醒。此操作无法撤销。")
            "删除清单项" -> Label("确定删除「${x!!.name}」吗？")
            else -> {
                if(reset)Label("清除全部勾选和旧提醒，保留 ${l!!.entries.size} 项内容及顺序。",size=13)
                if(l!!.entries.isNotEmpty()){
                    Label("到点只提醒未确认项，全部确认后自动取消。",size=13,color=Muted)
                    for(row in listOf(listOf(0,5,10),listOf(30,60,-1))) Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        for(m in row)Action(when(m){0->"不提醒";-1->"指定时间";else->duration(m)+"后"},Modifier.weight(1f),choice==m,compact=true){choice=m}
                    }
                    if(choice==-1) CalendarTime(date){date=it}
                    if(choice!=0)Label("预计提醒  "+fullDate(if(choice<0)date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() else now()+choice*MINUTE),color=Accent,size=13)
                }
            }
        }
    }
    if(form) Action(when(e.mode){"新建清单"->"创建清单";"重新使用"->"确认重置";"删除清单","删除清单项"->"确认删除";else->"保存"},
        Modifier.fillMaxWidth().padding(vertical=10.dp),true,if(e.mode.startsWith("删除"))Orange else Accent) {
        if(!saving){
            saving=true
            save {
                try {
                    var target:String?=null
                    when(e.mode){
                        "新建清单" -> target=store.createList(name,icon,batch)
                        "编辑清单" -> store.changeList(l!!.id){it.copy(name=name.trim(),icon=icon)}
                        "删除清单" -> {store.changeList(l!!.id){it.copy(deleted=true,entries=emptyList())};target=""}
                        "编辑清单项" -> store.changeList(l!!.id){it.copy(entries=it.entries.map { a->if(a.id==x!!.id)a.copy(name=name.trim()) else a })}
                        "删除清单项" -> store.changeList(l!!.id){it.copy(entries=it.entries.filterNot { a->a.id==x!!.id })}
                        else -> {
                            val due=when(choice){0->null;-1->date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();else->now()+choice*MINUTE}
                            store.planList(l!!.id,due,reset)
                            if(reset)target=l.id
                        }
                    }
                    show(null)
                    target?.let(navigate)
                } finally { saving=false }
            }
        }
    }
}
