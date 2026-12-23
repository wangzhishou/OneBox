/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.bookkeeping.screen.util

import androidx.compose.ui.graphics.vector.ImageVector
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountWallet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBuild
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBusiness
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatBeauty
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatClothing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCatMedicine
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCategory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCreditCard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDiamond
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDumbbell
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiFood
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiPeople
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiTransportation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroup
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroupWork
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLoanCalculator
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocMasterBedroom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocSecondBedroom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNotifications
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePets
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePieChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePiggybank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReceipt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchool
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCheckout
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSportsEsports
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTrendingUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerifiedUser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWorkspacePremium

/**
 * 将记账分类 `iconKey` 映射到项目自有 `24×24` 线性图标库，零位图包体增量。
 */
internal fun bookkeepingCategoryIcon(iconKey: String): ImageVector = when (iconKey) {
    // 支出
    "food" -> Icons.Outlined.LineEmojiFood
    "transport" -> Icons.Outlined.LineEmojiTransportation
    "clothing" -> Icons.Outlined.LineCatClothing
    "shopping" -> Icons.Outlined.LineShoppingCart
    "housing" -> Icons.Outlined.LineLocHome
    "rent" -> Icons.Outlined.LineLocMasterBedroom
    "digital" -> Icons.Outlined.LineDevices
    "beauty" -> Icons.Outlined.LineCatBeauty
    "service" -> Icons.Outlined.LineBuild
    "education" -> Icons.Outlined.LineSchool
    "entertainment" -> Icons.Outlined.LineMovie
    "game" -> Icons.Outlined.LineSportsEsports
    "sports" -> Icons.Outlined.LineDumbbell
    "life" -> Icons.Outlined.LineReceipt
    "subscription" -> Icons.Outlined.LineNotifications
    "travel" -> Icons.Outlined.LineFlight
    "pet" -> Icons.Outlined.LinePets
    "medical" -> Icons.Outlined.LineCatMedicine
    "insurance" -> Icons.Outlined.LineVerifiedUser
    "charity" -> Icons.Outlined.LineStar
    "gift" -> Icons.Outlined.LineDiamond
    "social" -> Icons.Outlined.LineGroup
    "office" -> Icons.Outlined.LineBusiness
    "redpacket", "recv_red" -> Icons.Outlined.LineWorkspacePremium
    "family" -> Icons.Outlined.LineEmojiPeople

    // 入账
    "salary" -> Icons.Outlined.LineAccountWallet
    "bonus" -> Icons.Outlined.LineMedal
    "business" -> Icons.Outlined.LineShoppingCheckout
    "parttime" -> Icons.Outlined.LineGroupWork
    "invest_return" -> Icons.Outlined.LineTrendingUp
    "rental_income" -> Icons.Outlined.LineLocSecondBedroom
    "dividend" -> Icons.Outlined.LinePieChart
    "refund" -> Icons.Outlined.LineRestartAlt

    // 不计入收支 / 通用
    "investment" -> Icons.Outlined.LinePiggybank
    "loan" -> Icons.Outlined.LineLoanCalculator
    "creditcard" -> Icons.Outlined.LineCreditCard
    "transfer", "transfer_out" -> Icons.Outlined.LineSwapHoriz

    else -> Icons.Outlined.LineCategory
}
