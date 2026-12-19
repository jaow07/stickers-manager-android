package com.jaow.stickermanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jaow.stickermanager.data.StickerItem
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.data.StickerRepository
import com.jaow.stickermanager.ui.theme.BgDark
import com.jaow.stickermanager.ui.theme.CardDark
import com.jaow.stickermanager.ui.theme.DangerRed
import com.jaow.stickermanager.ui.theme.Emerald
import com.jaow.stickermanager.ui.theme.SurfaceDark
import com.jaow.stickermanager.ui.theme.TextPrimary
import com.jaow.stickermanager.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackDetailScreen(
    pack: StickerPack,
    repo: StickerRepository,
    onBack: () -> Unit,
    onAddImagesClick: () -> Unit,
    onSendToWhatsApp: () -> Unit,
    onExportZip: () -> Unit,
    onExportSticker: (StickerItem, Boolean) -> Unit,
    onDeleteSticker: (StickerItem) -> Unit,
    onRenamePack: (String, String) -> Unit,
    onDeletePack: () -> Unit
) {
    var previewSticker by remember { mutableStateOf<StickerItem?>(null) }
    var showRename by remember { mutableStateOf(false) }
    var showDeletePack by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceDark,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
                    }
                },
                title = {
                    Column {
                        Text(
                            pack.name,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${pack.stickers.size}/30 figurinhas • ${pack.publisher}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showRename = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Editar pack", tint = TextSecondary)
                    }
                    IconButton(onClick = { showDeletePack = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Apagar pack", tint = DangerRed)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Surface(
                color = CardDark,
                shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onAddImagesClick,
                            enabled = pack.stickers.size < 30,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Adicionar")
                        }
                        FilledTonalButton(
                            onClick = onExportZip,
                            enabled = pack.stickers.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Baixar ZIP")
                        }
                    }
                    Button(
                        onClick = onSendToWhatsApp,
                        enabled = pack.stickers.size >= 3,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Emerald,
                            contentColor = BgDark
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (pack.stickers.size >= 3) "Adicionar pack ao WhatsApp"
                            else "Adicione mais ${3 - pack.stickers.size} figurinha(s) para o WhatsApp"
                        )
                    }
                }
            }

            if (pack.stickers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Toque em \"Adicionar\" para importar imagens da galeria. Elas serão convertidas automaticamente para 512x512 WebP.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(pack.stickers, key = { it.fileName }) { sticker ->
                        val file = repo.getAssetFile(pack.identifier, sticker.fileName)
                        if (file != null) {
                            StickerTile(
                                model = file,
                                contentDescription = sticker.fileName,
                                onClick = { previewSticker = sticker }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .height(100.dp)
                                    .background(CardDark)
                            )
                        }
                    }
                }
            }
        }
    }

    previewSticker?.let { sticker ->
        val file = repo.getAssetFile(pack.identifier, sticker.fileName)
        if (file != null) {
            StickerPreviewDialog(
                model = file,
                title = sticker.fileName,
                subtitle = "${file.length() / 1024} KB • Pack: ${pack.name}",
                onDismiss = { previewSticker = null },
                onDownloadWebp = {
                    onExportSticker(sticker, false)
                    previewSticker = null
                },
                onDownloadPng = {
                    onExportSticker(sticker, true)
                    previewSticker = null
                },
                onDelete = {
                    onDeleteSticker(sticker)
                    previewSticker = null
                }
            )
        }
    }

    if (showRename) {
        CreatePackDialog(
            initialName = pack.name,
            initialPublisher = pack.publisher,
            title = "Editar pack",
            confirmLabel = "Salvar",
            onDismiss = { showRename = false },
            onConfirm = { newName, newPub ->
                onRenamePack(newName, newPub)
                showRename = false
            }
        )
    }

    if (showDeletePack) {
        AlertDialog(
            onDismissRequest = { showDeletePack = false },
            containerColor = CardDark,
            title = { Text("Apagar pack?", color = TextPrimary) },
            text = {
                Text(
                    "Isso vai remover \"${pack.name}\" e todas as ${pack.stickers.size} figurinhas deste pack no app.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeletePack = false
                        onDeletePack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Apagar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePack = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}
