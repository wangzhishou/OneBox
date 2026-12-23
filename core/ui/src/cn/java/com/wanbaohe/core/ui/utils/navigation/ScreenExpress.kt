package com.wanbaohe.core.ui.utils.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePackage
import com.wanbaohe.core.ui.R
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("Express")
data class ScreenExpress(
    val num: String? = null,
    val com: String? = null,
    val historyId: String? = null,
) : Screen(
    id = SCREEN_ID,
    title = R.string.express_screen_title,
    subtitle = R.string.express_screen_subtitle,
    name = "Express",
) {
    override val icon: ImageVector?
        get() = Icons.Outlined.LinePackage

    companion object {
        const val SCREEN_ID: Int = 1143
    }
}
