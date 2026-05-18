package com.afquintana.fileexplorer.domain.usecase

import com.afquintana.fileexplorer.domain.repository.FileExplorerRepository
import javax.inject.Inject

class GetDocumentUriUseCase @Inject constructor(
    private val repository: FileExplorerRepository,
) {
    operator fun invoke(treeUri: String, documentId: String) = repository.documentUri(treeUri, documentId)
}
