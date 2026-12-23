package com.nuvio.tv.ui.components.posteroptions

import com.nuvio.tv.core.tracking.providerId
import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.components.glass.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.tracking.TrackingMembershipRemovalImpact
import com.nuvio.tv.core.tracking.TrackingMembershipRemovalConfirmation
import com.nuvio.tv.core.tracking.supportsMembershipFor
import com.nuvio.tv.domain.model.isSeriesLikeType
import com.nuvio.tv.ui.components.NuvioDialog

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PosterOptionsDialog(
    title: String,
    isInLibrary: Boolean,
    isLibraryPending: Boolean,
    isWatched: Boolean,
    isWatchedPending: Boolean,
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onToggleLibrary: () -> Unit,
    onManageLists: () -> Unit,
    onToggleWatched: () -> Unit,
    onOpenRowStyle: (() -> Unit)? = null
) {
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = title,
        subtitle = stringResource(R.string.home_poster_dialog_subtitle)
    ) {
        Button(
            onClick = onDetails,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(primaryFocusRequester),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundCard,
                contentColor = NuvioTheme.colors.TextPrimary,
                focusedContainerColor = NuvioTheme.colors.FocusFill,
                focusedContentColor = NuvioTheme.colors.OnFocusFill
            ),
            scale = ButtonDefaults.scale(focusedScale = 1f)
        ) {
            Text(stringResource(R.string.cw_action_go_to_details))
        }

        Button(
            onClick = onToggleLibrary,
            enabled = !isLibraryPending,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundCard,
                contentColor = NuvioTheme.colors.TextPrimary,
                focusedContainerColor = NuvioTheme.colors.FocusFill,
                focusedContentColor = NuvioTheme.colors.OnFocusFill
            ),
            scale = ButtonDefaults.scale(focusedScale = 1f)
        ) {
            Text(
                if (isInLibrary) {
                    stringResource(R.string.hero_remove_from_library)
                } else {
                    stringResource(R.string.hero_add_to_library)
                }
            )
        }

        Button(
            onClick = onManageLists,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundCard,
                contentColor = NuvioTheme.colors.TextPrimary
            )
        ) {
            Text(stringResource(R.string.library_manage_lists))
        }

        Button(
            onClick = onToggleWatched,
            enabled = !isWatchedPending,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundCard,
                contentColor = NuvioTheme.colors.TextPrimary,
                focusedContainerColor = NuvioTheme.colors.FocusFill,
                focusedContentColor = NuvioTheme.colors.OnFocusFill
            ),
            scale = ButtonDefaults.scale(focusedScale = 1f)
        ) {
            Text(
                if (isWatched) {
                    stringResource(R.string.hero_mark_unwatched)
                } else {
                    stringResource(R.string.hero_mark_watched)
                }
            )
        }

        if (onOpenRowStyle != null) {
            Button(
                onClick = onOpenRowStyle,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary,
                    focusedContainerColor = NuvioTheme.colors.FocusFill,
                    focusedContentColor = NuvioTheme.colors.OnFocusFill
                ),
                scale = ButtonDefaults.scale(focusedScale = 1f)
            ) {
                Text(stringResource(R.string.home_row_style))
            }
        }
    }
}

@Composable
fun PosterOptionsHost(
    state: PosterOptionsState,
    controller: PosterOptionsController,
    onNavigateToDetail: (id: String, type: String, addonBaseUrl: String) -> Unit,
    /** When set, the dialog offers "Row style" (Modern rows only); called instead of dismissing. */
    onOpenRowStyle: (() -> Unit)? = null
) {
    val target = state.target
    if (target != null) {
        val isSeries = isSeriesLikeType(target.apiType)
        val actions = buildList {
            add(
                com.nuvio.tv.ui.screens.home.QuickAction(
                    label = stringResource(
                        if (state.isInLibrary) R.string.hero_remove_from_library else R.string.action_save
                    ),
                    icon = if (state.isInLibrary) com.nuvio.tv.ui.screens.home.QuickIcons.Saved
                    else com.nuvio.tv.ui.screens.home.QuickIcons.Save,
                    enabled = !state.isLibraryPending,
                    onClick = {
                        controller.toggleLibrary()
                        controller.dismiss()
                    }
                )
            )
            add(
                com.nuvio.tv.ui.screens.home.QuickAction(
                    label = stringResource(R.string.library_manage_lists),
                    icon = com.nuvio.tv.ui.screens.home.QuickIcons.Lists,
                    onClick = { controller.openListPicker() }
                )
            )
            add(
                com.nuvio.tv.ui.screens.home.QuickAction(
                    label = stringResource(if (state.isWatched) R.string.hero_mark_unwatched else R.string.hero_mark_watched),
                    icon = if (state.isWatched) com.nuvio.tv.ui.screens.home.QuickIcons.Unwatched
                    else com.nuvio.tv.ui.screens.home.QuickIcons.Watched,
                    enabled = !state.isWatchedPending,
                    onClick = {
                        if (isSeries) controller.toggleSeriesWatched() else controller.toggleMovieWatched()
                        controller.dismiss()
                    }
                )
            )
            if (onOpenRowStyle != null) {
                add(
                    com.nuvio.tv.ui.screens.home.QuickAction(
                        label = stringResource(R.string.home_row_style),
                        icon = com.nuvio.tv.ui.screens.home.QuickIcons.RowStyle,
                        onClick = {
                            onOpenRowStyle()
                            controller.dismiss()
                        }
                    )
                )
            }
        }
        // Nuvio Legacy's long press: the poster turns into an info card with the actions beside it.
        com.nuvio.tv.ui.screens.home.PosterQuickLook(
            title = target.name,
            meta = target,
            actions = actions,
            onDismiss = { controller.dismiss() }
        )
    }

    if (state.listPickerActive) {
        val contentType = state.listPickerContentType.orEmpty()
        val destinationTabs = state.libraryListTabs.filter { tab ->
            tab.supportsMembershipFor(contentType)
        }
        PosterListPickerDialog(
            title = state.listPickerTitle.orEmpty(),
            tabs = destinationTabs,
            membership = state.listPickerMembership,
            isPending = state.listPickerPending,
            error = state.listPickerError,
            onToggle = { key -> controller.toggleListMembership(key) },
            onSave = { controller.saveListPicker() },
            onDismiss = { controller.dismissListPicker() },
            preferredSourceId = state.librarySourceMode.providerId?.storageId
        )
    }

    val confirmations = state.removalConfirmations
    if (confirmations.isNotEmpty()) {
        TrackingRemovalConfirmationDialog(
            itemTitle = state.listPickerTitle.orEmpty(),
            confirmations = confirmations,
            isPending = state.listPickerPending || state.isLibraryPending,
            onConfirm = controller::confirmDestructiveRemoval,
            onDismiss = controller::cancelDestructiveRemoval
        )
    }
}

@Composable
fun TrackingRemovalConfirmationDialog(
    itemTitle: String,
    confirmations: List<TrackingMembershipRemovalConfirmation>,
    isPending: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val providers = confirmations.joinToString { confirmation ->
        confirmation.providerId.storageId.replaceFirstChar(Char::uppercase)
    }
    val impacts = confirmations.flatMapTo(linkedSetOf()) { confirmation -> confirmation.impacts }
    val impact = when (impacts) {
        setOf(TrackingMembershipRemovalImpact.WATCHED_HISTORY) ->
            stringResource(R.string.tracking_removal_impact_history)
        setOf(TrackingMembershipRemovalImpact.RATING) ->
            stringResource(R.string.tracking_removal_impact_rating)
        else -> stringResource(R.string.tracking_removal_impact_history_rating)
    }
    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.tracking_removal_title, providers),
        subtitle = stringResource(R.string.tracking_removal_message, itemTitle, providers, impact),
        width = 560.dp,
        suppressFirstKeyUp = false
    ) {
        Button(
            onClick = onConfirm,
            enabled = !isPending,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.action_remove_anyway))
        }
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.colors(
                containerColor = NuvioTheme.colors.BackgroundCard,
                contentColor = NuvioTheme.colors.TextPrimary,
                focusedContainerColor = NuvioTheme.colors.FocusFill,
                focusedContentColor = NuvioTheme.colors.OnFocusFill
            ),
            scale = ButtonDefaults.scale(focusedScale = 1f)
        ) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}
