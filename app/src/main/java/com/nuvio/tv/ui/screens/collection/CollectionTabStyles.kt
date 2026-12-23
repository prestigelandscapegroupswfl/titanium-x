package com.nuvio.tv.ui.screens.collection

import android.content.Context
import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme

/**
 * How the catalogs of a collection are switched (Nuvio Legacy, "Tab style"): the usual row of
 * chips, a glass bar centred in the header, a drop-down menu, or pages that Left/Right turn.
 */
enum class CollectionTabStyle { CHIPS, BAR, MENU, PAGES }

internal object CollectionTabStylePrefs {
    private const val PREFS = "collection_view"
    private const val KEY = "tab_style"

    fun get(context: Context): CollectionTabStyle =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
            ?.let { name -> CollectionTabStyle.entries.firstOrNull { it.name == name } }
            ?: CollectionTabStyle.CHIPS

    fun set(context: Context, style: CollectionTabStyle) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, style.name).apply()
    }
}

@Composable
internal fun CollectionTabStyle.label(): String = stringResource(
    when (this) {
        CollectionTabStyle.CHIPS -> R.string.collection_tabs_chips
        CollectionTabStyle.BAR -> R.string.collection_tabs_bar
        CollectionTabStyle.MENU -> R.string.collection_tabs_menu
        CollectionTabStyle.PAGES -> R.string.collection_tabs_pages
    }
)

@Composable
internal fun FolderTab.displayLabel(): String =
    if (isAllTab) stringResource(R.string.collections_tab_all) else label

/** The glass bar: every catalog in one frosted pill, the open one filled with the accent. */
@Composable
internal fun CollectionTabBar(
    tabs: List<FolderTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onClickTab: (Int) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val pill = RoundedCornerShape(50)
    val accent = NuvioTheme.colors.Secondary
    val onAccent = com.nuvio.tv.ui.theme.readableOn(accent)
    Row(
        modifier = modifier
            .clip(pill)
            .background(Color.White.copy(alpha = 0.08f), pill)
            .border(1.dp, Color.White.copy(alpha = 0.09f), pill)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            var focused by remember { mutableStateOf(false) }
            val container by animateColorAsState(
                when {
                    focused -> accent
                    selected -> Color.White.copy(alpha = 0.16f)
                    else -> Color.Transparent
                },
                animationSpec = tween(160),
                label = "tabBar"
            )
            Surface(
                onClick = { onClickTab(index) },
                modifier = Modifier
                    .height(40.dp)
                    .then(if (selected) Modifier.focusRequester(focusRequester) else Modifier)
                    .onFocusChanged {
                        focused = it.isFocused
                        if (it.isFocused) onSelect(index)
                    },
                shape = ClickableSurfaceDefaults.shape(pill),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = container,
                    focusedContainerColor = container,
                    contentColor = Color.White.copy(alpha = if (selected) 1f else 0.7f),
                    focusedContentColor = onAccent
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
            ) {
                Box(modifier = Modifier.fillMaxHeight().padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = tab.displayLabel(),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** The drop-down: one glass button with the open catalog; OK lists them all. */
@Composable
internal fun CollectionTabMenu(
    tabs: List<FolderTab>,
    selectedIndex: Int,
    onClickTab: (Int) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    val pill = RoundedCornerShape(50)
    val accent = NuvioTheme.colors.Secondary
    val onAccent = com.nuvio.tv.ui.theme.readableOn(accent)
    Surface(
        onClick = { open = true },
        modifier = modifier
            .height(44.dp)
            .focusRequester(focusRequester),
        shape = ClickableSurfaceDefaults.shape(pill),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.10f),
            focusedContainerColor = accent,
            contentColor = Color.White,
            focusedContentColor = onAccent
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tabs.getOrNull(selectedIndex)?.displayLabel().orEmpty(),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 320.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text("▾", fontSize = 16.sp)
        }
    }
    if (open) {
        val itemRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { itemRequester.requestFocus() } }
        NuvioDialog(
            onDismiss = { open = false },
            title = stringResource(R.string.collection_tabs_menu_title)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tabs.forEachIndexed { index, tab ->
                    val selected = index == selectedIndex
                    Button(
                        onClick = {
                            open = false
                            onClickTab(index)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (selected) Modifier.focusRequester(itemRequester) else Modifier),
                        colors = ButtonDefaults.colors(
                            containerColor = if (selected) accent.copy(alpha = 0.22f) else NuvioTheme.colors.BackgroundCard,
                            contentColor = NuvioTheme.colors.TextPrimary
                        )
                    ) {
                        Text((if (selected) "✓  " else "") + tab.displayLabel(), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Pages: "‹ catalog ›" with a dot per catalog; Left/Right turn the page with a slide. */
@Composable
internal fun CollectionTabPages(
    tabs: List<FolderTab>,
    selectedIndex: Int,
    onClickTab: (Int) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var direction by remember { mutableStateOf(1) }
    val accent = NuvioTheme.colors.Secondary
    val pill = RoundedCornerShape(50)
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = {},
            modifier = Modifier
                .height(44.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (native.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> if (selectedIndex > 0) {
                            direction = -1; onClickTab(selectedIndex - 1); true
                        } else false
                        KeyEvent.KEYCODE_DPAD_RIGHT -> if (selectedIndex < tabs.lastIndex) {
                            direction = 1; onClickTab(selectedIndex + 1); true
                        } else false
                        else -> false
                    }
                },
            shape = ClickableSurfaceDefaults.shape(pill),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color.White.copy(alpha = 0.08f),
                focusedContainerColor = Color.White.copy(alpha = 0.16f),
                contentColor = Color.White,
                focusedContentColor = Color.White
            ),
            border = ClickableSurfaceDefaults.border(
                focusedBorder = androidx.tv.material3.Border(
                    androidx.compose.foundation.BorderStroke(2.dp, accent),
                    shape = pill
                )
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1f)
        ) {
            Row(
                modifier = Modifier.fillMaxHeight().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("‹", fontSize = 18.sp, color = Color.White.copy(alpha = if (selectedIndex > 0) 1f else 0.3f))
                Spacer(Modifier.width(14.dp))
                AnimatedContent(
                    targetState = selectedIndex,
                    transitionSpec = {
                        (slideInHorizontally(tween(220)) { it * direction / 2 } + fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(220)) { -it * direction / 2 } + fadeOut(tween(160)))
                    },
                    label = "tabPage"
                ) { index ->
                    Text(
                        text = tabs.getOrNull(index)?.displayLabel().orEmpty(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(min = 120.dp, max = 320.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Text("›", fontSize = 18.sp, color = Color.White.copy(alpha = if (selectedIndex < tabs.lastIndex) 1f else 0.3f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            tabs.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .size(if (index == selectedIndex) 7.dp else 5.dp)
                        .background(
                            if (index == selectedIndex) accent else Color.White.copy(alpha = if (focused) 0.5f else 0.3f),
                            CircleShape
                        )
                )
            }
        }
    }
}
