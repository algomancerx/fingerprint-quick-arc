package com.quickarc.app.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.quickarc.R
import com.quickarc.common.BuiltInAction
import com.quickarc.common.ShortcutAction

fun builtInIconRes(action: BuiltInAction): Int = when (action) {
    BuiltInAction.WEB_SEARCH -> R.drawable.ic_search
    BuiltInAction.FLASHLIGHT -> R.drawable.ic_flashlight_on
    BuiltInAction.RINGER_TOGGLE -> R.drawable.ic_notifications_off
    BuiltInAction.ADD_EVENT -> R.drawable.ic_event
}

@Composable
fun ActionIcon(
    action: ShortcutAction?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current
) {
    val context = LocalContext.current
    when (action) {
        null -> {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                tint = tint,
                modifier = modifier.size(size)
            )
        }
        is ShortcutAction.BuiltIn -> {
            Icon(
                painter = painterResource(builtInIconRes(action.action)),
                contentDescription = action.label,
                tint = tint,
                modifier = modifier.size(size)
            )
        }
        is ShortcutAction.InstalledApp -> {
            val drawable = remember(action.packageName) {
                runCatching { context.packageManager.getApplicationIcon(action.packageName) }
                    .getOrNull()
            }
            DrawableOrFallback(
                drawable = drawable,
                fallbackRes = R.drawable.ic_apps,
                contentDescription = action.label,
                size = size,
                tint = tint,
                modifier = modifier
            )
        }
        is ShortcutAction.DirectShortcut -> {
            val drawable = remember(action.packageName) {
                runCatching { context.packageManager.getApplicationIcon(action.packageName) }
                    .getOrNull()
            }
            DrawableOrFallback(
                drawable = drawable,
                fallbackRes = R.drawable.ic_bolt,
                contentDescription = action.label,
                size = size,
                tint = tint,
                modifier = modifier
            )
        }
    }
}

@Composable
fun DrawableOrFallback(
    drawable: Drawable?,
    fallbackRes: Int,
    contentDescription: String?,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(drawable) {
        drawable?.let { runCatching { it.toBitmap(width = 96, height = 96).asImageBitmap() }.getOrNull() }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier.size(size)
        )
    } else {
        Icon(
            painter = painterResource(fallbackRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(size)
        )
    }
}
