package com.afquintana.fileexplorer.domain.usecase

import com.afquintana.fileexplorer.domain.repository.FileExplorerRepository
import javax.inject.Inject

class OpenTreeUseCase @Inject constructor(
    private val repository: FileExplorerRepository,
) {
    suspend operator fun invoke(treeUri: String) = repository.locationFromTreeUri(treeUri)
}
