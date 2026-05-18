package com.afquintana.fileexplorer.domain.model

data class FolderContent(
    val location: FolderLocation,
    val name: String,
    val items: List<FileItem>,
)
