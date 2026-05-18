package com.afquintana.fileexplorer.domain.usecase

import com.afquintana.fileexplorer.domain.repository.FileExplorerRepository
import javax.inject.Inject

class GetLastFolderUseCase @Inject constructor(
    private val repository: FileExplorerRepository,
) {
    suspend operator fun invoke() = repository.getLastFolder()
}
