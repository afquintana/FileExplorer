package com.afquintana.fileexplorer.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.afquintana.fileexplorer.data.local.FileExplorerPreferences
import com.afquintana.fileexplorer.domain.model.FileItem
import com.afquintana.fileexplorer.domain.model.FolderContent
import com.afquintana.fileexplorer.domain.model.FolderLocation
import com.afquintana.fileexplorer.domain.repository.FileExplorerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class SafFileExplorerRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val preferences: FileExplorerPreferences,
) : FileExplorerRepository {

    private val contentResolver: ContentResolver = context.contentResolver

    override suspend fun getLastFolder(): FolderLocation? = withContext(Dispatchers.IO) {
        preferences.getLastFolder()
    }

    override suspend fun saveLastFolder(location: FolderLocation) = withContext(Dispatchers.IO) {
        preferences.saveLastFolder(location)
    }

    override suspend fun locationFromTreeUri(treeUri: String): FolderLocation = withContext(Dispatchers.IO) {
        val uri = Uri.parse(treeUri)
        FolderLocation(
            treeUri = treeUri,
            documentId = DocumentsContract.getTreeDocumentId(uri),
        )
    }

    override suspend fun listFolder(location: FolderLocation): Result<FolderContent> = withContext(Dispatchers.IO) {
        runCatching {
            val items = queryChildren(location)
                .sortedWith(compareBy<FileItem> { !it.isDirectory }.thenBy { it.name.lowercase() })
            FolderContent(
                location = location,
                name = queryName(location.treeUri, location.documentId).orEmpty(),
                items = items,
            )
        }
    }

    override suspend fun copy(
        source: FileItem,
        sourceFolder: FolderLocation,
        targetFolder: FolderLocation,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            copyDocument(
                treeUri = sourceFolder.treeUri,
                sourceDocumentId = source.documentId,
                targetFolder = targetFolder,
            )
        }
    }

    override suspend fun move(
        source: FileItem,
        sourceFolder: FolderLocation,
        targetFolder: FolderLocation,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (sourceFolder == targetFolder) return@runCatching
            copyDocument(
                treeUri = sourceFolder.treeUri,
                sourceDocumentId = source.documentId,
                targetFolder = targetFolder,
            )
            DocumentsContract.deleteDocument(contentResolver, documentUri(sourceFolder.treeUri, source.documentId).toUri())
        }
    }

    override suspend fun rename(item: FileItem, folder: FolderLocation, newName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(newName.isNotBlank())
                DocumentsContract.renameDocument(
                    contentResolver,
                    documentUri(folder.treeUri, item.documentId).toUri(),
                    newName,
                ) ?: error("Rename failed")
                Unit
            }
        }

    override fun documentUri(treeUri: String, documentId: String): String {
        return DocumentsContract.buildDocumentUriUsingTree(treeUri.toUri(), documentId).toString()
    }

    private fun copyDocument(treeUri: String, sourceDocumentId: String, targetFolder: FolderLocation) {
        val metadata = queryItem(treeUri, sourceDocumentId)
        val parentUri = documentUri(targetFolder.treeUri, targetFolder.documentId).toUri()
        val targetName = createUniqueName(targetFolder, metadata.name, metadata.isDirectory)

        if (metadata.isDirectory) {
            val newDirectoryUri = DocumentsContract.createDocument(
                contentResolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                targetName,
            ) ?: error("Directory could not be created")
            val newDirectoryId = DocumentsContract.getDocumentId(newDirectoryUri)
            val newLocation = FolderLocation(targetFolder.treeUri, newDirectoryId)

            queryChildren(FolderLocation(treeUri, sourceDocumentId)).forEach { child ->
                copyDocument(treeUri, child.documentId, newLocation)
            }
        } else {
            val mimeType = metadata.mimeType ?: DEFAULT_MIME_TYPE
            val targetUri = DocumentsContract.createDocument(contentResolver, parentUri, mimeType, targetName)
                ?: error("File could not be created")
            contentResolver.openInputStream(documentUri(treeUri, sourceDocumentId).toUri()).use { input ->
                contentResolver.openOutputStream(targetUri).use { output ->
                    requireNotNull(input).copyTo(requireNotNull(output))
                }
            }
        }
    }

    private fun createUniqueName(targetFolder: FolderLocation, baseName: String, isDirectory: Boolean): String {
        val names = queryChildren(targetFolder).map { it.name }.toSet()
        if (baseName !in names) return baseName

        val extension = if (isDirectory) "" else File(baseName).extension
        val nameWithoutExtension = if (extension.isBlank()) baseName else baseName.removeSuffix(".$extension")

        var index = 1
        while (true) {
            val candidate = if (extension.isBlank()) {
                "$nameWithoutExtension ($index)"
            } else {
                "$nameWithoutExtension ($index).$extension"
            }
            if (candidate !in names) return candidate
            index += 1
        }
    }

    private fun queryName(treeUri: String, documentId: String): String? {
        return queryItem(treeUri, documentId).name
    }

    private fun queryItem(treeUri: String, documentId: String): FileItem {
        val uri = documentUri(treeUri, documentId).toUri()
        contentResolver.query(uri, PROJECTION, null, null, null).use { cursor ->
            requireNotNull(cursor)
            require(cursor.moveToFirst())
            return cursor.toFileItem()
        }
    }

    private fun queryChildren(location: FolderLocation): List<FileItem> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            location.treeUri.toUri(),
            location.documentId,
        )
        val children = mutableListOf<FileItem>()
        contentResolver.query(childrenUri, PROJECTION, null, null, null).use { cursor ->
            if (cursor == null) return emptyList()
            while (cursor.moveToNext()) {
                children += cursor.toFileItem()
            }
        }
        return children
    }

    private fun android.database.Cursor.toFileItem(): FileItem {
        val documentId = getString(getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID))
        val name = getString(getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)).orEmpty()
        val mimeType = getString(getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE))
        val size = getLongOrNull(DocumentsContract.Document.COLUMN_SIZE)
        val lastModified = getLongOrNull(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
        return FileItem(
            documentId = documentId,
            name = name,
            mimeType = mimeType,
            sizeBytes = size,
            lastModifiedMillis = lastModified,
            isDirectory = mimeType == DocumentsContract.Document.MIME_TYPE_DIR,
        )
    }

    private fun android.database.Cursor.getLongOrNull(columnName: String): Long? {
        val index = getColumnIndex(columnName)
        if (index == -1 || isNull(index)) return null
        return getLong(index)
    }

    private fun String.toUri(): Uri = Uri.parse(this)

    private companion object {
        const val DEFAULT_MIME_TYPE = "application/octet-stream"
        val PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
    }
}
