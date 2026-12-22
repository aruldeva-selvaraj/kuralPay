package com.kuralpay.ui.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.kuralpay.R
import com.kuralpay.ui.components.EmptyState
import com.kuralpay.ui.components.KuralScreenScaffold
import com.kuralpay.ui.theme.KuralPayTheme

/**
 * History skeleton. Search, app filters, date range, paging and CSV export
 * arrive in Phase 6.
 */
@Composable
fun HistoryScreen() {
    KuralScreenScaffold(title = stringResource(R.string.nav_history)) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                icon = Icons.Filled.History,
                title = stringResource(R.string.history_empty_title),
                message = stringResource(R.string.history_empty_body),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryPreview() {
    KuralPayTheme(dynamicColor = false) { HistoryScreen() }
}
