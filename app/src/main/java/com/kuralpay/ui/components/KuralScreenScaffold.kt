package com.kuralpay.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Standard screen frame: a top app bar plus content. The bottom navigation bar and
 * its insets are owned by the root Scaffold, so this one consumes no window insets
 * except the status bar (handled by [TopAppBar]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KuralScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text(title) }, actions = actions) },
        floatingActionButton = floatingActionButton,
        content = content,
    )
}
