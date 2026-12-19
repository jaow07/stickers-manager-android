package com.jaow.stickermanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.ui.theme.CardDark
import com.jaow.stickermanager.ui.theme.Emerald
import com.jaow.stickermanager.ui.theme.TextPrimary
import com.jaow.stickermanager.ui.theme.TextSecondary
import com.jaow.stickermanager.util.ResizeMode

@Composable
fun ToolsScreen(
    packs: List<StickerPack>,
    standaloneCount: Int,
    resizeMode: ResizeMode,
    onResizeModeChange: (ResizeMode) -> Unit,
    onConvertStandaloneClick: () -> Unit,
    onImportToPackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalPackStickers = packs.sumOf { it.stickers.size }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(shape = RoundedCornerShape(20.dp), color = CardDark, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem("Packs", packs.size.toString())
                StatItem("Em packs", totalPackStickers.toString())
                StatItem("Avulsas", standaloneCount.toString())
            }
        }

        Surface(shape = RoundedCornerShape(20.dp), color = CardDark, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Emerald)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Conversor Rápido (512×512 WebP)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Text(
                    "Qualquer imagem (JPG, PNG, WebP) é redimensionada para 512×512 e comprimida abaixo de 100 KB no padrão do WhatsApp.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = resizeMode == ResizeMode.CONTAIN,
                        onClick = { onResizeModeChange(ResizeMode.CONTAIN) },
                        label = { Text("Ajustar (transparente)") }
                    )
                    FilterChip(
                        selected = resizeMode == ResizeMode.CROP,
                        onClick = { onResizeModeChange(ResizeMode.CROP) },
                        label = { Text("Preencher (crop)") }
                    )
                }
                Button(
                    onClick = onConvertStandaloneClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Converter e baixar avulsa (Downloads)")
                }
                FilledTonalButton(
                    onClick = onImportToPackClick,
                    enabled = packs.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Importar imagem direto em um pack")
                }
            }
        }

        Surface(shape = RoundedCornerShape(20.dp), color = CardDark, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = Emerald)
                    Spacer(Modifier.width(8.dp))
                    Text("Como funciona", fontWeight = FontWeight.Bold, color = TextPrimary)
                }
                Text(
                    "• Packs: crie até 30 figurinhas por pack (mínimo 3 para o WhatsApp aceitar), baixe uma figurinha em WebP/PNG ou o pack inteiro em ZIP.\n" +
                        "• Avulsas: vincule a pasta WhatsApp Stickers pelo botão de pasta para listar, baixar, apagar ou puxar para um pack.\n" +
                        "• Downloads: tudo que você baixa vai para Downloads/StickersManager.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Emerald)
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
