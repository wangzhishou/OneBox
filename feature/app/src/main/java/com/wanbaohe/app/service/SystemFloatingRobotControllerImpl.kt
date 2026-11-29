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

package com.wanbaohe.app.service

import android.content.Context
import com.shifenmiao.common.robot.SystemFloatingRobotController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultSystemFloatingRobotController @Inject constructor(
    @ApplicationContext private val context: Context,
) : SystemFloatingRobotController {

    override val isSupported: Boolean
        get() = FloatingRobotService.isOverlaySupported(context)

    override val isRunning: StateFlow<Boolean>
        get() = FloatingRobotService.isRunning

    override fun hasOverlayPermission(): Boolean =
        FloatingRobotService.hasOverlayPermission(context)

    override fun setEnabled(enabled: Boolean): Boolean =
        FloatingRobotService.setFloatingRobotEnabled(context, enabled)

    override fun resumePendingEnableIfGranted(): Boolean =
        FloatingRobotService.resumePendingEnableIfGranted(context)

    override fun requestOverlayPermission() {
        FloatingRobotService.requestOverlayPermission(context)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class FloatingRobotModule {
    @Binds
    @Singleton
    abstract fun bindSystemFloatingRobotController(
        impl: DefaultSystemFloatingRobotController,
    ): SystemFloatingRobotController
}
