package com.afquintana.fileexplorer.domain.usecase

import com.afquintana.fileexplorer.domain.model.FolderLocation
import com.afquintana.fileexplorer.domain.repository.FileExplorerRepository
import javax.inject.Inject

class SaveLastFolderUseCase @Inject constructor(
    private val repository: FileExplorerRepository,
) {
    suspend operator fun invoke(location: FolderLocation) = repository.saveLastFolder(location)
}
