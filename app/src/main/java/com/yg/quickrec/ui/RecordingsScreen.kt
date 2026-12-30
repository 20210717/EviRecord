package com.yg.quickrec.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yg.quickrec.GalleryMover
import com.yg.quickrec.R
import com.yg.quickrec.RecStatus
import com.yg.quickrec.RecorderState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val textColor = if (dark) Color.White else Color(0xFF0E1422)
    val sub = textColor.copy(alpha = 0.6f)
    var files by remember { mutableStateOf(listRecordings(ctx)) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    var confirmMoveAll by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0 to 0) }
    val scope = rememberCoroutineScope()
    val recStatus by RecorderState.status.collectAsState()
    val recordingActive = recStatus == RecStatus.RECORDING || recStatus == RecStatus.STARTING || recStatus == RecStatus.STOPPING
    val canMove = !moving && !recordingActive
    fun refresh() {
        files = listRecordings(ctx)
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null, tint = textColor) }
            Text(stringResource(R.string.rec_title), color = textColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.rec_count, files.size), color = sub, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
        }
        if (files.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { confirmMoveAll = true }, enabled = canMove) {
                    Text(stringResource(R.string.rec_move_all), fontSize = 13.sp)
                }
                if (moving) {
                    Spacer(Modifier.padding(start = 6.dp))
                    Text(stringResource(R.string.rec_moving, progress.first, progress.second), color = sub, fontSize = 12.sp)
                }
                if (recordingActive) {
                    Spacer(Modifier.padding(start = 6.dp))
                    Text(stringResource(R.string.rec_recording_hint), color = sub, fontSize = 11.sp)
                }
            }
        }
        if (files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.rec_empty), color = sub, fontSize = 14.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(files, key = { it.absolutePath }) { f ->
                    val duration by produceState<Long?>(initialValue = null, key1 = f.absolutePath, key2 = f.lastModified()) {
                        value = withContext(Dispatchers.IO) { GalleryMover.durationMs(f) }
                    }
                    GlassCard(
                        Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = 16.dp,
                        onClick = {
                            try {
                                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
                                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                ctx.startActivity(Intent.createChooser(intent, ctx.getString(R.string.rec_play_chooser)))
                            } catch (_: Exception) {
                            }
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.name, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                val dur = if (duration != null && duration!! > 0L) formatDuration(duration!!) else "--:--"
                                Text("$dur · ${formatSize(f.length())} · ${formatDate(f.lastModified())}", color = sub, fontSize = 12.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                IconButton(onClick = { pendingDelete = f }, enabled = !moving && !recordingActive) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.rec_delete), tint = sub)
                                }
                                TextButton(
                                    enabled = canMove,
                                    onClick = {
                                        if (!moving) {
                                            moving = true
                                            scope.launch {
                                                val ok = withContext(Dispatchers.IO) { GalleryMover.moveToGallery(ctx, f) }
                                                moving = false
                                                refresh()
                                                Toast.makeText(ctx, ctx.getString(if (ok) R.string.rec_moved_one else R.string.rec_move_failed), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                ) { Text(stringResource(R.string.rec_move), fontSize = 12.sp) }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
    pendingDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.rec_delete_title)) },
            text = { Text(stringResource(R.string.rec_delete_body, f.name, formatSize(f.length()))) },
            confirmButton = {
                TextButton(onClick = {
                    f.delete()
                    pendingDelete = null
                    refresh()
                }) { Text(stringResource(R.string.rec_delete), color = Accent) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.rec_cancel)) } }
        )
    }
    if (confirmMoveAll) {
        AlertDialog(
            onDismissRequest = { confirmMoveAll = false },
            title = { Text(stringResource(R.string.rec_move_confirm_title)) },
            text = { Text(stringResource(R.string.rec_move_confirm_body, files.size)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmMoveAll = false
                    val list = files.toList()
                    if (list.isEmpty() || moving) return@TextButton
                    moving = true
                    progress = 0 to list.size
                    scope.launch {
                        var ok = 0
                        var fail = 0
                        for ((i, f) in list.withIndex()) {
                            progress = (i + 1) to list.size
                            val r = withContext(Dispatchers.IO) { GalleryMover.moveToGallery(ctx, f) }
                            if (r) ok++ else fail++
                            refresh()
                        }
                        moving = false
                        refresh()
                        Toast.makeText(ctx, ctx.getString(R.string.rec_moved_all, ok, fail), Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.rec_move), color = Accent) }
            },
            dismissButton = { TextButton(onClick = { confirmMoveAll = false }) { Text(stringResource(R.string.rec_cancel)) } }
        )
    }
}

private fun listRecordings(ctx: android.content.Context): List<File> {
    val dir = File(ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES), "QuickRec")
    return dir.listFiles { f -> f.isFile && f.name.endsWith(".mp4", ignoreCase = true) }?.sortedByDescending { it.lastModified() } ?: emptyList()
}

private fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) String.format(Locale.US, "%.2f GB", mb / 1024.0) else String.format(Locale.US, "%.1f MB", mb)
}

private fun formatDate(ms: Long): String = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))

private fun formatDuration(ms: Long): String {
    val sec = ms / 1000
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}
