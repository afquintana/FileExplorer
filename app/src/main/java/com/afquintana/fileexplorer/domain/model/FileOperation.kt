package com.afquintana.fileexplorer.domain.model

sealed interface FileOperation {
    data class Copy(val item: FileItem, val sourceFolder: FolderLocation) : FileOperation
    data class Cut(val item: FileItem, val sourceFolder: FolderLocation) : FileOperation
    data class Move(val item: FileItem, val sourceFolder: FolderLocation) : FileOperation
}
