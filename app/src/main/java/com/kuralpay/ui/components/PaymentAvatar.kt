package com.kuralpay.ui.components

import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.kuralpay.domain.Payment
import com.kuralpay.domain.SourceApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * The avatar shown before a payer's name: the icon of the app that reported the payment
 * (Google Pay, PhonePe, a bank app...), read from the phone itself.
 *
 * Kural Pay ships no third-party logos; it shows the launcher icon Android already has for
 * the installed app, like a launcher or the system's app list does. Falls back to an SMS
 * badge for bank SMS, and to the payer's initial when the app isn't installed.
 *
 * Decorative: the row's text already names the app, so screen readers skip the image.
 */
@Composable
fun PaymentAvatar(
    payment: Payment,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val packageName = payment.iconPackage
    val packageManager = LocalContext.current.packageManager
    val sizePx = with(LocalDensity.current) { size.roundToPx() }

    val icon by produceState(
        initialValue = packageName?.let { AppIconCache.peek(it, sizePx) },
        packageName,
        sizePx,
    ) {
        if (packageName != null && value == null) {
            value = withContext(Dispatchers.IO) { AppIconCache.load(packageManager, packageName, sizePx) }
        }
    }

    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = modifier.size(size))
        return
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (payment.sourceApp == SourceApp.BANK_SMS) {
                Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(size / 2))
            } else {
                Text(
                    text = payment.displaySender?.firstOrNull()?.uppercase() ?: "₹",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

/**
 * In-memory cache of other apps' icons, so scrolling a long history doesn't decode
 * the same icon again for every row. Uninstalled packages are remembered too.
 */
private object AppIconCache {

    private val icons = LruCache<String, ImageBitmap>(MAX_ICONS)
    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private const val MAX_ICONS = 32

    private fun key(packageName: String, sizePx: Int) = "$packageName@$sizePx"

    fun peek(packageName: String, sizePx: Int): ImageBitmap? = icons.get(key(packageName, sizePx))

    /** Call off the main thread. Returns null if the app isn't installed or has no icon. */
    fun load(packageManager: PackageManager, packageName: String, sizePx: Int): ImageBitmap? {
        peek(packageName, sizePx)?.let { return it }
        if (packageName in missing || sizePx <= 0) return null
        return try {
            packageManager.getApplicationIcon(packageName)
                .toBitmap(sizePx, sizePx)
                .asImageBitmap()
                .also { icons.put(key(packageName, sizePx), it) }
        } catch (e: PackageManager.NameNotFoundException) {
            missing += packageName
            null
        }
    }
}
