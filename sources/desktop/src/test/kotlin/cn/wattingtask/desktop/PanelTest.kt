package cn.wattingtask.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.text.font.FontFamily
import cn.wattingtask.*
import cn.wattingtask.ui.*
import java.io.File
import kotlin.test.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

class PanelTest {
    @Test fun themeModes() {
        for (systemDark in listOf(false, true)) {
            assertEquals(systemDark, Appearance.SYSTEM.dark(systemDark))
            assertTrue(Appearance.DARK.dark(systemDark))
            assertFalse(Appearance.LIGHT.dark(systemDark))
        }
    }

    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
    @Test fun renderPanelAndPreview() {
        val store = Store.memory()
        val vault = object : Vault {
            override fun read(): SyncLogin? = null
            override fun save(login: SyncLogin?) = Unit
        }
        val dir = File("build/preview").apply { mkdirs() }
        fun render(file: String, quick: Boolean = false, settings: Boolean = false, route:String?=null,phone:Boolean=false) {
            val ports = Ports(store,SyncEngine(store,vault),{},{},{},{},MutableStateFlow(""),mobile = quick || phone,route=MutableStateFlow(route), footer = { KeyboardToggle(true,true) {} })
            val scene = ImageComposeScene(width = if (quick) 360 else 394, height = if (quick) 495 else if(phone)800 else 568) {
                TaskTheme(FontFamily("Microsoft YaHei UI"), dark = file.endsWith("-dark")) { Panel(ports,quick,settings) }
            }
            try {
                repeat(6) { scene.render().close() }
                val data = scene.render().use { it.encodeToData()!!.bytes }
                assertTrue(data.size > 3000)
                File(dir,"$file.png").writeBytes(data)
                if (file=="collection-check") {
                    val id = requireNotNull(route)
                    var time = System.nanoTime()
                    fun click(x:Float,y:Float) {
                        scene.sendPointerEvent(PointerEventType.Press,Offset(x,y))
                        scene.sendPointerEvent(PointerEventType.Release,Offset(x,y))
                        repeat(18) { time+=40_000_000L; scene.render(time).close() }
                    }
                    click(45f,198f)
                    assertEquals(1,store.current.lists.getValue(id).remaining.size)
                    click(45f,198f)
                    val finished=store.current.lists.getValue(id)
                    assertTrue(finished.complete)
                    assertNull(finished.due)
                    click(333f,118f)
                    click(180f,540f)
                    assertEquals(8,store.current.lists.getValue(id).remaining.size)
                }
            } finally { scene.close() }
        }
        render("empty")
        runBlocking {
            store.add("给朋友回复消息", now() - 25*MINUTE)
            store.add("下班前整理会议记录", now() + 48*MINUTE)
            store.add("回家路上买洗衣液")
            store.add("预约周末的羽毛球场", now() + 2*DAY*MINUTE)
        }
        render("desktop-dark")
        render("settings-dark",settings = true)
        render("desktop")
        render("quick",quick = true)
        render("quick-dark",quick = true)
        render("settings",settings = true)
        val id=runBlocking {
            val travel=store.createList("过节回家",0,"身份证\n换洗衣服\n耳机\n家门钥匙\n充电宝\n给爸妈的礼物\n手机充电器\n牙刷")
            val market=store.createList("超市采购",1,"牛奶\n鸡蛋\n西红柿\n面包\n洗衣液")
            val release=store.createList("软件发布检查",2,"运行单元测试\n更新版本号\n生成安装包\n检查更新说明")
            for ((key,n) in listOf(travel to 6, market to 2, release to 2))
                store.changeList(key){l->l.copy(entries=l.entries.mapIndexed { i,x->x.copy(checked=i<n) })}
            store.planList(travel,now()+60*MINUTE)
            store.planList(market,now()+DAY*MINUTE)
            travel
        }
        render("collections",route="")
        render("collection-detail",route=id)
        render("collection-phone",phone=true,route=id)
        render("collection-quick-dark",quick=true,route=id)
        render("collection-quick",quick=true,route="")
        render("collection-check",route=id)
    }
}
