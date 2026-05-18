package com.afquintana.fileexplorer.domain.repository

import com.afquintana.fileexplorer.domain.model.FileItem
import com.afquintana.fileexplorer.domain.model.FolderContent
import com.afquintana.fileexplorer.domain.model.FolderLocation

interface FileExplorerRepository {
    suspend fun getLastFolder(): FolderLocation?
    suspend fun saveLastFolder(location: FolderLocation)
    suspend fun locationFromTreeUri(treeUri: String): FolderLocation
    suspend fun listFolder(location: FolderLocation): Result<FolderContent>
    suspend fun copy(source: FileItem, sourceFolder: FolderLocation, targetFolder: FolderLocation): Result<Unit>
    suspend fun move(source: FileItem, sourceFolder: FolderLocation, targetFolder: FolderLocation): Result<Unit>
    suspend fun rename(item: FileItem, folder: FolderLocation, newName: String): Result<Unit>
    fun documentUri(treeUri: String, documentId: String): String
}
