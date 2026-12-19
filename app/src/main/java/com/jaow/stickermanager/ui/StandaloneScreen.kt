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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.jaow.stickermanager.shizuku.ShizukuStatus
import com.jaow.stickermanager.shizuku.ShizukuStickerRef
import com.jaow.stickermanager.ui.theme.BgDark
import com.jaow.stickermanager.ui.theme.CardDark
import com.jaow.stickermanager.ui.theme.Emerald
import com.jaow.stickermanager.ui.theme.TextPrimary
import com.jaow.stickermanager.ui.theme.TextSecondary

@Composable
fun StandaloneScreen(
    shizukuStatus: ShizukuStatus,
    shizukuFolder: String?,
    folderLinked: Boolean,
    loading: Boolean,
    stickers: List<StandaloneSticker>,
    packs: List<StickerPack>,
    onRequestShizuku: () -> Unit,
    onRetryShizuku: () -> Unit,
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

    val usingDirectShizuku = shizukuStatus == ShizukuStatus.READY
    val hasSource = usingDirectShizuku || folderLinked

    if (!hasSource) {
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
                    if (shizukuStatus == ShizukuStatus.CONNECTING) {
                        CircularProgressIndicator(color = Emerald)
                    } else {
                        Icon(
                            if (shizukuStatus == ShizukuStatus.NEEDS_PERMISSION) Icons.Outlined.Security else Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = Emerald,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = when (shizukuStatus) {
                        ShizukuStatus.NEEDS_PERMISSION -> "Liberar Shizuku"
                        ShizukuStatus.CONNECTING -> "Conectando ao Shizuku..."
                        else -> "Acesso direto via Shizuku"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when (shizukuStatus) {
                        ShizukuStatus.NEEDS_PERMISSION ->
                            "O Shizuku está ativo! Toque abaixo para liberar acesso direto à pasta de figurinhas do WhatsApp."
                        ShizukuStatus.CONNECTING ->
                            "Iniciando serviço de arquivos privilegiado..."
                        else ->
                            "Inicie o Shizuku no celular para ler e apagar figurinhas direto do WhatsApp sem escolher pasta nenhuma."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                if (shizukuStatus == ShizukuStatus.NEEDS_PERMISSION) {
                    Button(
                        onClick = onRequestShizuku,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = BgDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Permitir Shizuku (acesso direto)")
                    }
                } else if (shizukuStatus != ShizukuStatus.CONNECTING) {
                    Button(
                        onClick = onRetryShizuku,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald, contentColor = BgDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Verificar Shizuku")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPickFolder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Escolher pasta manualmente")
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
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (usingDirectShizuku) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null, tint = Emerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Shizuku direto • ${stickers.size} figurinhas" +
                                if (shizukuFolder?.contains("w4b") == true) " (Business)" else " (WhatsApp)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Emerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(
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
                    if (!usingDirectShizuku) {
                        FilledTonalIconButton(onClick = onPickFolder) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = "Trocar pasta")
                        }
                    }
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
                    val model: Any = item.rawPath?.let { ShizukuStickerRef(it) } ?: Uri.parse(item.uriString)
                    StickerTile(
                        model = model,
                        contentDescription = item.name,
                        onClick = { preview = item }
                    )
                }
            }
        }
    }

    preview?.let { item ->
        val model: Any = item.rawPath?.let { ShizukuStickerRef(it) } ?: Uri.parse(item.uriString)
        StickerPreviewDialog(
            model = model,
            title = item.name,
            subtitle = "${item.sizeBytes / 1024} KB • ${if (item.rawPath != null) "WhatsApp (Shizuku)" else "Avulsa"}",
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
