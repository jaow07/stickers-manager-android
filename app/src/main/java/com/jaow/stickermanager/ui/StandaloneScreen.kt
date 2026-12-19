package com.jaow.stickermanager.ui

import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jaow.stickermanager.data.StandaloneSticker
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.ui.theme.CardDark
import com.jaow.stickermanager.ui.theme.Emerald
import com.jaow.stickermanager.ui.theme.TextPrimary
import com.jaow.stickermanager.ui.theme.TextSecondary

@Composable
fun StandaloneScreen(
    folderLinked: Boolean,
    loading: Boolean,
    stickers: List<StandaloneSticker>,
    packs: List<StickerPack>,
    onPickFolder: () -> Unit,
    onRefresh: () -> Unit,
    onDownloadSticker: (StandaloneSticker, Boolean) -> Unit,
    onAddToPack: (StandaloneSticker, StickerPack) -> Unit,
    onDeleteSticker: (StandaloneSticker) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<StandaloneSticker?>(null) }
    var pickPackFor by remember { mutableStateOf<StandaloneSticker?>(null) }

    val filtered = remember(stickers, query) {
        if (query.isBlank()) stickers
        else stickers.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    if (!folderLinked) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(CardDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = Emerald, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "Pasta de figurinhas avulsas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Selecione a pasta onde estão suas figurinhas (ex.: Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers) para ver, baixar, apagar ou adicionar em packs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Button(onClick = onPickFolder) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Selecionar pasta")
                }
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = CardDark,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar (${stickers.size})") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Atualizar")
                }
                FilledTonalIconButton(onClick = onPickFolder) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = "Trocar pasta")
                }
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Emerald)
            }
        } else if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nenhuma figurinha .webp encontrada.", color = TextSecondary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.uriString }) { item ->
                    StickerTile(
                        model = Uri.parse(item.uriString),
                        contentDescription = item.name,
                        onClick = { preview = item }
                    )
                }
            }
        }
    }

    preview?.let { item ->
        StickerPreviewDialog(
            model = Uri.parse(item.uriString),
            title = item.name,
            subtitle = "${item.sizeBytes / 1024} KB • Avulsa",
            onDismiss = { preview = null },
            onDownloadWebp = {
                onDownloadSticker(item, false)
                preview = null
            },
            onDownloadPng = {
                onDownloadSticker(item, true)
                preview = null
            },
            onAddToPack = {
                val target = item
                preview = null
                pickPackFor = target
            },
            onDelete = {
                onDeleteSticker(item)
                preview = null
            }
        )
    }

    pickPackFor?.let { item ->
        PickPackDialog(
            packs = packs,
            onDismiss = { pickPackFor = null },
            onSelect = { pack ->
                onAddToPack(item, pack)
                pickPackFor = null
            }
        )
    }
}
