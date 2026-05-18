package com.afquintana.fileexplorer.presentation.fileexplorer

import com.afquintana.fileexplorer.domain.model.FileItem
import com.afquintana.fileexplorer.domain.model.FileOperation
import com.afquintana.fileexplorer.domain.model.FolderLocation

data class FileExplorerUiState(
    val isLoading: Boolean = true,
    val currentLocation: FolderLocation? = null,
    val folderName: String = "",
    val items: List<FileItem> = emptyList(),
    val query: String = "",
    val canNavigateUp: Boolean = false,
    val selectedItem: FileItem? = null,
    val renameTarget: FileItem? = null,
    val pendingOperation: FileOperation? = null,
    val errorMessage: String? = null,
) {
    val visibleItems: List<FileItem>
        get() = if (query.isBlank()) {
            items
        } else {
            items.filter { it.name.contains(query, ignoreCase = true) }
        }
}

enum class FileExplorerMessage {
    Copied,
    Moved,
    Renamed,
    OperationFailed,
}

sealed interface FileExplorerEffect {
    data class Share(val uri: String, val mimeType: String?, val name: String) : FileExplorerEffect
    data class OpenWith(val uri: String, val mimeType: String?) : FileExplorerEffect
    data class ShowMessage(val message: FileExplorerMessage) : FileExplorerEffect
}
