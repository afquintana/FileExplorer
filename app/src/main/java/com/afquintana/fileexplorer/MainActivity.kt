package com.afquintana.fileexplorer

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.afquintana.fileexplorer.presentation.fileexplorer.FileExplorerEffect
import com.afquintana.fileexplorer.presentation.fileexplorer.FileExplorerScreen
import com.afquintana.fileexplorer.presentation.fileexplorer.FileExplorerViewModel
import com.afquintana.fileexplorer.presentation.theme.FileExplorerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: FileExplorerViewModel by viewModels()

    private val openTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            persistFolderPermission(uri)
            viewModel.onFolderPicked(uri.toString())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FileExplorerTheme {
                FileExplorerScreen(
                    viewModel = viewModel,
                    onChooseFolder = { openTreeLauncher.launch(null) },
                    onEffect = ::handleEffect,
                )
            }
        }
    }

    private fun persistFolderPermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            contentResolver.takePersistableUriPermission(uri, flags)
        }
    }

    private fun handleEffect(effect: FileExplorerEffect) {
        when (effect) {
            is FileExplorerEffect.OpenWith -> openWith(effect.uri, effect.mimeType)
            is FileExplorerEffect.Share -> share(effect.uri, effect.mimeType, effect.name)
            is FileExplorerEffect.ShowMessage -> Unit
        }
    }

    private fun share(uriString: String, mimeType: String?, name: String) {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType ?: DEFAULT_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startExternalActivity(Intent.createChooser(intent, getString(R.string.share)))
    }

    private fun openWith(uriString: String, mimeType: String?) {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType ?: DEFAULT_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startExternalActivity(Intent.createChooser(intent, getString(R.string.open_with)))
    }

    private fun startExternalActivity(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.onExternalActionFailed()
        }
    }

    private companion object {
        const val DEFAULT_MIME_TYPE = "*/*"
    }
}
