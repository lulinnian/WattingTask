package cn.wattingtask.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cn.wattingtask.app.R

@Composable fun Cat(face: String, size: Int) {
    val drawable = when (face) {
        "stars" -> R.drawable.cat_stars
        "alert" -> R.drawable.cat_alert
        "list0" -> R.drawable.cat_list0
        "list1" -> R.drawable.cat_list1
        "list2" -> R.drawable.cat_list2
        "list3" -> R.drawable.cat_list3
        "list4" -> R.drawable.cat_list4
        "list5" -> R.drawable.cat_list5
        "list6" -> R.drawable.cat_list6
        "list7" -> R.drawable.cat_list7
        "list8" -> R.drawable.cat_list8
        "list9" -> R.drawable.cat_list9
        "list10" -> R.drawable.cat_list10
        else -> R.drawable.cat_daily
    }
    Image(painterResource(drawable), "小黑猫", Modifier.size(size.dp))
}
