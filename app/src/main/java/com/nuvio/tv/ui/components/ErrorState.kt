@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.NuvioTheme

/**
 * What went wrong in one sentence and what to do about it. The technical message (ids, the add-ons
 * tried, their answers) only opens with "Details". A screen with its own look passes [icon] and [button].
 */
@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    button: @Composable (text: String, onClick: () -> Unit) -> Unit = { text, onClick -> ErrorStateButton(text, onClick) }
) {
    val context = LocalContext.current
    val summary = remember(message, context) { summarizeError(context, message) }
    var showDetails by remember(message) { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            icon()
            Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))
        }
        Text(
            text = summary?.let { stringResource(it.title) }
                ?: message.trim().ifBlank { stringResource(R.string.error_state_generic_issue) },
            style = MaterialTheme.typography.titleMedium,
            color = NuvioTheme.colors.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = ERROR_TEXT_MAX_WIDTH)
        )
        if (summary != null) {
            Spacer(modifier = Modifier.height(NuvioTheme.spacing.sm))
            Text(
                text = summary.addonName?.let { stringResource(R.string.error_simple_hint_addon, it) }
                    ?: stringResource(summary.hint),
                style = MaterialTheme.typography.bodyLarge,
                color = NuvioTheme.colors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = ERROR_TEXT_MAX_WIDTH)
            )
            if (showDetails) {
                Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
                Text(
                    text = message.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = ERROR_DETAILS_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = ERROR_TEXT_MAX_WIDTH)
                )
            }
        }
        Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
            button(stringResource(R.string.action_retry), onRetry)
            if (summary != null) {
                button(
                    stringResource(
                        if (showDetails) R.string.error_simple_hide_details else R.string.error_simple_details
                    )
                ) { showDetails = !showDetails }
            }
        }
    }
}

/** The same plain sentences as [ErrorState], for narrow panels without room for "Details". */
@Composable
internal fun simpleErrorText(message: String): String {
    val context = LocalContext.current
    val summary = remember(message, context) { summarizeError(context, message) } ?: return message
    val hint = summary.addonName?.let { stringResource(R.string.error_simple_hint_addon, it) }
        ?: stringResource(summary.hint)
    return stringResource(summary.title) + " " + hint
}

@Composable
private fun ErrorStateButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.colors(
            containerColor = NuvioTheme.colors.BackgroundCard,
            contentColor = NuvioTheme.colors.TextPrimary,
            focusedContainerColor = NuvioTheme.colors.FocusBackground,
            focusedContentColor = NuvioTheme.colors.Primary
        ),
        shape = ButtonDefaults.shape(RoundedCornerShape(NuvioTheme.radii.md))
    ) {
        Text(text)
    }
}

private val ERROR_TEXT_MAX_WIDTH = 640.dp
private const val ERROR_DETAILS_MAX_LINES = 8

/** [addonName] is set when a single add-on failed; the hint then names it. */
private class ErrorSummary(
    @StringRes val title: Int,
    @StringRes val hint: Int,
    val addonName: String? = null
)

/** Null when the message is already a plain sentence and is shown as it is. */
private fun summarizeError(context: Context, message: String): ErrorSummary? {
    val text = message.trim()
    // The repositories build their messages with the application context, so its language is the one to match.
    val resources = context.applicationContext.resources
    fun match(@StringRes format: Int) = messagePattern(resources.getString(format)).matchEntire(text)

    match(R.string.error_stream_tried_issues)?.let {
        return ErrorSummary(
            R.string.error_simple_streams_failed, R.string.error_simple_hint_connection,
            singleFailedAddon(it.groupValues.last())
        )
    }
    match(R.string.error_meta_tried_issues)?.let {
        return ErrorSummary(
            R.string.error_simple_meta_failed, R.string.error_simple_hint_connection,
            singleFailedAddon(it.groupValues.last())
        )
    }
    return when {
        match(R.string.error_stream_tried_none) != null ->
            ErrorSummary(R.string.error_simple_no_streams, R.string.error_simple_hint_no_streams)
        match(R.string.error_stream_no_supported_addon) != null ->
            ErrorSummary(R.string.error_simple_no_streams, R.string.error_simple_hint_needs_addon)
        match(R.string.error_stream_tried_generic) != null ->
            ErrorSummary(R.string.error_simple_streams_failed, R.string.error_simple_hint_connection)
        match(R.string.error_meta_tried_generic) != null ->
            ErrorSummary(R.string.error_simple_meta_failed, R.string.error_simple_hint_connection)
        META_MISSING_FORMATS.any { match(it) != null } ->
            ErrorSummary(R.string.error_simple_no_meta, R.string.error_simple_hint_needs_addon)
        CONNECTION_ERROR_MARKS.any { text.contains(it, ignoreCase = true) } ->
            ErrorSummary(R.string.error_simple_no_connection, R.string.error_simple_hint_connection)
        else -> null
    }
}

private val META_MISSING_FORMATS = listOf(
    R.string.error_meta_not_found,
    R.string.error_meta_no_supported_addon,
    R.string.error_meta_no_addon_for_id,
    R.string.error_meta_tried_none
)

/** Texts of the network library, always English. */
private val CONNECTION_ERROR_MARKS =
    listOf("Unable to resolve host", "Failed to connect", "CLEARTEXT communication", "timeout", "timed out")

private val FORMAT_ARGUMENT = Regex("""%\d+\${'$'}[sd]""")

/** Turns a translated format ("Tried %1$s.") into a pattern matching the messages made from it. */
private fun messagePattern(format: String): Regex = Regex(
    format.trim().split(FORMAT_ARGUMENT).joinToString("(.*)") { Regex.escape(it) },
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)

/** The add-on's name when "Name: reason; Name: reason" lists only one failure. */
private fun singleFailedAddon(issues: String): String? =
    issues.takeIf { "; " !in it }?.substringBefore(": ", missingDelimiterValue = "")?.trim()?.takeIf { it.isNotEmpty() }
