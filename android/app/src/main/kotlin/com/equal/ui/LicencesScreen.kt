package com.equal.ui

import androidx.activity.compose.BackHandler
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.equal.CrashLog
import com.equal.R
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The repo's licence files as the build copies them into assets/licences/ (see app/build.gradle.kts). */
private val LICENCE_FILES = listOf("NOTICE", "THIRD_PARTY_NOTICES.md", "LICENSE")

/** The repo-root PRIVACY.md, copied into assets/licences/ by the same build step (the one source of the in-app policy text). */
private const val PRIVACY_FILE = "PRIVACY.md"

/**
 * PRIVACY.md as blocks for the screen (heading?, text): a "#" line is a heading of its own, a blank line ends a paragraph,
 * a line starting with "- " or "* " starts a bullet (shown with a dot), any other line continues the current paragraph
 * or bullet (joined with one space, so the hard wrap of the source does not show). Bold and backtick markers are dropped.
 */
private fun privacyBlocks(md: String): List<Pair<Boolean, String>> {
    val out = mutableListOf<Pair<Boolean, String>>()
    var cur: StringBuilder? = null
    fun flush() { cur?.let { out += false to it.toString().replace("**", "").replace("`", "") }; cur = null }
    for (raw in md.lines()) {
        val line = raw.trim()
        when {
            line.isEmpty() -> flush()
            line.startsWith("#") -> { flush(); out += true to line.trimStart('#', ' ').replace("**", "").replace("`", "") }
            line.startsWith("- ") || line.startsWith("* ") -> { flush(); cur = StringBuilder("\u2022 ").append(line.substring(2).trim()) }
            else -> cur?.append(' ')?.append(line) ?: run { cur = StringBuilder(line) }
        }
    }
    flush()
    return out
}

/** About, privacy & licences, reached from the foot of the library and from the service screen: the app line, the privacy policy (PRIVACY.md), NOTICE, the third-party list and the Apache License 2.0. */
@Composable
fun LicencesScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val notFound = stringResource(R.string.licences_not_found)
    val privacyUrl = stringResource(R.string.privacy_url)
    val files = remember {
        LICENCE_FILES.map { name ->
            name to runCatching { context.assets.open("licences/$name").bufferedReader().use { it.readText() } }
                .getOrDefault(notFound)
        }
    }
    val privacy = remember {
        runCatching { context.assets.open("licences/$PRIVACY_FILE").bufferedReader().use { it.readText() } }
            .getOrNull()?.let { privacyBlocks(it) } ?: listOf(false to notFound)
    }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.licences_title), style = Type.rowName, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClose) { Text(stringResource(R.string.action_close), style = Type.segment, color = pal.accent) }
                    }
                }
                item {
                    Text(
                        stringResource(R.string.licences_about, version, stringResource(R.string.source_code_url)),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                items(privacy.size) { i ->
                    val (heading, text) = privacy[i]
                    // full width: a heading lines up with its paragraphs, which run left to right on a right-to-left phone too (English text is not mirrored)
                    Text(text, style = if (heading) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                            // no INTERNET permission here: the browser fetches the page; no browser installed = nothing happens
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl))) }
                        },
                        contentAlignment = AbsoluteAlignment.CenterLeft, // with the English text around it
                    ) { Text(stringResource(R.string.privacy_url_label), style = Type.segment, color = pal.accent) }
                }
                // Local-only crash report (Amla pattern): written to private storage on an unexpected exit, shown here, never sent.
                item {
                    val clipboard = LocalClipboardManager.current
                    var report by remember { mutableStateOf(CrashLog.read(context)) }
                    var copied by remember { mutableStateOf(false) }
                    var confirmDelete by remember { mutableStateOf(false) }
                    HorizontalDivider()
                    Text(stringResource(R.string.crash_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
                    if (report == null) {
                        Text(stringResource(R.string.crash_empty), style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
                    } else {
                        val text = report!!.take(3000).trim()
                        Text(text, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(Grid.GAP)) {
                            TextButton(onClick = {
                                clipboard.setText(AnnotatedString(text))
                                copied = true
                            }) { Text(stringResource(R.string.crash_copy), style = Type.segment, color = pal.accent) }
                            TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.library_action_delete), style = Type.segment, color = pal.accent) }
                        }
                        if (copied) Text(stringResource(R.string.crash_copied), style = MaterialTheme.typography.bodySmall)
                    }
                    if (confirmDelete) {
                        AlertDialog(
                            onDismissRequest = { confirmDelete = false },
                            text = { Text(stringResource(R.string.crash_delete_question)) },
                            confirmButton = {
                                TextButton(onClick = {
                                    CrashLog.clear(context)
                                    report = null
                                    confirmDelete = false
                                }) { Text(stringResource(R.string.library_action_delete)) }
                            },
                            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
                        )
                    }
                }
                item { HorizontalDivider() }
                files.forEach { (name, text) ->
                    item { Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth()) }
                    item { Text(text.trim(), fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp, modifier = Modifier.fillMaxWidth()) }
                    item { HorizontalDivider() }
                }
            }
        }
    }
}
