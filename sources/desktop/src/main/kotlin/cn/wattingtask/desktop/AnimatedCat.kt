package cn.wattingtask.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import cn.wattingtask.ui.*
import kotlinx.coroutines.*

private val sprites = object : LinkedHashMap<Pose,ImageBitmap>(4,.75f,true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pose, ImageBitmap>) = size>3
}
@Synchronized internal fun sheet(pose: Pose) = sprites.getOrPut(pose) {
    val path = "/pet/${pose.name.lowercase()}.png"
    val bytes = Pose::class.java.getResourceAsStream(path)!!.use { it.readBytes() }
    org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
}

@Composable fun AnimatedCat(pet: PetBehaviorController, open: Int, expired: Int, ring:Boolean=true) {
    val pose=pet.pose
    val options=pet.options
    val image=remember(pose) { sheet(pose) }
    val frame=remember(pose) { mutableIntStateOf(0) }
    LaunchedEffect(pose,options.fps) {
        val fps=minOf(options.fps,pose.frames*1000/pose.ms, if (pose == Pose.SLEEP) 4 else 30)
        var last=System.nanoTime()
        var elapsed=0.0
        while(isActive) {
            delay((1000L+fps-1)/fps)
            val now=System.nanoTime()
            elapsed+=(now-last)/1e6 * if(pose==Pose.TYPE) pet.tempo else 1f
            last=now
            frame.intValue=((elapsed%pose.ms)*pose.frames/pose.ms).toInt()
        }
    }
    LaunchedEffect(pose) {
        if(options.sound && ((ring && pose==Pose.BELL) || pose==Pose.STARS || pose==Pose.NOD))
            runCatching { java.awt.Toolkit.getDefaultToolkit().beep() }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val i=frame.intValue
            val unit=image.width/12
            drawImage(image,IntOffset(i%12*unit,i/12*unit),IntSize(unit,unit),
                IntOffset.Zero,IntSize(size.width.toInt(),size.height.toInt()),filterQuality=FilterQuality.Medium)
        }
        val count=if(expired>0) expired else open
        if(count>0) Box(Modifier.align(Alignment.TopEnd).clip(CircleShape)
            .background(if(expired>0) Orange else Accent).size(19.dp),contentAlignment=Alignment.Center) {
            Label(if(count>99) "99+" else count.toString(),color=MaterialTheme.colorScheme.onPrimary,size=10,bold=true)
        }
    }
}

@Composable fun PetSettings(pet: PetBehaviorController, change: (PetOptions)->Unit) {
    val o=pet.options
    Label("桌宠互动",bold=true,size=16)
    @Composable fun toggle(title:String,value:Boolean,update:(Boolean)->PetOptions) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Label(title,Modifier.weight(1f))
            Switch(value,{change(update(it))})
        }
    }
    toggle("桌宠动画",o.animate){o.copy(animate=it)}
    if(!o.animate) return
    toggle("键盘互动",o.keyboard){o.copy(keyboard=it)}
    Label("开启后，小猫会跟着你在其他应用中的打字节奏敲键盘。仅感知活动频率，不读取按键内容。",color=Muted,size=12)
    if(o.keyboard) toggle("跟随打字速度",o.adaptive){o.copy(adaptive=it)}
    toggle("随机休闲动作",o.leisure){o.copy(leisure=it)}
    toggle("趣味彩蛋",o.extras){o.copy(extras=it)}
    Label("完成待办后，小猫偶尔会开心地去钓鱼。",color=Muted,size=12)
    toggle("完成与提醒提示音",o.sound){o.copy(sound=it)}
    Label("自动睡眠",bold=true)
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        for(m in listOf(1,3,5,0)) Action(if(m==0) "关闭" else "$m 分钟",filled=o.sleepMinutes==m){change(o.copy(sleepMinutes=m))}
    }
    Label("动画流畅度",bold=true)
    Row {
        for(fps in listOf(15,30)) Action(if(fps==15) "节能 15 FPS" else "标准 30 FPS",filled=o.fps==fps){change(o.copy(fps=fps))}
    }
    Label("动作预览",bold=true)
    for(group in (listOf(Pose.FISH)+Pose.entries.filter { it!=Pose.FISH }).chunked(3)) {
        Row(Modifier.fillMaxWidth()) {
            for(p in group) Action(p.title,Modifier.weight(1f),filled=pet.pose==p){pet.show(p)}
        }
    }
}

@Composable fun KeyboardToggle(enabled: Boolean, ready: Boolean, toggle: () -> Unit) {
    val status = when {
        !enabled -> "键盘关"
        ready -> "键盘开"
        else -> "连接中"
    }
    val color = if(enabled) Accent else Muted
    Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
        .clickable(onClick=toggle).padding(horizontal=7.dp).height(32.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(6.dp)) { drawCircle(color) }
        Label(status,color=color,size=11,lines=1)
    }
}
