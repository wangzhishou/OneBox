package com.wanbaohe.express.screen

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import com.wanbaohe.express.component.ExpressPage
import com.wanbaohe.express.component.ExpressRouterComponent

@Composable
fun ExpressScreen(component: ExpressRouterComponent) {
    val uiState by component.uiState.collectAsState()
    val inputState = rememberTextFieldState(initialText = component.initialNumInput)

    BackHandler { component.onBackArrow() }

    when (uiState.page) {
        ExpressPage.Main -> ExpressHomeContent(
            component = component,
            uiState = uiState,
            inputState = inputState,
        )
        ExpressPage.Detail -> ExpressDetailContent(
            component = component,
            uiState = uiState,
        )
    }

    ExpressSheets(
        component = component,
        uiState = uiState,
    )
}
