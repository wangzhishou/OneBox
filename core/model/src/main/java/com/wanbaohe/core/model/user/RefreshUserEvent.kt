package com.wanbaohe.core.model.user

import com.shifenmiao.model.user.Login

/** 请求刷新当前登录用户信息(含最新积分余额, 用于广告 SSV 服务端入账后同步余额) */
class RefreshUserEvent(
    val onSuccess: (Login) -> Unit = {},
    val onFailure: (String) -> Unit = {},
)
