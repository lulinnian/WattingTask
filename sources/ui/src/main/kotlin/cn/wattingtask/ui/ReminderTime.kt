package cn.wattingtask.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import cn.wattingtask.*
import java.time.*

@Composable internal fun ColumnScope.TaskTimePicker(
    initial: Long, ports: Ports, cancel: () -> Unit, confirm: (Long) -> Unit
) {
    var date by remember { mutableStateOf(localTime(initial).toLocalDateTime().withSecond(0).withNano(0)) }
    var error by remember { mutableStateOf(false) }
    ports.backHandler(cancel)
    val target = date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CalendarTime(date) { date = it; error = false }
        Label(if (error) "请选择未来的日期和时间" else "提醒时间    ${fullDate(target)}",
            color = if (error) Orange else Accent, size = 13)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Action("取消", Modifier.weight(1f), click = cancel)
        Action("确定", Modifier.weight(2f), filled = true) {
            if (target <= now()) error = true else confirm(target)
        }
    }
}

@Composable internal fun CalendarTime(date:LocalDateTime,change:(LocalDateTime)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
        Action("‹"){change(date.minusMonths(1))}
        Label("${date.year} 年 ${date.monthValue} 月",bold=true)
        Action("›"){change(date.plusMonths(1))}
    }
    val offset=date.withDayOfMonth(1).dayOfWeek.value-1
    val days=date.toLocalDate().lengthOfMonth()
    Column {
        for(r in -1 until (days+offset+6)/7) Row {
            for(c in 0..6){
                val day=r*7+c-offset+1
                Box(Modifier.weight(1f).height(32.dp),contentAlignment=Alignment.Center){
                    if(r==-1)Label("一二三四五六日"[c].toString(),color=Muted,size=12)
                    else if(day in 1..days)Action(day.toString(),Modifier.fillMaxWidth(),date.dayOfMonth==day,compact=true){change(date.withDayOfMonth(day))}
                }
            }
        }
    }
    Row(verticalAlignment=Alignment.CenterVertically){
        Label("时间",Modifier.weight(1f))
        NumberPicker(date.hour,24,"时"){change(date.withHour(it))}
        NumberPicker(date.minute,60,"分"){change(date.withMinute(it))}
    }
}

@Composable private fun NumberPicker(n:Int,max:Int,unit:String,choose:(Int)->Unit){
    var open by remember { mutableStateOf(false) }
    Box {
        Action(n.toString().padStart(2,'0')+" $unit ▾"){open=true}
        DropdownMenu(open,{open=false},modifier=Modifier.heightIn(max=235.dp)){
            for(i in 0 until max)DropdownMenuItem(text={Label("$i $unit")},onClick={choose(i);open=false})
        }
    }
}
