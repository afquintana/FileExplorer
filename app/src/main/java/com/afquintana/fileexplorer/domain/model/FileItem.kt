package com.afquintana.fileexplorer.domain.model

data class FileItem(
    val documentId: String,
    val name: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val lastModifiedMillis: Long?,
    val isDirectory: Boolean,
)
