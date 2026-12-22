package com.kuralpay.ui.debug

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kuralpay.R
import com.kuralpay.ui.components.EmptyState
import com.kuralpay.ui.components.KuralScreenScaffold

/**
 * Debug tools (debug builds only). Phase 2 adds log-only mode and the raw sample
 * viewer; Phase 3 adds the parser tester; Phase 5 adds the payment simulator.
 */
@Composable
fun DebugScreen() {
    KuralScreenScaffold(title = stringResource(R.string.debug_title)) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                icon = Icons.Filled.BugReport,
                title = stringResource(R.string.debug_title),
                message = stringResource(R.string.debug_body),
            )
        }
    }
}
