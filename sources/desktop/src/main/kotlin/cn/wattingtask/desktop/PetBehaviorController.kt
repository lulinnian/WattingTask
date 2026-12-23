package cn.wattingtask.desktop

import androidx.compose.runtime.*
import java.time.LocalTime
import kotlin.random.Random

enum class Pose(val title: String, val ms: Int, val frames: Int) {
    IDLE("待机",4000,48), TYPE("敲键盘",1000,24), TEA("喝茶",4000,72),
    SLEEP("睡觉",3000,24), WAKE("惊醒",500,15), BELL("摇铃",2000,60),
    FISH("开心钓鱼",6000,144), NOD("点头",1500,30), STARS("全部完成",1500,30),
    DRAG("拎起",1000,16), HOVER("抬头",1000,16), ANNOYED("嫌弃",1500,24),
    STRETCH("伸懒腰",3000,48), NIGHT("深夜加班",2000,48), LOOK("歪头",2000,24)
}

data class PetOptions(val animate: Boolean = true, val keyboard: Boolean = false,
    val adaptive: Boolean = true, val leisure: Boolean = true, val extras: Boolean = true,
    val sleepMinutes: Int = 3, val fps: Int = 30, val sound: Boolean = false) {
    companion object {
        fun load(p: Preferences) = PetOptions(p.number("animate",1)==1,p.number("keyboard",0)==1,
            p.number("adaptive",1)==1,p.number("leisure",1)==1,p.number("extras",1)==1,
            p.number("sleepMinutes",3).coerceIn(0,60), if(p.number("fps",30)==15) 15 else 30,p.number("sound",0)==1)
    }
    fun save(p: Preferences) {
        fun Boolean.bit() = if(this) 1 else 0
        p.set("animate" to animate.bit(),"keyboard" to keyboard.bit(),"adaptive" to adaptive.bit(),
            "leisure" to leisure.bit(),"extras" to extras.bit(),"sleepMinutes" to sleepMinutes,
            "fps" to fps,"sound" to sound.bit())
    }
}

// All inputs are delivered on the UI thread. Time is monotonic and independent of task deadlines.
class PetBehaviorController(
    private val clock: () -> Long = { System.nanoTime()/1_000_000 },
    private val roll: (Int) -> Int = { Random.nextInt(it) },
    private val hour: () -> Int = { LocalTime.now().hour }
) {
    var options by mutableStateOf(PetOptions())
    var dragging by mutableStateOf(false)
    var hovering by mutableStateOf(false)
    var pose by mutableStateOf(Pose.IDLE)
        private set
    var tempo by mutableFloatStateOf(1f)
        private set
    private var lastActivity = clock()
    private var typingUntil = lastActivity
    private var sessionStart = lastActivity
    private var nextIdle = lastActivity + 15000
    private var lastClick = lastActivity
    private var clicks = 0
    private var bellUntil = Long.MIN_VALUE
    private var happyUntil = Long.MIN_VALUE
    private var happy = Pose.NOD
    private var wakeUntil = Long.MIN_VALUE
    private var fishAt: Long? = null
    private var nextFish = Long.MIN_VALUE
    private var nextSurprise = Long.MIN_VALUE
    private var extraUntil = Long.MIN_VALUE
    private var extra = Pose.IDLE
    private var previewUntil = Long.MIN_VALUE
    private var preview = Pose.IDLE
    private var idleUntil = Long.MIN_VALUE
    private var idlePose = Pose.IDLE
    private var lastPulse = lastActivity
    private var pulses = 0
    var transitionAt by mutableStateOf<Long?>(null)
        private set
    fun transitionDelay() = transitionAt?.let { (it - clock()).coerceAtLeast(0L) }

    fun reset() {
        lastActivity = clock()
        typingUntil = lastActivity
        sessionStart = lastActivity
        nextIdle = lastActivity + 15000
        fishAt = null
        clicks = 0
        hovering = false
        dragging = false
        bellUntil = Long.MIN_VALUE
        happyUntil = Long.MIN_VALUE
        wakeUntil = Long.MIN_VALUE
        extraUntil = Long.MIN_VALUE
        previewUntil = Long.MIN_VALUE
        idleUntil = Long.MIN_VALUE
        tempo = 1f
        pose = Pose.IDLE
        update()
    }
    fun completed(all: Boolean) {
        val t = clock()
        happy = if (all) Pose.STARS else Pose.NOD
        happyUntil = t + happy.ms
        lastActivity = t
        nextIdle = t + 15000
        idleUntil = t
        extraUntil = t
        previewUntil = t
        if (options.extras && t >= nextFish && (fishAt != null || roll(4)==0)) fishAt = happyUntil
        update()
    }
    fun remind() {
        bellUntil = clock()+Pose.BELL.ms
        previewUntil = Long.MIN_VALUE
        idleUntil = Long.MIN_VALUE
        update()
    }
    fun dismissReminder() { bellUntil = Long.MIN_VALUE; update() }
    fun show(p: Pose) {
        preview = p
        previewUntil = clock()+p.ms
        update()
    }
    fun click() {
        val t = clock()
        clicks = if(t-lastClick < 500) clicks+1 else 1
        lastClick = t
        if(clicks>=3 && options.extras) { show(Pose.ANNOYED); clicks=0 }
    }
    fun activity() {
        if(!options.keyboard || !options.animate) return
        val t = clock()
        if (pose == Pose.SLEEP) wakeUntil = t + 330
        if (t >= typingUntil) { sessionStart=t; tempo=1f; pulses=0; lastPulse=t }
        pulses++
        if(t-lastPulse >= 250) {
            tempo = if(options.adaptive) (pulses*75f/(t-lastPulse)).coerceIn(.85f,2f) else 1f
            pulses=0
            lastPulse=t
        }
        lastActivity=t
        nextIdle=t+15000
        typingUntil=t+1000
        idleUntil=t
        previewUntil=t
        if (options.extras && t>=nextSurprise && t-sessionStart>=30000) {
            nextSurprise=t+60000
            val night=hour() !in 5..22
            if (t-sessionStart>=300000 && roll(5)==0) extra=Pose.TEA
            else if (night && roll(4)==0) extra=Pose.NIGHT
            else { update(); return }
            extraUntil=t+extra.ms
            nextSurprise=t+300000
        }
        update()
    }
    fun update() {
        val t=clock()
        val quiet=t-lastActivity
        val due=fishAt
        if (due!=null && (t>due+30000 || !options.extras)) fishAt=null
        pose = when {
            dragging -> Pose.DRAG
            t<bellUntil -> Pose.BELL
            t<happyUntil -> happy
            t<wakeUntil -> Pose.WAKE
            t<previewUntil -> preview
            t<extraUntil && options.extras -> extra
            t<typingUntil && options.keyboard -> Pose.TYPE
            fishAt!=null && t>=fishAt!! -> {
                fishAt=null
                nextFish=t+300000
                idleUntil=t+Pose.FISH.ms
                idlePose=Pose.FISH
                idlePose
            }
            t<idleUntil && idlePose==Pose.FISH && options.extras -> Pose.FISH
            hovering -> Pose.HOVER
            options.sleepMinutes>0 && quiet>=options.sleepMinutes*60000L -> Pose.SLEEP
            t<idleUntil && options.leisure -> idlePose
            t>=nextIdle && options.leisure -> {
                nextIdle=t+15000
                idlePose=when {
                    quiet>=60000 && quiet%60000<15000 -> Pose.STRETCH
                    quiet>=30000 && roll(2)==0 -> Pose.TEA
                    else -> Pose.LOOK
                }
                idleUntil=t+idlePose.ms
                idlePose
            }
            else -> Pose.IDLE
        }
        // External events call update() immediately. Only schedule time-driven changes.
        val sleepAt = lastActivity + options.sleepMinutes * 60000L
        transitionAt = when {
            dragging -> null
            t < bellUntil -> bellUntil
            t < happyUntil -> happyUntil
            t < wakeUntil -> wakeUntil
            t < previewUntil -> previewUntil
            t < extraUntil && options.extras -> extraUntil
            t < typingUntil && options.keyboard -> typingUntil
            pose == Pose.FISH -> idleUntil
            hovering || pose == Pose.SLEEP -> null
            else -> listOfNotNull(
                sleepAt.takeIf { options.sleepMinutes > 0 },
                (if (idleUntil > t) idleUntil else nextIdle).takeIf { options.leisure }
            ).minOrNull()
        }
    }
}
