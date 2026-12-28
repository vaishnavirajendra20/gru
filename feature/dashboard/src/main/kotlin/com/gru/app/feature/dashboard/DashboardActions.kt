package com.gru.app.feature.dashboard

/** Where the dashboard leads. */
class DashboardActions(
    val open: (String) -> Unit = {},
    val library: () -> Unit = {},
    val ask: () -> Unit = {},
    val models: () -> Unit = {},
    val retry: () -> Unit = {},
    val notebooks: () -> Unit = {},
    val progress: () -> Unit = {},
    val goal: (Int?) -> Unit = {},
)
