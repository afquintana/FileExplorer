package com.afquintana.fileexplorer.data.local

import android.content.SharedPreferences
import com.afquintana.fileexplorer.domain.model.FolderLocation
import javax.inject.Inject

class FileExplorerPreferences @Inject constructor(
    private val sharedPreferences: SharedPreferences,
) {
    fun getLastFolder(): FolderLocation? {
        val treeUri = sharedPreferences.getString(KEY_TREE_URI, null) ?: return null
        val documentId = sharedPreferences.getString(KEY_DOCUMENT_ID, null) ?: return null
        return FolderLocation(treeUri = treeUri, documentId = documentId)
    }

    fun saveLastFolder(location: FolderLocation) {
        sharedPreferences.edit()
            .putString(KEY_TREE_URI, location.treeUri)
            .putString(KEY_DOCUMENT_ID, location.documentId)
            .apply()
    }

    private companion object {
        const val KEY_TREE_URI = "tree_uri"
        const val KEY_DOCUMENT_ID = "document_id"
    }
}
