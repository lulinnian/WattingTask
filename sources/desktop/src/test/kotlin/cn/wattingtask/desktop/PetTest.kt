package cn.wattingtask.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import cn.wattingtask.ui.TaskTheme
import java.io.File
import kotlin.test.*

class PetTest {
    private var time=0L
    private var choice=0
    private val pet=PetBehaviorController({time},{ choice % it },{12})
    @Test fun behaviorWaitsForDeadlines() {
        pet.options = PetOptions(keyboard = true)
        pet.update()
        assertEquals(15000L,pet.transitionDelay())
        at(15000,Pose.LOOK)
        assertEquals(2000L,pet.transitionDelay())
        at(180000,Pose.SLEEP)
        assertNull(pet.transitionDelay())
        pet.activity()
        assertEquals(330L,pet.transitionDelay())
        at(180330,Pose.TYPE)
        assertEquals(670L,pet.transitionDelay())
        time += 200
        pet.activity()
        assertEquals(1000L,pet.transitionDelay())
        pet.remind()
        assertEquals(2000L,pet.transitionDelay())
        pet.options = PetOptions(leisure=false,sleepMinutes=0)
        at(182530,Pose.IDLE)
        assertNull(pet.transitionDelay())
    }
    private fun at(t:Long,expected:Pose) {
        time=t
        pet.update()
        assertEquals(expected,pet.pose,"time=$t")
    }
    @Test fun occasionalFishingAndCooldown() {
        pet.completed(false)
        at(0,Pose.NOD)
        at(1500,Pose.FISH)
        at(7500,Pose.IDLE)
        pet.completed(true)
        at(7600,Pose.STARS)
        at(9000,Pose.IDLE)
        time=302000
        pet.completed(true)
        at(303500,Pose.FISH)
    }
    @Test fun noRewardWhenDisabledOrUnlucky() {
        choice=1
        pet.completed(true)
        at(1500,Pose.IDLE)
        choice=0
        pet.options=PetOptions(extras=false)
        pet.completed(false)
        at(3100,Pose.IDLE)
    }
    @Test fun dragAndReminderWin() {
        pet.completed(true)
        pet.remind()
        at(1000,Pose.BELL)
        pet.dragging=true
        at(1600,Pose.DRAG)
        pet.dragging=false
        at(1800,Pose.BELL)
        at(2050,Pose.FISH)
        pet.remind()
        at(2200,Pose.BELL)
        at(4100,Pose.IDLE)
    }
    @Test fun offByDefaultAndInterruptible() {
        pet.activity()
        at(10,Pose.IDLE)
        pet.options=PetOptions(keyboard=true)
        pet.show(Pose.FISH)
        pet.activity()
        at(11,Pose.TYPE)
        at(1010,Pose.IDLE)
        at(15010,Pose.LOOK)
        at(30010,Pose.TEA)
        at(60010,Pose.STRETCH)
        at(180010,Pose.SLEEP)
        pet.activity()
        at(180011,Pose.WAKE)
        at(180350,Pose.TYPE)
        pet.reset()
        at(180360,Pose.IDLE)
    }
    @Test fun preferenceRoundTrip() {
        val file=File.createTempFile("pet-settings",".properties")
        try {
            assertEquals(PetOptions(),PetOptions.load(Preferences(file)))
            val custom=PetOptions(false,true,false,false,false,5,15,true)
            custom.save(Preferences(file))
            assertEquals(custom,PetOptions.load(Preferences(file)))
        } finally { file.delete() }
    }
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test fun renderActualFrames() {
        val poses=Pose.entries
        for(p in poses) {
            assertEquals(12*176,sheet(p).width)
            assertEquals((p.frames+11)/12*176,sheet(p).height)
        }
        val scene=ImageComposeScene(width=720,height=432) {
            TaskTheme {
                Column(Modifier.background(Color(0xFFF4E6D5))) {
                    for(row in poses.chunked(5)) Row {
                        for(p in row) Canvas(Modifier.size(144.dp)) {
                            val frame=if(p==Pose.FISH) 100 else p.frames/3
                            drawImage(sheet(p),IntOffset(frame%12*176,frame/12*176),IntSize(176,176),
                                IntOffset(6,6),IntSize(132,132))
                        }
                    }
                }
            }
        }
        try {
            val dir=File("build/preview").apply { mkdirs() }
            scene.render().use { File(dir,"actions.png").writeBytes(it.encodeToData()!!.bytes) }
        } finally { scene.close() }
    }
}
