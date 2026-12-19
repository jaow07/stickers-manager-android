package com.jaow.stickermanager

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import coil.Coil
import coil.ImageLoader
import com.jaow.stickermanager.data.StandaloneSticker
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.data.StickerRepository
import com.jaow.stickermanager.data.WaMetadataCache
import com.jaow.stickermanager.data.WaPackGroup
import com.jaow.stickermanager.shizuku.ShizukuManager
import com.jaow.stickermanager.shizuku.ShizukuStatus
import com.jaow.stickermanager.shizuku.ShizukuStickerFetcher
import com.jaow.stickermanager.ui.CreatePackDialog
import com.jaow.stickermanager.ui.PackDetailScreen
import com.jaow.stickermanager.ui.PacksScreen
import com.jaow.stickermanager.ui.PickPackDialog
import com.jaow.stickermanager.ui.StandaloneScreen
import com.jaow.stickermanager.ui.ToolsScreen
import com.jaow.stickermanager.ui.theme.BgDark
import com.jaow.stickermanager.ui.theme.CardElevated
import com.jaow.stickermanager.ui.theme.Emerald
import com.jaow.stickermanager.ui.theme.StickerManagerTheme
import com.jaow.stickermanager.ui.theme.SurfaceDark
import com.jaow.stickermanager.ui.theme.TextPrimary
import com.jaow.stickermanager.ui.theme.TextSecondary
import com.jaow.stickermanager.util.ExportHelper
import com.jaow.stickermanager.util.ImageConverter
import com.jaow.stickermanager.util.ResizeMode
import com.jaow.stickermanager.util.WhatsAppHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : ComponentActivity() {

    private var onWhatsAppResultMessage: ((String) -> Unit)? = null
    private lateinit var shizukuManager: ShizukuManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = StickerRepository(this)
        shizukuManager = ShizukuManager(this)
        shizukuManager.register()

        val imageLoader = ImageLoader.Builder(this)
            .components {
                add(ShizukuStickerFetcher.Factory(shizukuManager))
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            StickerManagerTheme {
                StickerManagerApp(
                    activity = this,
                    repo = repo,
                    shizukuManager = shizukuManager,
                    registerResultCallback = { cb -> onWhatsAppResultMessage = cb }
                )
            }
        }
    }

    override fun onDestroy() {
        shizukuManager.unregister()
        super.onDestroy()
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WhatsAppHelper.REQUEST_ADD_PACK) {
            if (resultCode == RESULT_OK) {
                onWhatsAppResultMessage?.invoke("Pack enviado para o WhatsApp!")
            } else {
                val err = data?.getStringExtra("validation_error")
                onWhatsAppResultMessage?.invoke(
                    if (!err.isNullOrBlank()) "WhatsApp: $err" else "Adição cancelada."
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StickerManagerApp(
    activity: ComponentActivity,
    repo: StickerRepository,
    shizukuManager: ShizukuManager,
    registerResultCallback: ((String) -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var packs by remember { mutableStateOf(repo.getPacks()) }
    var openPackId by remember { mutableStateOf<String?>(null) }
    var showCreatePack by remember { mutableStateOf(false) }

    val shizukuStatus by shizukuManager.status.collectAsState()
    val shizukuFolder by shizukuManager.activeFolder.collectAsState()
    var safUri by remember { mutableStateOf(repo.getSafFolderUri()) }
    var standalone by remember { mutableStateOf<List<StandaloneSticker>>(emptyList()) }
    var loadingStandalone by remember { mutableStateOf(false) }
    var scanningMeta by remember { mutableStateOf(false) }
    var scanDone by remember { mutableIntStateOf(0) }
    var scanTotal by remember { mutableIntStateOf(0) }
    val metaCache = remember { WaMetadataCache(activity).apply { load() } }
    var scanJob by remember { mutableStateOf<Job?>(null) }

    var resizeMode by remember { mutableStateOf(ResizeMode.CONTAIN) }
    var pendingImportPackTarget by remember { mutableStateOf<StickerPack?>(null) }
    var showPickPackForImport by remember { mutableStateOf(false) }

    fun toast(msg: String) {
        scope.launch { snackbarHost.showSnackbar(msg) }
    }

    fun reloadPacks() {
        packs = repo.getPacks()
    }

    fun loadStandaloneFromShizuku() {
        scanJob?.cancel()
        scanJob = scope.launch {
            loadingStandalone = true
            val rawList = withContext(Dispatchers.IO) {
                shizukuManager.listWhatsAppStickers()
            }

            // Apply cached metadata immediately so packs show up instantly
            val mutable = rawList.toMutableList()
            val toScanIndices = mutableListOf<Int>()
            for (i in mutable.indices) {
                val s = mutable[i]
                val path = s.rawPath ?: continue
                val (hit, cachedMeta) = metaCache.get(path, s.sizeBytes, s.lastModified)
                if (hit) {
                    if (cachedMeta != null) {
                        mutable[i] = s.copy(
                            packId = cachedMeta.packId,
                            packName = cachedMeta.packName,
                            publisher = cachedMeta.publisher,
                            emojis = cachedMeta.emojis
                        )
                    }
                } else {
                    toScanIndices.add(i)
                }
            }
            standalone = mutable.toList()
            loadingStandalone = false

            if (toScanIndices.isEmpty()) {
                scanningMeta = false
                scanDone = 0
                scanTotal = 0
                return@launch
            }

            // Scan account-saved stickers FIRST so user's packs show up right away
            toScanIndices.sortByDescending { mutable[it].savedInAccount }

            scanningMeta = true
            scanTotal = toScanIndices.size
            scanDone = 0
            val doneCounter = AtomicInteger(0)
            val sem = Semaphore(8)

            withContext(Dispatchers.IO) {
                coroutineScope {
                    toScanIndices.map { idx ->
                        async {
                            sem.withPermit {
                                val s = mutable[idx]
                                val path = s.rawPath ?: return@withPermit
                                val meta = shizukuManager.readMetadata(path, s.sizeBytes)
                                metaCache.put(path, s.sizeBytes, s.lastModified, meta)
                                if (meta != null) {
                                    synchronized(mutable) {
                                        mutable[idx] = s.copy(
                                            packId = meta.packId,
                                            packName = meta.packName,
                                            publisher = meta.publisher,
                                            emojis = meta.emojis
                                        )
                                    }
                                }
                                val d = doneCounter.incrementAndGet()
                                if (d % 25 == 0 || d == toScanIndices.size) {
                                    val snapshot = synchronized(mutable) { mutable.toList() }
                                    withContext(Dispatchers.Main) {
                                        scanDone = d
                                        standalone = snapshot
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
                metaCache.save()
            }
            standalone = mutable.toList()
            scanningMeta = false
        }
    }

    fun loadStandaloneFromSaf(uri: Uri?) {
        if (uri == null) {
            standalone = emptyList()
            return
        }
        scope.launch {
            loadingStandalone = true
            val list = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = DocumentFile.fromTreeUri(activity, uri) ?: return@runCatching emptyList()
                    dir.listFiles()
                        .asSequence()
                        .filter { it.isFile && (it.name?.endsWith(".webp", true) == true) }
                        .map {
                            StandaloneSticker(
                                uriString = it.uri.toString(),
                                name = it.name ?: "sticker.webp",
                                sizeBytes = it.length(),
                                lastModified = it.lastModified()
                            )
                        }
                        .sortedByDescending { it.lastModified }
                        .toList()
                }.getOrDefault(emptyList())
            }
            standalone = list
            loadingStandalone = false
        }
    }

    fun refreshStandalone() {
        if (shizukuStatus == ShizukuStatus.READY) {
            loadStandaloneFromShizuku()
        } else if (safUri != null) {
            loadStandaloneFromSaf(safUri)
        } else {
            shizukuManager.refreshState()
        }
    }

    LaunchedEffect(Unit) {
        registerResultCallback { msg -> toast(msg) }
    }

    LaunchedEffect(shizukuStatus) {
        if (shizukuStatus == ShizukuStatus.READY) {
            loadStandaloneFromShizuku()
        } else if (safUri != null && standalone.isEmpty()) {
            loadStandaloneFromSaf(safUri)
        }
    }

    suspend fun resolveStickerUri(item: StandaloneSticker): Uri? {
        return if (item.rawPath != null) {
            withContext(Dispatchers.IO) {
                shizukuManager.materializeToCache(item.rawPath)?.let { Uri.fromFile(it) }
            }
        } else {
            Uri.parse(item.uriString)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { activity.contentResolver.takePersistableUriPermission(uri, flags) }
            repo.setSafFolderUri(uri)
            safUri = uri
            loadStandaloneFromSaf(uri)
            toast("Pasta vinculada!")
        }
    }

    val multiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        val targetId = openPackId ?: pendingImportPackTarget?.identifier
        pendingImportPackTarget = null
        if (uris.isEmpty() || targetId == null) return@rememberLauncherForActivityResult
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                var count = 0
                for (u in uris) {
                    if (repo.addStickerFromUri(targetId, u, resizeMode) != null) count++
                }
                count
            }
            WhatsAppHelper.notifyPackChanged(activity, targetId)
            reloadPacks()
            toast("$added figurinha(s) adicionada(s) ao pack.")
        }
    }

    val singleConvertPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                val bytes = ImageConverter.toStickerWebpBytes(activity, uri, resizeMode) ?: return@withContext null
                ExportHelper.saveBytesToDownloads(
                    activity,
                    "sticker_${System.currentTimeMillis()}.webp",
                    "image/webp",
                    bytes
                )
            }
            toast(if (savedPath != null) "Salvo em $savedPath" else "Falha ao converter imagem.")
        }
    }

    val activePack = openPackId?.let { id -> packs.firstOrNull { it.identifier == id } }

    if (activePack != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            PackDetailScreen(
                pack = activePack,
                repo = repo,
                onBack = { openPackId = null },
                onAddImagesClick = { multiImagePicker.launch("image/*") },
                onSendToWhatsApp = {
                    WhatsAppHelper.launchAddPack(activity, activePack)
                        .onSuccess { appName -> toast("Abrindo $appName...") }
                        .onFailure { err -> toast(err.message ?: "Erro ao abrir WhatsApp") }
                },
                onExportZip = {
                    scope.launch {
                        val path = withContext(Dispatchers.IO) {
                            ExportHelper.exportPackAsZip(activity, repo, activePack)
                        }
                        toast(if (path != null) "Pack salvo em $path" else "Erro ao gerar ZIP.")
                    }
                },
                onExportSticker = { sticker, asPng ->
                    scope.launch {
                        val path = withContext(Dispatchers.IO) {
                            ExportHelper.exportPackSticker(activity, repo, activePack, sticker.fileName, asPng)
                        }
                        toast(if (path != null) "Salvo em $path" else "Erro ao baixar figurinha.")
                    }
                },
                onDeleteSticker = { sticker ->
                    repo.deleteSticker(activePack.identifier, sticker.fileName)
                    WhatsAppHelper.notifyPackChanged(activity, activePack.identifier)
                    reloadPacks()
                    toast("Figurinha apagada do pack.")
                },
                onRenamePack = { name, pub ->
                    repo.renamePack(activePack.identifier, name, pub)
                    WhatsAppHelper.notifyPackChanged(activity, activePack.identifier)
                    reloadPacks()
                    toast("Pack atualizado.")
                },
                onDeletePack = {
                    repo.deletePack(activePack.identifier)
                    openPackId = null
                    reloadPacks()
                    toast("Pack apagado.")
                }
            )
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
        return
    }

    Scaffold(
        containerColor = BgDark,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceDark,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Stickers Manager"
                            1 -> "Figurinhas WhatsApp"
                            else -> "Ferramentas"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showCreatePack = true },
                    containerColor = Emerald,
                    contentColor = BgDark
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Novo pack")
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Outlined.Collections, contentDescription = null) },
                    label = { Text("Packs") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Emerald,
                        selectedTextColor = Emerald,
                        indicatorColor = CardElevated,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Outlined.FolderSpecial, contentDescription = null) },
                    label = { Text("WhatsApp") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Emerald,
                        selectedTextColor = Emerald,
                        indicatorColor = CardElevated,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                    label = { Text("Ferramentas") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Emerald,
                        selectedTextColor = Emerald,
                        indicatorColor = CardElevated,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> PacksScreen(
                packs = packs,
                repo = repo,
                onOpenPack = { openPackId = it.identifier },
                onCreatePackClick = { showCreatePack = true },
                modifier = Modifier.padding(padding)
            )
            1 -> StandaloneScreen(
                shizukuStatus = shizukuStatus,
                shizukuFolder = shizukuFolder,
                folderLinked = safUri != null,
                loading = loadingStandalone,
                scanningMeta = scanningMeta,
                scanDone = scanDone,
                scanTotal = scanTotal,
                stickers = standalone,
                packs = packs,
                onRequestShizuku = { shizukuManager.requestPermission() },
                onRetryShizuku = { shizukuManager.refreshState() },
                onPickFolder = { folderPicker.launch(safUri) },
                onRefresh = { refreshStandalone() },
                onDownloadSticker = { item, asPng ->
                    scope.launch {
                        val resolved = resolveStickerUri(item)
                        if (resolved == null) {
                            toast("Falha ao ler figurinha.")
                            return@launch
                        }
                        val path = withContext(Dispatchers.IO) {
                            ExportHelper.exportStandaloneSticker(activity, resolved, item.name, asPng)
                        }
                        toast(if (path != null) "Salvo em $path" else "Erro ao baixar figurinha.")
                    }
                },
                onDownloadWaPackZip = { group: WaPackGroup ->
                    scope.launch {
                        toast("Gerando ZIP de \"${group.name}\" (${group.stickers.size} fig)...")
                        val path = withContext(Dispatchers.IO) {
                            ExportHelper.exportWaPackAsZip(activity, shizukuManager, group)
                        }
                        toast(if (path != null) "Pack salvo em $path" else "Erro ao gerar ZIP.")
                    }
                },
                onAddToPack = { item, pack ->
                    scope.launch {
                        val resolved = resolveStickerUri(item)
                        if (resolved == null) {
                            toast("Falha ao ler figurinha.")
                            return@launch
                        }
                        val added = withContext(Dispatchers.IO) {
                            repo.addStickerFromUri(pack.identifier, resolved, resizeMode)
                        }
                        if (added != null) {
                            WhatsAppHelper.notifyPackChanged(activity, pack.identifier)
                            reloadPacks()
                            toast("Adicionada ao pack \"${pack.name}\".")
                        } else {
                            toast("Não foi possível adicionar ao pack.")
                        }
                    }
                },
                onDeleteSticker = { item ->
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) {
                            if (item.rawPath != null) {
                                shizukuManager.deleteFile(item.rawPath)
                            } else {
                                runCatching {
                                    DocumentFile.fromSingleUri(activity, Uri.parse(item.uriString))?.delete() == true
                                }.getOrDefault(false)
                            }
                        }
                        if (deleted) {
                            standalone = standalone.filterNot { it.uriString == item.uriString }
                            toast("Figurinha apagada.")
                        } else {
                            toast("Sem permissão para apagar este arquivo.")
                        }
                    }
                },
                modifier = Modifier.padding(padding)
            )
            else -> ToolsScreen(
                packs = packs,
                standaloneCount = standalone.size,
                resizeMode = resizeMode,
                onResizeModeChange = { resizeMode = it },
                onConvertStandaloneClick = { singleConvertPicker.launch("image/*") },
                onImportToPackClick = { showPickPackForImport = true },
                modifier = Modifier.padding(padding)
            )
        }
    }

    if (showCreatePack) {
        CreatePackDialog(
            onDismiss = { showCreatePack = false },
            onConfirm = { name, pub ->
                val created = repo.createPack(name, pub)
                reloadPacks()
                showCreatePack = false
                openPackId = created.identifier
                toast("Pack \"${created.name}\" criado!")
            }
        )
    }

    if (showPickPackForImport) {
        PickPackDialog(
            packs = packs,
            onDismiss = { showPickPackForImport = false },
            onSelect = { pack ->
                showPickPackForImport = false
                pendingImportPackTarget = pack
                multiImagePicker.launch("image/*")
            }
        )
    }
}
