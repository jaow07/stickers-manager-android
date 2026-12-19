package com.jaow.stickermanager.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jaow.stickermanager.data.StandaloneSticker
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.data.WaPackGroup
import com.jaow.stickermanager.shizuku.ShizukuStatus
import com.jaow.stickermanager.shizuku.ShizukuStickerRef
import com.jaow.stickermanager.ui.theme.BgDark
import com.jaow.stickermanager.ui.theme.CardDark
import com.jaow.stickermanager.ui.theme.CardElevated
import com.jaow.stickermanager.ui.theme.Emerald
import com.jaow.stickermanager.ui.theme.TextPrimary
import com.jaow.stickermanager.ui.theme.TextSecondary

@Composable
fun StandaloneScreen(
    shizukuStatus: ShizukuStatus,
    shizukuFolder: String?,
    folderLinked: Boolean,
    loading: Boolean,
    scanningMeta: Boolean,
    scanDone: Int,
    scanTotal: Int,
    stickers: List<StandaloneSticker>,
    packs: List<StickerPack>,
    onRequestShizuku: () -> Unit,
    onRetryShizuku: () -> Unit,
    onPickFolder: () -> Unit,
    onRefresh: () -> Unit,
    onDownloadSticker: (StandaloneSticker, Boolean) -> Unit,
    onDownloadWaPackZip: (WaPackGroup) -> Unit,
    onAddToPack: (StandaloneSticker, StickerPack) -> Unit,
    onDeleteSticker: (StandaloneSticker) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    // 0 = Packs (default), 1 = Todas, 2 = Sem pack
    var viewMode by remember { mutableIntStateOf(0) }
    var onlySaved by remember { mutableStateOf(true) }
    var openGroupKey by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<StandaloneSticker?>(null) }
    var pickPackFor by remember { mutableStateOf<StandaloneSticker?>(null) }

    val usingDirectShizuku = shizukuStatus == ShizukuStatus.READY
    val hasSource = usingDirectShizuku || folderLinked
    val savedCount = remember(stickers) { stickers.count { it.savedInAccount } }
    val scopedStickers = remember(stickers, onlySaved, savedCount) {
        if (onlySaved && savedCount > 0) stickers.filter { it.savedInAccount } else stickers
    }

    val allGroups = remember(scopedStickers) {
        val grouped = scopedStickers.groupBy { s ->
            val id = s.packId?.takeIf { it.isNotBlank() }
            if (id != null) id else "__standalone__"
        }
        val realPacks = grouped
            .filterKeys { it != "__standalone__" }
            .map { (key, list) ->
                val sample = list.firstOrNull { !it.packName.isNullOrBlank() } ?: list.first()
                WaPackGroup(
                    key = key,
                    name = sample.packName ?: "Pack ${key.take(6)}",
                    publisher = sample.publisher ?: "WhatsApp",
                    stickers = list,
                    isStandalone = false
                )
            }
            .sortedByDescending { it.stickers.size }

        val standaloneList = grouped["__standalone__"].orEmpty()
        if (standaloneList.isNotEmpty()) {
            realPacks + WaPackGroup(
                key = "__standalone__",
                name = "Sem pack (Avulsas)",
                publisher = "Individuais",
                stickers = standaloneList,
                isStandalone = true
            )
        } else {
            realPacks
        }
    }

    val filteredGroups = remember(allGroups, query) {
        val q = query.trim()
        if (q.isEmpty()) allGroups
        else allGroups.filter { g ->
            g.name.contains(q, ignoreCase = true) ||
                g.publisher.contains(q, ignoreCase = true) ||
                g.stickers.any {
                    it.name.contains(q, ignoreCase = true) ||
                        it.emojis.any { e -> e.contains(q) }
                }
        }
    }

    val filteredStickers = remember(scopedStickers, query, viewMode) {
        val base = if (viewMode == 2) {
            scopedStickers.filter { it.packId.isNullOrBlank() }
        } else {
            scopedStickers
        }
        val q = query.trim()
        if (q.isEmpty()) base
        else base.filter { s ->
            s.name.contains(q, ignoreCase = true) ||
                (s.packName?.contains(q, ignoreCase = true) == true) ||
                (s.publisher?.contains(q, ignoreCase = true) == true) ||
                s.emojis.any { e -> e.contains(q) }
        }
    }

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
                            "O Shizuku está ativo! Toque abaixo para liberar acesso direto às figurinhas do WhatsApp."
                        ShizukuStatus.CONNECTING ->
                            "Iniciando serviço privilegiado..."
                        else ->
                            "Inicie o Shizuku no celular para organizar e apagar figurinhas direto do WhatsApp."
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
                OutlinedButton(onClick = onPickFolder, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Escolher pasta manualmente")
                }
            }
        }
        return
    }

    val openGroup = openGroupKey?.let { key -> allGroups.firstOrNull { it.key == key } }

    if (openGroup != null) {
        Column(modifier = modifier.fillMaxSize()) {
            Surface(
                color = CardDark,
                shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { openGroupKey = null }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = openGroup.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${openGroup.publisher} • ${openGroup.stickers.size} figurinha(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(onClick = { onDownloadWaPackZip(openGroup) }) {
                            Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ZIP")
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(openGroup.stickers, key = { it.uriString }) { item ->
                    val model: Any = item.rawPath?.let { ShizukuStickerRef(it) } ?: Uri.parse(item.uriString)
                    StickerTile(
                        model = model,
                        contentDescription = item.name,
                        onClick = { preview = item }
                    )
                }
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            Surface(
                color = CardDark,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Bolt, contentDescription = null, tint = Emerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            val realPackCount = allGroups.count { !it.isStandalone }
                            Text(
                                text = (if (usingDirectShizuku) "Shizuku" else "Pasta") +
                                    " • $realPackCount packs • ${stickers.size} fig",
                                style = MaterialTheme.typography.labelMedium,
                                color = Emerald,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (shizukuFolder?.contains("w4b") == true) {
                            Text("Business", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }

                    if (scanningMeta && scanTotal > 0) {
                        val progress = (scanDone.toFloat() / scanTotal.toFloat()).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Identificando packs... $scanDone / $scanTotal",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                color = Emerald,
                                trackColor = CardElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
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
                            placeholder = { Text("Buscar pack, autor ou nome...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Limpar")
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalIconButton(onClick = onRefresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Atualizar")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (savedCount > 0) {
                            FilterChip(
                                selected = onlySaved,
                                onClick = { onlySaved = true },
                                label = { Text("Minha conta ($savedCount)") }
                            )
                            FilterChip(
                                selected = !onlySaved,
                                onClick = { onlySaved = false },
                                label = { Text("Chat (${stickers.size})") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = viewMode == 0,
                            onClick = { viewMode = 0 },
                            label = { Text("Packs (${allGroups.count { !it.isStandalone }})") }
                        )
                        FilterChip(
                            selected = viewMode == 1,
                            onClick = { viewMode = 1 },
                            label = { Text("Grade (${scopedStickers.size})") }
                        )
                        val looseCount = scopedStickers.count { it.packId.isNullOrBlank() }
                        FilterChip(
                            selected = viewMode == 2,
                            onClick = { viewMode = 2 },
                            label = { Text("Sem pack ($looseCount)") }
                        )
                    }
                }
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Emerald)
                }
            } else if (viewMode == 0) {
                if (filteredGroups.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Nenhum pack encontrado para \"$query\".", color = TextSecondary)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredGroups, key = { it.key }) { group ->
                            WaPackCard(
                                group = group,
                                onOpen = { openGroupKey = group.key },
                                onDownloadZip = { onDownloadWaPackZip(group) }
                            )
                        }
                    }
                }
            } else {
                if (filteredStickers.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Nenhuma figurinha encontrada.", color = TextSecondary)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredStickers, key = { it.uriString }) { item ->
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
        }
    }

    preview?.let { item ->
        val model: Any = item.rawPath?.let { ShizukuStickerRef(it) } ?: Uri.parse(item.uriString)
        val sub = buildString {
            append("${item.sizeBytes / 1024} KB")
            if (item.savedInAccount) {
                append(" • Na sua conta")
            }
            if (!item.packName.isNullOrBlank()) {
                append(" • Pack: ${item.packName}")
            } else {
                append(" • Sem pack")
            }
        }
        StickerPreviewDialog(
            model = model,
            title = item.name,
            subtitle = sub,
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

@Composable
private fun WaPackCard(
    group: WaPackGroup,
    onOpen: () -> Unit,
    onDownloadZip: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen),
        color = CardDark
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (group.isStandalone) TextSecondary else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${group.publisher} • ${group.stickers.size} figurinha(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalIconButton(onClick = onDownloadZip) {
                    Icon(Icons.Outlined.FolderZip, contentDescription = "Baixar pack ZIP", tint = Emerald)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                group.stickers.take(4).forEach { s ->
                    val model: Any = s.rawPath?.let { ShizukuStickerRef(it) } ?: Uri.parse(s.uriString)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(62.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardElevated)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = model,
                            contentDescription = s.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                repeat((4 - group.stickers.size).coerceAtLeast(0)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
