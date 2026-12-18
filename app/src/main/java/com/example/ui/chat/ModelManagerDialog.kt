package com.example.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ai.DownloadState
import com.example.data.ai.InferenceBackendPreference
import com.example.data.ai.ModelCatalog
import com.example.data.ai.ModelInfo
import com.example.ui.adaptive.FoldableLayoutMode
import com.example.ui.adaptive.currentFoldableWindowState
import java.util.Locale

/**
 * Adaptive modal dialog for downloading, cancelling, deleting, and switching local Gemma LiteRT-LM
 * models managed by [com.example.data.ai.ModelDownloadManager].
 */
@Composable
fun ModelManagerDialog(
    downloadStates: Map<String, DownloadState>,
    selectedModelId: String,
    onDismiss: () -> Unit,
    onDownloadModel: (ModelInfo, customUrl: String?) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteModel: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    backendPreference: InferenceBackendPreference = InferenceBackendPreference.GPU_AUTO,
    activeBackendLabel: String = "GPU",
    onSelectBackendPreference: (InferenceBackendPreference) -> Unit = {}
) {
    val foldableState = currentFoldableWindowState()
    val maxDialogWidth = when (foldableState.layoutMode) {
        FoldableLayoutMode.COMPACT_COVER -> 420.dp
        FoldableLayoutMode.MEDIUM_UNFOLDED -> 580.dp
        FoldableLayoutMode.EXPANDED_UNFOLDED -> 760.dp
    }
    val widthFraction = if (foldableState.isCoverCompact) 0.94f else 0.88f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .widthIn(max = maxDialogWidth)
                .padding(vertical = 16.dp)
                .testTag("model_manager_surface"),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFFF3F4F9),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(if (foldableState.isCoverCompact) 16.dp else 20.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFD6E3FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Memory,
                                contentDescription = null,
                                tint = Color(0xFF001B3E),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Gemma Model Manager",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF1A1C1E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Google AI Edge LiteRT Models",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF44474E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color(0xFF44474E)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE0E2EC))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Hardware Acceleration",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1A1C1E)
                            )
                            Text(
                                text = "Active: $activeBackendLabel",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF001B3E)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InferenceBackendPreference.entries.forEach { option ->
                                val isSelected = option == backendPreference
                                Surface(
                                    onClick = { onSelectBackendPreference(option) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("backend_toggle_${option.storageKey}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) Color(0xFF001B3E) else Color(0xFFFDFBFF),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) Color(0xFF001B3E) else Color(0xFFC4C6D0)
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = option.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else Color(0xFF1A1C1E),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color(0xFF001B3E),
                                modifier = Modifier
                                    .size(16.dp)
                                    .padding(top = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GPU (Auto) uses OpenCL acceleration when available and falls back to 4-thread CPU automatically.",
                                fontSize = 11.sp,
                                color = Color(0xFF44474E)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (foldableState.isExpandedUnfolded && ModelCatalog.ALL_MODELS.size > 1) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("model_manager_two_col"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(ModelCatalog.ALL_MODELS.chunked(2)) { rowModels ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowModels.forEach { model ->
                                    val state = downloadStates[model.id] ?: DownloadState.NotDownloaded
                                    val isSelected = model.id == selectedModelId
                                    ModelItemCard(
                                        model = model,
                                        downloadState = state,
                                        isSelected = isSelected,
                                        onDownload = { customUrl -> onDownloadModel(model, customUrl) },
                                        onCancel = { onCancelDownload(model.id) },
                                        onDelete = { onDeleteModel(model.id) },
                                        onSelect = { onSelectModel(model.id) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                                if (rowModels.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("model_manager_single_col"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = ModelCatalog.ALL_MODELS,
                            key = { it.id }
                        ) { model ->
                            val state = downloadStates[model.id] ?: DownloadState.NotDownloaded
                            val isSelected = model.id == selectedModelId

                            ModelItemCard(
                                model = model,
                                downloadState = state,
                                isSelected = isSelected,
                                onDownload = { customUrl -> onDownloadModel(model, customUrl) },
                                onCancel = { onCancelDownload(model.id) },
                                onDelete = { onDeleteModel(model.id) },
                                onSelect = { onSelectModel(model.id) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF001B3E),
                        contentColor = Color.White
                    )
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ModelItemCard(
    model: ModelInfo,
    downloadState: DownloadState,
    isSelected: Boolean,
    onDownload: (customUrl: String?) -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    var showCustomUrl by remember { mutableStateOf(false) }
    var customUrlText by remember { mutableStateOf("") }

    val cardBorder = if (isSelected) {
        BorderStroke(2.dp, Color(0xFF001B3E))
    } else {
        BorderStroke(1.dp, Color(0xFFC4C6D0))
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFFD6E3FF) else Color(0xFFFDFBFF)
        ),
        border = cardBorder
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF1A1C1E),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF001B3E))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = model.parameterCount,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isSelected) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF001B3E))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ACTIVE",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = model.description,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF44474E)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Size: ${model.sizeFormatted} • File: ${model.fileName}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF74777F),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (downloadState) {
                is DownloadState.Downloaded -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF1B6C31),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (downloadState.isAdbFallback) "Ready (ADB)" else "Downloaded",
                                color = Color(0xFF1B6C31),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!downloadState.isAdbFallback) {
                                IconButton(
                                    onClick = onDelete,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFBA1A1A),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }

                            if (!isSelected) {
                                Button(
                                    onClick = onSelect,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF001B3E),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Use Model", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                is DownloadState.Downloading -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFF001B3E),
                            trackColor = Color(0xFFC4C6D0)
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val percentText = (downloadState.progress * 100).toInt()
                            val mbDownloaded = downloadState.downloadedBytes / (1024 * 1024)
                            val mbTotal = downloadState.totalBytes / (1024 * 1024)
                            val speedMb = downloadState.speedBytesPerSec / (1024f * 1024f)

                            val detailText = if (downloadState.totalBytes > 0) {
                                "$percentText% ($mbDownloaded/$mbTotal MB) • ${String.format(Locale.US, "%.1f", speedMb)} MB/s"
                            } else {
                                "$mbDownloaded MB • ${String.format(Locale.US, "%.1f", speedMb)} MB/s"
                            }

                            Text(
                                text = detailText,
                                fontSize = 11.sp,
                                color = Color(0xFF001B3E),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedButton(
                                onClick = onCancel,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color(0xFFBA1A1A)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFBA1A1A))
                            ) {
                                Text("Cancel", fontSize = 11.sp)
                            }
                        }
                    }
                }

                is DownloadState.NotDownloaded -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Not Downloaded",
                                fontSize = 12.sp,
                                color = Color(0xFF74777F)
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showCustomUrl = !showCustomUrl },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Link,
                                        contentDescription = "Custom URL",
                                        tint = Color(0xFF44474E),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(4.dp))

                                Button(
                                    onClick = { onDownload(customUrlText.takeIf { showCustomUrl }) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF001B3E),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download", fontSize = 12.sp)
                                }
                            }
                        }

                        AnimatedVisibility(visible = showCustomUrl) {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                OutlinedTextField(
                                    value = customUrlText,
                                    onValueChange = { customUrlText = it },
                                    placeholder = { Text("Custom Download URL (Hugging Face / Mirror)", fontSize = 11.sp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF001B3E),
                                        unfocusedBorderColor = Color(0xFFC4C6D0)
                                    )
                                )
                            }
                        }
                    }
                }

                is DownloadState.Error -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Error: ${downloadState.message}",
                            fontSize = 11.sp,
                            color = Color(0xFFBA1A1A),
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onDownload(customUrlText.takeIf { showCustomUrl }) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF001B3E),
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
