package com.faceentry.zenny.ui.settings

import android.content.ClipData
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
actual fun rememberFileSharer(): suspend (name: String, text: String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { name, text ->
            // The folder and the authority are the app's, in its manifest and shared_files.xml.
            val file = withContext(Dispatchers.IO) {
                val folder = File(context.cacheDir, "export").apply {
                    deleteRecursively()
                    mkdirs()
                }
                File(folder, name).apply { writeText(text) }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/csv")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(name, uri)
            context.startActivity(Intent.createChooser(send, null))
        }
    }
}
