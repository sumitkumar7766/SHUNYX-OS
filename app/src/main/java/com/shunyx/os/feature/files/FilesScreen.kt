package com.shunyx.os.feature.files

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberCard
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.core.theme.ShunyxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MediaCategory(val label: String) {
    FILES("FILES"),
    IMAGES("IMAGES"),
    VIDEOS("VIDEOS")
}

data class MediaVaultItem(
    val id: Long,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val uri: Uri
)

@Composable
fun FilesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val context = LocalContext.current

    var selectedCategory by remember { mutableStateOf(MediaCategory.FILES) }
    var hasPermission by remember { mutableStateOf(hasMediaPermission(context)) }
    var itemsList by remember { mutableStateOf<List<MediaVaultItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results.values.any { it } || hasMediaPermission(context)
    }

    LaunchedEffect(hasPermission, selectedCategory) {
        if (hasPermission) {
            isLoading = true
            itemsList = withContext(Dispatchers.IO) {
                queryMediaItems(context, selectedCategory)
            }
            isLoading = false
        } else {
            itemsList = emptyList()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CyberTopBar(
            title = "FILES // MEDIA VAULT",
            subtitle = "LOCAL STORAGE ACCESS"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MediaCategory.entries.forEach { category ->
                val isSelected = category == selectedCategory
                CyberButton(
                    text = if (isSelected) "[${category.label}]" else category.label,
                    onClick = { selectedCategory = category },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!hasPermission) {
            CyberCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = colors.warning
            ) {
                Text(
                    text = "MEDIA PERMISSION REQUIRED",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.warning
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Grant storage/media access to browse, open, and share files, images, and videos inside SHUNYX OS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                CyberButton(
                    text = "GRANT MEDIA ACCESS",
                    onClick = { permissionLauncher.launch(requiredMediaPermissions()) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (isLoading) {
            CyberCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "SCANNING ${selectedCategory.label}...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.cyberGreen
                )
            }
        } else if (itemsList.isEmpty()) {
            CyberCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "NO ${selectedCategory.label} FOUND",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(itemsList, key = { it.id }) { item ->
                    CyberCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${formatBytes(item.sizeBytes)} • ${item.mimeType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CyberButton(
                                text = "OPEN",
                                onClick = { openMediaItem(context, item) },
                                modifier = Modifier.weight(1f)
                            )
                            CyberButton(
                                text = "SHARE",
                                onClick = { shareMediaItem(context, item) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun requiredMediaPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun hasMediaPermission(context: Context): Boolean =
    requiredMediaPermissions().any { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

private fun queryMediaItems(context: Context, category: MediaCategory): List<MediaVaultItem> {
    val contentUri = when (category) {
        MediaCategory.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        MediaCategory.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        MediaCategory.FILES -> MediaStore.Files.getContentUri("external")
    }

    val projection = arrayOf(
        MediaStore.MediaColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.MIME_TYPE
    )

    val results = mutableListOf<MediaVaultItem>()
    runCatching {
        context.contentResolver.query(
            contentUri,
            projection,
            null,
            null,
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)

            while (cursor.moveToNext() && results.size < 100) {
                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol) ?: "item_$id"
                val size = cursor.getLong(sizeCol)
                val mime = cursor.getString(mimeCol) ?: "*/*"
                val itemUri = ContentUris.withAppendedId(contentUri, id)
                results.add(
                    MediaVaultItem(
                        id = id,
                        name = name,
                        sizeBytes = size,
                        mimeType = mime,
                        uri = itemUri
                    )
                )
            }
        }
    }
    return results
}

private fun openMediaItem(context: Context, item: MediaVaultItem) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, item.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Open ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun shareMediaItem(context: Context, item: MediaVaultItem) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}
