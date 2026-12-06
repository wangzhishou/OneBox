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

package com.shifenmiao.login.state

import com.shifenmiao.model.login.ErrorState


/**
 * Registration State holding ui input values
 */
data class RegistrationState(
    val emailId: String = "",
    val username: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val captchaRequired: Boolean = false,
    val captchaToken: String = "",
    val captchaImageBase64: String? = null,
    val captchaCode: String = "",
    val isCaptchaLoading: Boolean = false,
    val errorState: RegistrationErrorState = RegistrationErrorState(),
    val isSubmitting: Boolean = false,
    val isRegistrationSuccessful: Boolean = false
)

/**
 * Error state in registration holding respective
 * text field validation errors
 */
data class RegistrationErrorState(
    val emailIdErrorState: ErrorState = ErrorState(),
    val usernameErrorState: ErrorState = ErrorState(),
    val passwordErrorState: ErrorState = ErrorState(),
    val confirmPasswordErrorState: ErrorState = ErrorState(),
    val captchaErrorState: ErrorState = ErrorState(),
)