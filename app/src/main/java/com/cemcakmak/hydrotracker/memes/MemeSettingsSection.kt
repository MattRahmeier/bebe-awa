package com.cemcakmak.hydrotracker.memes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.presentation.settings.SettingsGroupCard
import com.cemcakmak.hydrotracker.presentation.settings.SettingsSectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun MemeSettingsSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf(emptyList<File>()) }
    val importError = stringResource(R.string.memes_import_error)

    LaunchedEffect(Unit) { files = withContext(Dispatchers.IO) { Memes.userFiles(context) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        scope.launch {
            var failed = false
            files = withContext(Dispatchers.IO) {
                uris.forEach { if (!importImage(context, it)) failed = true }
                Memes.userFiles(context)
            }
            if (failed) Toast.makeText(context, importError, Toast.LENGTH_LONG).show()
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader(stringResource(R.string.memes_section_title))
        Column {
            SettingsGroupCard(index = 0, size = 1, onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {
                ActionRow(R.drawable.add_filled, stringResource(R.string.memes_add_title), stringResource(R.string.memes_add_description))
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(files, key = { it.name }) { file ->
                Thumbnail(file) {
                    scope.launch {
                        files = withContext(Dispatchers.IO) {
                            file.delete()
                            Memes.userFiles(context)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: Int, title: String, description: String? = null) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(ImageVector.vectorResource(icon), contentDescription = null)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Thumbnail(file: File, onRemove: () -> Unit) {
    val bitmap by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 4 })
        }
    }
    Box(Modifier.size(104.dp)) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = stringResource(R.string.memes_thumbnail_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(104.dp).clip(RoundedCornerShape(16.dp))
            )
        }
        FilledTonalIconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)) {
            Icon(ImageVector.vectorResource(R.drawable.delete_fill), stringResource(R.string.memes_remove))
        }
    }
}

/** Stores an upright, downscaled JPEG copy, since the picker's read grant does not last. */
private fun importImage(context: Context, uri: Uri): Boolean = try {
    val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // ImageDecoder applies the EXIF orientation itself.
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > 900) {
                decoder.setTargetSize(
                    (info.size.width * 900 / long).coerceAtLeast(1),
                    (info.size.height * 900 / long).coerceAtLeast(1)
                )
            }
        }
    } else {
        decodeBeforeP(context, uri)
    }
    val dir = Memes.userDir(context).apply { mkdirs() }
    val temp = File(dir, "${UUID.randomUUID()}.tmp")
    try {
        temp.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
        check(temp.renameTo(File(dir, "${temp.nameWithoutExtension}.jpg")))
    } finally {
        temp.delete()
    }
    true
} catch (e: Exception) {
    false
} catch (e: OutOfMemoryError) {
    false
}

private fun decodeBeforeP(context: Context, uri: Uri): Bitmap {
    fun open() = requireNotNull(context.contentResolver.openInputStream(uri))
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, options) }
    val long = maxOf(options.outWidth, options.outHeight)
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (long / options.inSampleSize > 900) options.inSampleSize *= 2
    val bitmap = requireNotNull(open().use { BitmapFactory.decodeStream(it, null, options) })
    val degrees = open().use { ExifInterface(it).rotationDegrees }
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
