package com.afquintana.fileexplorer.presentation.fileexplorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.afquintana.fileexplorer.domain.model.FileItem
import com.afquintana.fileexplorer.domain.model.FileOperation
import com.afquintana.fileexplorer.domain.model.FolderLocation
import com.afquintana.fileexplorer.domain.usecase.CopyFileUseCase
import com.afquintana.fileexplorer.domain.usecase.GetDocumentUriUseCase
import com.afquintana.fileexplorer.domain.usecase.GetLastFolderUseCase
import com.afquintana.fileexplorer.domain.usecase.ListFolderUseCase
import com.afquintana.fileexplorer.domain.usecase.MoveFileUseCase
import com.afquintana.fileexplorer.domain.usecase.OpenTreeUseCase
import com.afquintana.fileexplorer.domain.usecase.RenameFileUseCase
import com.afquintana.fileexplorer.domain.usecase.SaveLastFolderUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FileExplorerViewModel @Inject constructor(
    private val getLastFolder: GetLastFolderUseCase,
    private val openTree: OpenTreeUseCase,
    private val listFolder: ListFolderUseCase,
    private val saveLastFolder: SaveLastFolderUseCase,
    private val copyFile: CopyFileUseCase,
    private val moveFile: MoveFileUseCase,
    private val renameFile: RenameFileUseCase,
    private val getDocumentUri: GetDocumentUriUseCase,
) : ViewModel() {

    private val backStack = ArrayDeque<FolderLocation>()
    private val _uiState = MutableStateFlow(FileExplorerUiState())
    val uiState: StateFlow<FileExplorerUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<FileExplorerEffect>()
    val effects: SharedFlow<FileExplorerEffect> = _effects.asSharedFlow()

    init {
        restoreLastFolder()
    }

    fun onFolderPicked(treeUri: String) {
        viewModelScope.launch {
            runCatching { openTree(treeUri) }
                .onSuccess { location ->
                    backStack.clear()
                    openLocation(location)
                }
                .onFailure(::showError)
        }
    }

    fun onQueryChanged(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun onItemClicked(item: FileItem) {
        if (item.isDirectory) {
            openDirectory(item)
        } else {
            _uiState.update { it.copy(selectedItem = item) }
        }
    }

    fun onItemMenuRequested(item: FileItem) {
        _uiState.update { it.copy(selectedItem = item) }
    }

    fun onDismissActionMenu() {
        _uiState.update { it.copy(selectedItem = null) }
    }

    fun onNavigateUp() {
        val previousLocation = backStack.removeLastOrNull() ?: return
        viewModelScope.launch {
            openLocation(previousLocation, pushCurrent = false)
        }
    }

    fun refresh() {
        val location = _uiState.value.currentLocation ?: return
        viewModelScope.launch {
            openLocation(location, pushCurrent = false)
        }
    }

    fun onCopy(item: FileItem) {
        val currentFolder = _uiState.value.currentLocation ?: return
        _uiState.update {
            it.copy(
                pendingOperation = FileOperation.Copy(item, currentFolder),
                selectedItem = null,
            )
        }
    }

    fun onCut(item: FileItem) {
        val currentFolder = _uiState.value.currentLocation ?: return
        _uiState.update {
            it.copy(
                pendingOperation = FileOperation.Cut(item, currentFolder),
                selectedItem = null,
            )
        }
    }

    fun onMove(item: FileItem) {
        val currentFolder = _uiState.value.currentLocation ?: return
        _uiState.update {
            it.copy(
                pendingOperation = FileOperation.Move(item, currentFolder),
                selectedItem = null,
            )
        }
    }

    fun onPasteHere() {
        val currentFolder = _uiState.value.currentLocation ?: return
        pasteInto(currentFolder)
    }

    fun onPasteInto(item: FileItem) {
        val currentFolder = _uiState.value.currentLocation ?: return
        if (!item.isDirectory) return
        pasteInto(FolderLocation(currentFolder.treeUri, item.documentId))
    }

    fun onRenameRequested(item: FileItem) {
        _uiState.update { it.copy(renameTarget = item, selectedItem = null) }
    }

    fun onRenameDismissed() {
        _uiState.update { it.copy(renameTarget = null) }
    }

    fun onRenameConfirmed(newName: String) {
        val item = _uiState.value.renameTarget ?: return
        val currentFolder = _uiState.value.currentLocation ?: return
        viewModelScope.launch {
            renameFile(item, currentFolder, newName)
                .onSuccess {
                    _effects.emit(FileExplorerEffect.ShowMessage(FileExplorerMessage.Renamed))
                    _uiState.update { state -> state.copy(renameTarget = null) }
                    openLocation(currentFolder, pushCurrent = false)
                }
                .onFailure {
                    _uiState.update { state -> state.copy(renameTarget = null) }
                    emitOperationFailed()
                }
        }
    }

    fun onShare(item: FileItem) {
        val currentFolder = _uiState.value.currentLocation ?: return
        val uri = getDocumentUri(currentFolder.treeUri, item.documentId)
        viewModelScope.launch {
            _uiState.update { it.copy(selectedItem = null) }
            _effects.emit(FileExplorerEffect.Share(uri, item.mimeType, item.name))
        }
    }

    fun onOpenWith(item: FileItem) {
        val currentFolder = _uiState.value.currentLocation ?: return
        val uri = getDocumentUri(currentFolder.treeUri, item.documentId)
        viewModelScope.launch {
            _uiState.update { it.copy(selectedItem = null) }
            _effects.emit(FileExplorerEffect.OpenWith(uri, item.mimeType))
        }
    }

    fun onExternalActionFailed() {
        viewModelScope.launch {
            emitOperationFailed()
        }
    }

    private fun restoreLastFolder() {
        viewModelScope.launch {
            val location = getLastFolder()
            if (location == null) {
                _uiState.update { it.copy(isLoading = false) }
            } else {
                openLocation(location, pushCurrent = false)
            }
        }
    }

    private fun openDirectory(item: FileItem) {
        val currentFolder = _uiState.value.currentLocation ?: return
        viewModelScope.launch {
            openLocation(FolderLocation(currentFolder.treeUri, item.documentId))
        }
    }

    private suspend fun openLocation(location: FolderLocation, pushCurrent: Boolean = true) {
        val previousLocation = _uiState.value.currentLocation
        _uiState.update { it.copy(isLoading = true, errorMessage = null, selectedItem = null) }
        listFolder(location)
            .onSuccess { content ->
                if (pushCurrent && previousLocation != null && previousLocation != location) {
                    backStack.addLast(previousLocation)
                }
                saveLastFolder(location)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentLocation = location,
                        folderName = content.name.ifBlank { content.location.documentId },
                        items = content.items,
                        query = "",
                        canNavigateUp = backStack.isNotEmpty(),
                        errorMessage = null,
                    )
                }
            }
            .onFailure(::showError)
    }

    private fun pasteInto(targetFolder: FolderLocation) {
        val operation = _uiState.value.pendingOperation ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, selectedItem = null) }
            val result = when (operation) {
                is FileOperation.Copy -> copyFile(operation.item, operation.sourceFolder, targetFolder)
                is FileOperation.Cut -> moveFile(operation.item, operation.sourceFolder, targetFolder)
                is FileOperation.Move -> moveFile(operation.item, operation.sourceFolder, targetFolder)
            }
            result
                .onSuccess {
                    val message = if (operation is FileOperation.Copy) {
                        FileExplorerMessage.Copied
                    } else {
                        FileExplorerMessage.Moved
                    }
                    _effects.emit(FileExplorerEffect.ShowMessage(message))
                    _uiState.update { state -> state.copy(pendingOperation = null) }
                    openLocation(_uiState.value.currentLocation ?: targetFolder, pushCurrent = false)
                }
                .onFailure {
                    _uiState.update { state -> state.copy(isLoading = false) }
                    emitOperationFailed()
                }
        }
    }

    private fun showError(throwable: Throwable) {
        _uiState.update {
            it.copy(
                isLoading = false,
                errorMessage = throwable.localizedMessage,
                canNavigateUp = backStack.isNotEmpty(),
            )
        }
    }

    private suspend fun emitOperationFailed() {
        _effects.emit(FileExplorerEffect.ShowMessage(FileExplorerMessage.OperationFailed))
    }
}
