package com.afquintana.fileexplorer.presentation.fileexplorer

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.afquintana.fileexplorer.R
import com.afquintana.fileexplorer.domain.model.FileItem
import com.afquintana.fileexplorer.domain.model.FileOperation
import com.afquintana.fileexplorer.presentation.components.EmptyState
import com.afquintana.fileexplorer.presentation.components.LoadingState
import com.afquintana.fileexplorer.presentation.components.PrimaryActionButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileExplorerScreen(
    viewModel: FileExplorerViewModel,
    onChooseFolder: () -> Unit,
    onEffect: (FileExplorerEffect) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is FileExplorerEffect.ShowMessage -> {
                    snackbarHostState.showSnackbar(context.messageText(effect.message))
                }
                else -> onEffect(effect)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading -> LoadingState(text = stringResource(R.string.loading))
                state.currentLocation == null -> ChooseFolderContent(onChooseFolder = onChooseFolder)
                state.errorMessage != null -> ErrorContent(
                    error = state.errorMessage.orEmpty(),
                    onRetry = viewModel::refresh,
                )
                else -> ExplorerContent(
                    state = state,
                    onChooseFolder = onChooseFolder,
                    onQueryChanged = viewModel::onQueryChanged,
                    onNavigateUp = viewModel::onNavigateUp,
                    onItemClicked = viewModel::onItemClicked,
                    onItemMenuRequested = viewModel::onItemMenuRequested,
                    onPasteHere = viewModel::onPasteHere,
                )
            }
        }
    }

    state.selectedItem?.let { item ->
        FileActionSheet(
            item = item,
            canPaste = state.pendingOperation != null && item.isDirectory,
            onDismiss = viewModel::onDismissActionMenu,
            onCopy = { viewModel.onCopy(item) },
            onCut = { viewModel.onCut(item) },
            onPaste = { viewModel.onPasteInto(item) },
            onMove = { viewModel.onMove(item) },
            onRename = { viewModel.onRenameRequested(item) },
            onShare = { viewModel.onShare(item) },
            onOpenWith = { viewModel.onOpenWith(item) },
        )
    }

    state.renameTarget?.let { item ->
        RenameDialog(
            item = item,
            onDismiss = viewModel::onRenameDismissed,
            onConfirm = viewModel::onRenameConfirmed,
        )
    }
}

@Composable
private fun ChooseFolderContent(onChooseFolder: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.choose_folder),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(R.string.choose_folder_body),
            modifier = Modifier.padding(top = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        PrimaryActionButton(
            text = stringResource(R.string.browse_folder),
            onClick = onChooseFolder,
            modifier = Modifier
                .padding(top = 24.dp)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun ErrorContent(error: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.error_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = error,
            modifier = Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        PrimaryActionButton(
            text = stringResource(R.string.retry),
            onClick = onRetry,
            modifier = Modifier.padding(top = 20.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerContent(
    state: FileExplorerUiState,
    onChooseFolder: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onItemClicked: (FileItem) -> Unit,
    onItemMenuRequested: (FileItem) -> Unit,
    onPasteHere: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val contentPadding = if (maxWidth >= 840.dp) 32.dp else 16.dp
        val gridMinSize = if (maxWidth >= 840.dp) 320.dp else 260.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = contentPadding, vertical = 16.dp),
        ) {
            Header(
                state = state,
                onChooseFolder = onChooseFolder,
                onNavigateUp = onNavigateUp,
                onPasteHere = onPasteHere,
            )
            SearchField(
                query = state.query,
                onQueryChanged = onQueryChanged,
                modifier = Modifier.padding(top = 14.dp),
            )
            PendingOperationChip(
                operation = state.pendingOperation,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (state.visibleItems.isEmpty()) {
                val title = if (state.query.isBlank()) {
                    stringResource(R.string.folder_empty)
                } else {
                    stringResource(R.string.no_results)
                }
                EmptyState(title = title)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(gridMinSize),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = state.visibleItems,
                        key = { it.documentId },
                    ) { item ->
                        FileItemCard(
                            item = item,
                            onClick = { onItemClicked(item) },
                            onMenuClick = { onItemMenuRequested(item) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(
    state: FileExplorerUiState,
    onChooseFolder: () -> Unit,
    onNavigateUp: () -> Unit,
    onPasteHere: () -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.current_folder),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = state.folderName,
            modifier = Modifier.padding(top = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onNavigateUp,
                enabled = state.canNavigateUp,
            ) {
                Text(text = stringResource(R.string.back))
            }
            TextButton(onClick = onChooseFolder) {
                Text(text = stringResource(R.string.change_folder))
            }
            Spacer(modifier = Modifier.weight(1f))
            PrimaryActionButton(
                text = stringResource(R.string.paste_here),
                onClick = onPasteHere,
                enabled = state.pendingOperation != null,
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChanged,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(text = stringResource(R.string.search_hint)) },
        singleLine = true,
        trailingIcon = {
            if (query.isNotEmpty()) {
                TextButton(onClick = { onQueryChanged("") }) {
                    Text(text = stringResource(R.string.clear_search))
                }
            }
        },
    )
}

@Composable
private fun PendingOperationChip(operation: FileOperation?, modifier: Modifier = Modifier) {
    if (operation == null) return
    val text = when (operation) {
        is FileOperation.Copy -> stringResource(R.string.pending_copy, operation.item.name)
        is FileOperation.Cut -> stringResource(R.string.pending_cut, operation.item.name)
        is FileOperation.Move -> stringResource(R.string.pending_move, operation.item.name)
    }
    AssistChip(
        onClick = {},
        label = { Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier,
    )
}

@Composable
private fun FileItemCard(
    item: FileItem,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (item.isDirectory) "▣" else "□",
                modifier = Modifier.size(28.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = item.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = fileSubtitle(item),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onMenuClick) {
                Text(text = "⋮")
            }
        }
    }
}

@Composable
private fun fileSubtitle(item: FileItem): String {
    return if (item.isDirectory) {
        stringResource(R.string.folder)
    } else {
        "${stringResource(R.string.file)} · ${formatSize(item.sizeBytes)}"
    }
}

@Composable
private fun formatSize(sizeBytes: Long?): String {
    val size = sizeBytes ?: return stringResource(R.string.unknown_size)
    return when {
        size < 1_024 -> stringResource(R.string.bytes, size)
        size < 1_048_576 -> stringResource(R.string.kilobytes, size / 1_024.0)
        size < 1_073_741_824 -> stringResource(R.string.megabytes, size / 1_048_576.0)
        else -> stringResource(R.string.gigabytes, size / 1_073_741_824.0)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileActionSheet(
    item: FileItem,
    canPaste: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onOpenWith: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.action_menu_title, item.name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(8.dp))
            ActionTextButton(text = stringResource(R.string.copy), onClick = onCopy)
            ActionTextButton(text = stringResource(R.string.cut), onClick = onCut)
            ActionTextButton(text = stringResource(R.string.paste), onClick = onPaste, enabled = canPaste)
            ActionTextButton(text = stringResource(R.string.move), onClick = onMove)
            ActionTextButton(text = stringResource(R.string.rename), onClick = onRename)
            ActionTextButton(text = stringResource(R.string.share), onClick = onShare)
            ActionTextButton(text = stringResource(R.string.open_with), onClick = onOpenWith)
        }
    }
}

@Composable
private fun ActionTextButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = text, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun RenameDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(item.documentId) { mutableStateOf(item.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.rename_file)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(text = stringResource(R.string.rename_hint)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ) {
                Text(text = stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}

private fun Context.messageText(message: FileExplorerMessage): String {
    val resId = when (message) {
        FileExplorerMessage.Copied -> R.string.copied
        FileExplorerMessage.Moved -> R.string.moved
        FileExplorerMessage.Renamed -> R.string.renamed
        FileExplorerMessage.OperationFailed -> R.string.operation_failed
    }
    return getString(resId)
}
