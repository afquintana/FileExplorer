package com.afquintana.fileexplorer.domain.usecase

import com.afquintana.fileexplorer.domain.model.FileItem
import com.afquintana.fileexplorer.domain.model.FolderLocation
import com.afquintana.fileexplorer.domain.repository.FileExplorerRepository
import javax.inject.Inject

class RenameFileUseCase @Inject constructor(
    private val repository: FileExplorerRepository,
) {
    suspend operator fun invoke(
        item: FileItem,
        folder: FolderLocation,
        newName: String,
    ) = repository.rename(item, folder, newName.trim())
}
