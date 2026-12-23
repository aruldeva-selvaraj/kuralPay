package com.kuralpay.ui.components

import androidx.compose.runtime.Composable

/**
 * Play build: installed from Google Play, so Android never restricts the notification-access
 * switch. Intentionally empty; the sideload help lives in the "full" flavor only.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun RestrictedSettingsHint(onOpenAppInfo: () -> Unit) = Unit
