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

package com.wanbaohe.profile.screen

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.pay.PayState
import com.shifenmiao.model.state.UIState
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.profile.components.NeedCoffeeTextInfo
import com.wanbaohe.profile.viewmodel.PayComponent

@Composable
fun BuyCoffeeDialogModalSheet(
    appComponent: AppComponent,
    loginComponent: LoginComponent,
    payComponent: PayComponent,
    uiState: UIState,
) {
    val payUIState = payComponent.payUIState
    if (payUIState.payState == PayState.SUCCESS) {
        appComponent.hideBuyCoffeeDialogModalSheet()
        payComponent.setPayDefaultState()
    }
    EnhancedModalBottomSheet(
        visible = uiState.showBuyCoffeeDialog,
        onDismiss = {
            appComponent.hideBuyCoffeeDialogModalSheet()
        },
        title = stringResource(id = R.string.need_coffee),
        enableBackHandler = true,
    ) {
        BuyCoffeeBody(
            modifier = Modifier.background(MaterialTheme.colorScheme.surface),
            loginComponent = loginComponent,
            payComponent = payComponent,
            onNavigateToAdWatch = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.AdWatch)
            },
            onNavigateToPlayGame = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.Survive30s)
            },
            onNavigateToPinball = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.Pinball)
            },
            onNavigateToSnake = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.Snake)
            },
            onNavigateToXiangqi = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.XiangqiRouter())
            },
            onNavigateToChess = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.ChessRouter())
            },
            onNavigateToGomoku = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.GomokuRouter())
            },
            onNavigateToAddEngine = {
                appComponent.hideBuyCoffeeDialogModalSheet()
                appComponent.onNavigate(Screen.AISettings())
            }
        ) {
            NeedCoffeeTextInfo()
        }
    }
}
