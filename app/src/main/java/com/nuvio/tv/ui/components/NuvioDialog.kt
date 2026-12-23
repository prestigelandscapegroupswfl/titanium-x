package com.nuvio.tv.ui.components

import androidx.compose.ui.unit.sp
import com.nuvio.tv.ui.components.glass.overlayGlass
import com.nuvio.tv.ui.components.glass.GlassWindowDim
import com.nuvio.tv.ui.components.glass.GlassShape
import com.nuvio.tv.ui.components.glass.GlassDialogTheme
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.contentTextDirection

import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.ui.screens.ambient.AmbientDialogEffect

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun NuvioDialog(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    width: Dp = 520.dp,
    titleTextAlign: TextAlign = TextAlign.Start,
    suppressFirstKeyUp: Boolean = true,
    usePlatformDefaultWidth: Boolean = true,
    contentPadding: Dp = NuvioTheme.spacing.xl,
    contentSpacing: Dp = NuvioTheme.spacing.lg,
    /** A short list of actions: narrow, small title, rows close together, like a poster's long press. */
    menu: Boolean = false,
    backgroundContent: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    var isReady by remember { mutableStateOf(!suppressFirstKeyUp) }
    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp.dp - NuvioTheme.spacing.xxxl).coerceAtLeast(320.dp)
    val accent = NuvioTheme.colors.Secondary

    OpenWindows.Track()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = usePlatformDefaultWidth && !menu)
    ) {
        AmbientDialogEffect(onDismiss)
        GlassWindowDim()
        Box(
            modifier = Modifier
                .width(if (menu) 352.dp else width)
                .heightIn(max = maxDialogHeight)
                .overlayGlass(GlassShape, accent)
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (isSelectKey(native.keyCode) || native.keyCode == AndroidKeyEvent.KEYCODE_MENU) {
                        if (native.action == AndroidKeyEvent.ACTION_DOWN && native.repeatCount == 0) {
                            isReady = true
                        }
                        if (!isReady) {
                            return@onPreviewKeyEvent true
                        }
                    }
                    false
                }
        ) {
            GlassDialogTheme {
                backgroundContent()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (menu) 8.dp else contentPadding),
                    verticalArrangement = Arrangement.spacedBy(if (menu) 2.dp else contentSpacing)
                ) {
                    if (menu) {
                        Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 6.dp)) {
                            listOfNotNull(title.takeIf { it.isNotBlank() }, subtitle).forEach { line ->
                                Text(
                                    text = line,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        if (title.isNotBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    textDirection = title.contentTextDirection()
                                ),
                                color = NuvioTheme.colors.TextPrimary,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = titleTextAlign,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NuvioTheme.colors.TextSecondary
                            )
                        }
                    }
                    content()
                }
            }
        }
    }
}

private fun isSelectKey(keyCode: Int): Boolean {
    return keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
}
