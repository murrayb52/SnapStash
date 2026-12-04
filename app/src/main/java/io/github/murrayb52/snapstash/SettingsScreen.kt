package io.github.murrayb52.snapstash

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Add, rename, re-folder, recolour, reorder and delete folders. This is the only setup in the app. */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val buttons = ButtonStore.buttons

    /** The button being added or edited; null when no dialog is open. */
    var editing by remember { mutableStateOf<CaptureButton?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CaptureButton?>(null) }

    Column(Modifier.fillMaxSize().background(Stash.Cabinet).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Stash.Paper)
            }
            Column {
                Text("SETTINGS", style = Stash.TabLabel, color = Stash.Manila)
                Text("Your folders", color = Stash.Paper, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            "Each folder is a button on the home screen. It either saves photos to the location you pick, or scans a code and opens its link. Tap a folder to edit it.",
            color = Stash.Muted,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(buttons, key = { _, b -> b.id }) { index, button ->
                FolderRow(
                    button = button,
                    canMoveUp = index > 0,
                    canMoveDown = index < buttons.lastIndex,
                    onEdit = { editing = button; isNew = false },
                    onMove = { ButtonStore.move(context, button.id, it) },
                    onDelete = { deleting = button },
                    onPin = {
                        if (!Shortcuts.requestPin(context, button)) {
                            Toast.makeText(context, "Your launcher can't add shortcuts", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }

        Column(Modifier.padding(16.dp)) {
            Button(
                onClick = {
                    editing = CaptureButton(label = "", folderUri = "", colorIndex = ButtonStore.nextColorIndex())
                    isNew = true
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("New folder", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            val version = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
            }
            Text(
                "SnapStash ${version ?: ""}".trim(),
                color = Stash.Muted.copy(alpha = 0.7f),
                fontFamily = Stash.Mono,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
            )
        }
    }

    editing?.let { draft ->
        EditFolderDialog(
            initial = draft,
            title = if (isNew) "New folder" else "Edit folder",
            onDismiss = {
                editing = null
                FolderAccess.releaseUnused(context, ButtonStore.buttons)
            },
            onSave = {
                ButtonStore.upsert(context, it)
                editing = null
            },
        )
    }

    deleting?.let { button ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = Stash.Drawer,
            title = { Text("Delete “${button.label}”?") },
            text = { Text("Photos already saved stay where they are. Only the button is removed.", color = Stash.Muted) },
            confirmButton = {
                TextButton(onClick = {
                    ButtonStore.delete(context, button.id)
                    deleting = null
                }) { Text("Delete", color = Stash.Danger) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

/** A small folder icon in the button's colour. */
@Composable
fun MiniFolder(color: Color, width: Dp = 46.dp, height: Dp = 36.dp) {
    FolderGraphic(
        color = color,
        modifier = Modifier.size(width, height),
        tabWidth = width * 0.38f,
        tabHeight = height * 0.16f,
        corner = 5.dp,
    )
}

@Composable
private fun FolderRow(
    button: CaptureButton,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit,
) {
    val context = LocalContext.current
    val reachable = button.isScan || FolderAccess.hasAccess(context, Uri.parse(button.folderUri))
    var menu by remember { mutableStateOf(false) }

    Surface(onClick = onEdit, shape = RoundedCornerShape(18.dp), color = Stash.Drawer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniFolder(button.color)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    button.label,
                    color = Stash.Paper,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    button.subtitle(),
                    color = if (reachable) Stash.Muted else Stash.Danger,
                    fontFamily = Stash.Mono,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!reachable) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Stash.Danger, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Access lost. Tap to pick the folder again.", color = Stash.Danger, fontSize = 12.sp)
                    }
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More for ${button.label}", tint = Stash.Muted)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (canMoveUp) DropdownMenuItem(
                        text = { Text("Move up") },
                        leadingIcon = { Icon(Icons.Filled.KeyboardArrowUp, null) },
                        onClick = { menu = false; onMove(-1) },
                    )
                    if (canMoveDown) DropdownMenuItem(
                        text = { Text("Move down") },
                        leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, null) },
                        onClick = { menu = false; onMove(1) },
                    )
                    if (Shortcuts.canPin(context)) DropdownMenuItem(
                        text = { Text("Add to home screen") },
                        leadingIcon = { Icon(Icons.Filled.Home, null) },
                        onClick = { menu = false; onPin() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = Stash.Danger) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Stash.Danger) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditFolderDialog(
    initial: CaptureButton,
    title: String,
    onDismiss: () -> Unit,
    onSave: (CaptureButton) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        EditFolderCard(initial, title, onDismiss, onSave)
    }
}

/** The add/edit form. Separate from its dialog window so it can be screenshot-tested. */
@Composable
internal fun EditFolderCard(
    initial: CaptureButton,
    title: String,
    onDismiss: () -> Unit,
    onSave: (CaptureButton) -> Unit,
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf(initial.label) }
    var folderUri by remember { mutableStateOf(initial.folderUri) }
    var colorIndex by remember { mutableStateOf(initial.colorIndex) }
    var kind by remember { mutableStateOf(initial.kind) }
    var trustedHost by remember { mutableStateOf(initial.trustedHost) }
    var problem by remember { mutableStateOf<String?>(null) }
    val isScan = kind == CaptureButton.Kind.SCAN
    val draft = initial.copy(
        label = label.trim(),
        kind = kind,
        // A scan button has no folder; a photo button has no site.
        folderUri = if (isScan) "" else folderUri,
        trustedHost = if (isScan) trustedHost else null,
        colorIndex = colorIndex,
    )

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            FolderAccess.persist(context, uri)
            folderUri = uri.toString()
            problem = null
            if (label.isBlank()) label = FolderAccess.displayPath(uri).substringAfterLast('/')
        } catch (e: SecurityException) {
            problem = "Android wouldn't let SnapStash keep access to that folder. Try another one."
        }
    }

    Surface(shape = RoundedCornerShape(28.dp), color = Stash.Drawer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(title, color = Stash.Paper, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("WHAT IT DOES", style = Stash.TabLabel, color = Stash.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KindChoice("Take photos", R.drawable.ic_camera, !isScan, Modifier.weight(1f)) { kind = CaptureButton.Kind.PHOTO }
                        KindChoice("Scan a code", R.drawable.ic_scan, isScan, Modifier.weight(1f)) { kind = CaptureButton.Kind.SCAN }
                    }
                }

                if (isScan) {
                    ScanDetails(trustedHost, onForget = { trustedHost = null })
                } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SAVES TO", style = Stash.TabLabel, color = Stash.Muted)
                    Surface(
                        onClick = { picker.launch(FolderAccess.pickerStartUri()) },
                        shape = RoundedCornerShape(14.dp),
                        color = Stash.DrawerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniFolder(draft.color, 34.dp, 26.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                if (folderUri.isEmpty()) "Choose a folder…"
                                else shortPath(FolderAccess.displayPath(Uri.parse(folderUri))),
                                color = if (folderUri.isEmpty()) Stash.Muted else Stash.Paper,
                                fontFamily = if (folderUri.isEmpty()) null else Stash.Mono,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(if (folderUri.isEmpty()) "Pick" else "Change", color = Stash.Manila, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("COLOUR", style = Stash.TabLabel, color = Stash.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CaptureButton.PALETTE.indices.forEach { i ->
                            val selected = Math.floorMod(colorIndex, CaptureButton.PALETTE.size) == i
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .background(Color(CaptureButton.PALETTE[i]), CircleShape)
                                    .then(if (selected) Modifier.border(3.dp, Stash.Paper, CircleShape) else Modifier)
                                    .clickable { colorIndex = i },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Stash.Ink, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (label.isNotBlank() && !isScan) {
                    Text(
                        "${CaptureButton.slug(label)}_${LocalDateTime.now().format(EXAMPLE_STAMP)}.jpg",
                        color = Stash.Muted,
                        fontFamily = Stash.Mono,
                        fontSize = 12.sp,
                    )
                }
                problem?.let { Text(it, color = Stash.Danger) }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Stash.Muted) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(draft) },
                        enabled = label.isNotBlank() && (isScan || folderUri.isNotEmpty()),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Save") }
                }
            }
    }
}

/** One of the two things a button can do, as a selectable tile. */
@Composable
private fun KindChoice(label: String, icon: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Stash.Manila else Stash.DrawerHigh,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = if (selected) Stash.Ink else Stash.Muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = if (selected) Stash.Ink else Stash.Paper, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

/** How a scan button behaves, and the site it has learnt its codes go to. */
@Composable
private fun ScanDetails(trustedHost: String?, onForget: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Opens a scanned link inside SnapStash. Tap Done when you've finished to close the page and SnapStash together.",
            color = Stash.Muted,
            fontSize = 13.sp,
        )
        Text("OPENS LINKS ON", style = Stash.TabLabel, color = Stash.Muted)
        Surface(shape = RoundedCornerShape(14.dp), color = Stash.DrawerHigh, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    trustedHost ?: "The site of the first code you scan",
                    color = if (trustedHost == null) Stash.Muted else Stash.Paper,
                    fontFamily = if (trustedHost == null) null else Stash.Mono,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                if (trustedHost != null) {
                    Text(
                        "Forget",
                        color = Stash.Manila,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onForget).padding(4.dp),
                    )
                }
            }
        }
        Text(
            "A code for any other site asks before it opens, in case it's a fake sticker.",
            color = Stash.Muted,
            fontSize = 12.sp,
        )
    }
}

private val EXAMPLE_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")
