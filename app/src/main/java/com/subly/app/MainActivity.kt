package com.subly.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.google.gson.Gson
import com.subly.app.data.*
import com.subly.app.notifications.ReminderScheduler
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private val HomeLilac = Color(0xFF625B91)
private val HomeMint = Color(0xFF456B60)
private val HomePeach = Color(0xFF895D43)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SublyApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SublyApp() {
    val context = LocalContext.current
    val db = remember { SublyDatabase.get(context) }
    val repo = remember { SubscriptionRepository(db.dao()) }
    val subscriptions by repo.subscriptions.collectAsStateWithLifecycle(emptyList())
    val payments by repo.payments.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()

    var dark by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Subscription?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val payload = BackupData(subscriptions, payments)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(Gson().toJson(payload))
                } ?: error("Não foi possível criar o arquivo.")
            }.onSuccess { message = "Backup exportado." }
                .onFailure { message = "Falha ao exportar: ${it.message}" }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Arquivo vazio.")
                val data = Gson().fromJson(json, BackupData::class.java)
                repo.replaceAll(data.subscriptions ?: emptyList(), data.payments ?: emptyList())
            }.onSuccess { message = "Backup restaurado." }
                .onFailure { message = "Não foi possível restaurar: ${it.message}" }
        }
    }

    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFD0C7FF),
            onPrimary = Color(0xFF302A4D),
            secondary = Color(0xFFB5DCCF),
            tertiary = Color(0xFFFFD0B5),
            background = Color(0xFF111116),
            onBackground = Color(0xFFE7E1EC),
            surface = Color(0xFF19191F),
            onSurface = Color(0xFFE7E1EC),
            surfaceVariant = Color(0xFF292832),
            onSurfaceVariant = Color(0xFFCAC4D0)
        )
    } else {
        lightColorScheme(
            primary = HomeLilac,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE8E2FF),
            onPrimaryContainer = Color(0xFF211A42),
            secondary = HomeMint,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD5EDE3),
            onSecondaryContainer = Color(0xFF102F26),
            tertiary = HomePeach,
            tertiaryContainer = Color(0xFFFFE1CF),
            background = Color(0xFFF7F5FA),
            onBackground = Color(0xFF1C1B20),
            surface = Color(0xFFFFFBFF),
            onSurface = Color(0xFF1C1B20),
            surfaceVariant = Color(0xFFECE8F1),
            onSurfaceVariant = Color(0xFF494650)
        )
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as ComponentActivity).window
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
    }

    MaterialTheme(colorScheme = scheme, typography = Typography()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("Subly", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    listOf("Seu universo de assinaturas", "Entenda seus gastos", "Seus pagamentos", "Preferências")[selectedTab],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            floatingActionButton = {
                if (selectedTab == 0) {
                    ExtendedFloatingActionButton(
                        onClick = { editing = null; showEditor = true },
                        icon = { Icon(Icons.Default.Add, null) },
                        text = { Text("Adicionar") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, null) },
                        label = { Text("Início") },
                        alwaysShowLabel = true
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.DonutLarge, null) },
                        label = { Text("Análises") },
                        alwaysShowLabel = true
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.ReceiptLong, null) },
                        label = { Text("Histórico") },
                        alwaysShowLabel = true
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.Tune, null) },
                        label = { Text("Ajustes") },
                        alwaysShowLabel = true
                    )
                }
            }
        ) { padding ->
            AnimatedContent(
                targetState = selectedTab,
                modifier = Modifier.padding(padding),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                label = "subly-pages"
            ) { page ->
                when (page) {
                    0 -> HomeScreen(
                        subscriptions,
                        onEdit = { editing = it; showEditor = true },
                        onDelete = { scope.launch { repo.delete(it) } },
                        onPaid = { item -> scope.launch { repo.markPaid(item, nextBilling(item)) } }
                    )
                    1 -> AnalyticsScreen(subscriptions)
                    2 -> HistoryScreen(payments)
                    else -> SettingsScreen(
                        dark = dark,
                        onThemeChange = { dark = it },
                        onExport = { exportLauncher.launch("subly-backup.json") },
                        onImport = { importLauncher.launch(arrayOf("application/json")) }
                    )
                }
            }
        }

        if (showEditor) {
            SubscriptionEditor(
                initial = editing,
                onDismiss = { showEditor = false },
                onSave = { item ->
                    scope.launch {
                        repo.save(item)
                        if (item.active) {
                            ReminderScheduler.schedule(
                                context,
                                if (item.id == 0L) System.currentTimeMillis() else item.id,
                                item.name,
                                item.nextBillingDate
                            )
                        }
                    }
                    showEditor = false
                }
            )
        }

        message?.let { text ->
            AlertDialog(
                onDismissRequest = { message = null },
                confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
                text = { Text(text) }
            )
        }
    }
}

private data class BackupData(val subscriptions: List<Subscription>?, val payments: List<Payment>?)

@Composable
private fun HomeScreen(
    items: List<Subscription>,
    onEdit: (Subscription) -> Unit,
    onDelete: (Subscription) -> Unit,
    onPaid: (Subscription) -> Unit
) {
    val active = items.filter { it.active }
    val monthly = active.sumOf { monthlyEquivalent(it) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SEU DIA, MAIS ORGANIZADO", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Tudo sob controle.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Acompanhe o que você assina e quanto investe nisso.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "Custo mensal",
                        value = money(monthly, "BRL"),
                        icon = Icons.Default.Payments,
                        modifier = Modifier.weight(1.25f),
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    MetricTile(
                        title = "Ativas",
                        value = active.size.toString(),
                        icon = Icons.Default.Layers,
                        modifier = Modifier.weight(0.75f),
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        content = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CalendarMonth, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Projeção para 12 meses", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(money(monthly * 12, "BRL"), style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Suas assinaturas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${items.size} serviços cadastrados", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text("${active.size} ativas", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
        if (items.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Subscriptions, null, modifier = Modifier.size(42.dp),
                            tint = MaterialTheme.colorScheme.primary)
                        Text("Sua lista começa aqui", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Adicione seu primeiro serviço para acompanhar cobranças, valores e datas.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        items(items, key = { it.id }) { item ->
            SubscriptionCard(item, onEdit, onDelete, onPaid)
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    container: Color,
    content: Color
) {
    Card(modifier = modifier, shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = content, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.82f))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = content)
        }
    }
}

@Composable
private fun SubscriptionCard(
    item: Subscription,
    onEdit: (Subscription) -> Unit,
    onDelete: (Subscription) -> Unit,
    onPaid: (Subscription) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(50.dp).clip(RoundedCornerShape(17.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.logoUri != null) {
                        Image(
                            painter = rememberAsyncImagePainter(Uri.parse(item.logoUri)),
                            contentDescription = "Logo de ${item.name}",
                            modifier = Modifier.size(34.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text(item.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${item.category}  ·  ${cadenceLabel(item)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(money(item.amount, item.currency), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Text(if (item.active) "ATIVA" else "PAUSADA", style = MaterialTheme.typography.labelSmall,
                        color = if (item.active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Event, null, modifier = Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(7.dp))
                Text("Próxima cobrança: ${dateLabel(item.nextBillingDate)}",
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { onEdit(item) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Editar")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { onPaid(item) }, enabled = item.active,
                    modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Registrar pagamento")
                }
                IconButton(onClick = { onDelete(item) }) {
                    Icon(Icons.Default.DeleteOutline, "Excluir assinatura",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AnalyticsScreen(items: List<Subscription>) {
    val active = items.filter { it.active }
    val groups = active.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { monthlyEquivalent(it) } }
    val total = groups.values.sum().coerceAtLeast(0.01)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Visão financeira", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Uma leitura simples dos seus compromissos recorrentes.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Insights, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Total mensal estimado", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                    Text(money(active.sumOf { monthlyEquivalent(it) }, "BRL"),
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Equivalente a ${money(active.sumOf { monthlyEquivalent(it) } * 12, "BRL")} por ano",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        item {
            Text("Distribuição por categoria", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (groups.isEmpty()) {
            item { Text("Cadastre assinaturas ativas para visualizar a distribuição.",
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(groups.entries.sortedByDescending { it.value }) { entry ->
            Card(shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.key, fontWeight = FontWeight.SemiBold)
                            Text("${(entry.value / total * 100).toInt()}% dos gastos",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(money(entry.value, "BRL"), fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { (entry.value / total).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryScreen(payments: List<Payment>) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Histórico", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Pagamentos que você já registrou.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (payments.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.ReceiptLong, null, modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("Ainda sem pagamentos", fontWeight = FontWeight.SemiBold)
                        Text("Os registros aparecerão aqui depois que marcar uma assinatura como paga.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        items(payments, key = { it.id }) { payment ->
            Card(shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(payment.subscriptionName, fontWeight = FontWeight.SemiBold)
                        Text(dateLabel(payment.paidAt), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(money(payment.amount, payment.currency), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    dark: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        item {
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Deixe o Subly do seu jeito.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            SettingsGroup(title = "APARÊNCIA", icon = Icons.Default.Palette) {
                Text("Tema do aplicativo", fontWeight = FontWeight.SemiBold)
                Text("Escolha como o Subly aparece no seu dispositivo.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    FilterChip(selected = !dark, onClick = { onThemeChange(false) },
                        label = { Text("Claro") }, leadingIcon = { Icon(Icons.Default.LightMode, null) })
                    FilterChip(selected = dark, onClick = { onThemeChange(true) },
                        label = { Text("Escuro") }, leadingIcon = { Icon(Icons.Default.DarkMode, null) })
                }
            }
        }
        item {
            SettingsGroup(title = "SEUS DADOS", icon = Icons.Default.Backup) {
                Text("Backup e restauração", fontWeight = FontWeight.SemiBold)
                Text("Exporte uma cópia local ou restaure seus dados de um arquivo JSON.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilledTonalButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileUpload, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Exportar backup")
                }
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileDownload, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Restaurar backup")
                }
            }
        }
        item {
            SettingsGroup(title = "SOBRE", icon = Icons.Default.Info) {
                Text("Subly", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Gerenciador de assinaturas local e de código aberto.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Sem conta, anúncios ou sincronização obrigatória.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(shape = RoundedCornerShape(25.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(9.dp))
                Text(title, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionEditor(
    initial: Subscription?,
    onDismiss: () -> Unit,
    onSave: (Subscription) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var amount by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
    var currency by remember { mutableStateOf(initial?.currency ?: "BRL") }
    var category by remember { mutableStateOf(initial?.category ?: "Entretenimento") }
    var cadence by remember { mutableStateOf(initial?.cadence ?: "MONTHLY") }
    var customDays by remember { mutableStateOf(initial?.customDays?.toString() ?: "30") }
    var date by remember { mutableStateOf(initial?.nextBillingDate ?: System.currentTimeMillis() + TimeUnit.DAYS.toMillis(30)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }
    var logoUri by remember { mutableStateOf(initial?.logoUri) }
    val context = LocalContext.current
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            logoUri = uri.toString()
        }
    }
    val datePicker = rememberDatePickerState(initialSelectedDateMillis = date)
    var showDate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nova assinatura" else "Editar assinatura") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome do serviço") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor") },
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true)
                OutlinedTextField(currency, { currency = it.uppercase().take(3) },
                    label = { Text("Moeda (BRL, USD, EUR...)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Categoria") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Frequência", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    FilterChip(selected = cadence == "MONTHLY", onClick = { cadence = "MONTHLY" }, label = { Text("Mensal") })
                    FilterChip(selected = cadence == "YEARLY", onClick = { cadence = "YEARLY" }, label = { Text("Anual") })
                    FilterChip(selected = cadence == "CUSTOM", onClick = { cadence = "CUSTOM" }, label = { Text("Personalizada") })
                }
                if (cadence == "CUSTOM") {
                    OutlinedTextField(customDays, { customDays = it.filter(Char::isDigit) },
                        label = { Text("Intervalo em dias") }, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CalendarMonth, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Próxima cobrança: ${dateLabel(date)}")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (logoUri != null) {
                        Image(rememberAsyncImagePainter(Uri.parse(logoUri)), "Logo do serviço",
                            Modifier.size(42.dp), contentScale = ContentScale.Fit)
                    }
                    OutlinedButton(onClick = { logoPicker.launch(arrayOf("image/*")) }) {
                        Icon(Icons.Default.Image, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (logoUri == null) "Escolher logo" else "Trocar logo")
                    }
                    if (logoUri != null) TextButton(onClick = { logoUri = null }) { Text("Remover") }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Observações (opcional)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Assinatura ativa")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = amount.replace(",", ".").toDoubleOrNull()
                if (name.isBlank() || parsed == null || parsed < 0 || currency.length != 3) {
                    error = "Informe nome, valor válido e moeda com 3 letras."
                } else {
                    onSave(
                        Subscription(
                            id = initial?.id ?: 0,
                            name = name.trim(),
                            amount = parsed,
                            currency = currency,
                            cadence = cadence,
                            customDays = customDays.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                            nextBillingDate = date,
                            category = category.ifBlank { "Outros" },
                            notes = notes,
                            logoUri = logoUri,
                            active = active
                        )
                    )
                }
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )

    if (showDate) {
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    datePicker.selectedDateMillis?.let { date = it }
                    showDate = false
                }) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancelar") } }
        ) { DatePicker(state = datePicker) }
    }
}

private fun monthlyEquivalent(item: Subscription): Double = when (item.cadence) {
    "YEARLY" -> item.amount / 12.0
    "CUSTOM" -> item.amount * 30.4375 / item.customDays.coerceAtLeast(1)
    else -> item.amount
}

private fun nextBilling(item: Subscription): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = item.nextBillingDate }
    when (item.cadence) {
        "YEARLY" -> cal.add(Calendar.YEAR, 1)
        "CUSTOM" -> cal.add(Calendar.DAY_OF_YEAR, item.customDays.coerceAtLeast(1))
        else -> cal.add(Calendar.MONTH, 1)
    }
    return cal.timeInMillis
}

private fun money(value: Double, currency: String): String = runCatching {
    NumberFormat.getCurrencyInstance().apply { this.currency = Currency.getInstance(currency) }.format(value)
}.getOrElse { "$currency ${"%.2f".format(Locale.US, value)}" }

private fun dateLabel(time: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(time))

private fun cadenceLabel(item: Subscription): String = when (item.cadence) {
    "YEARLY" -> "Anual"
    "CUSTOM" -> "A cada ${item.customDays} dias"
    else -> "Mensal"
}
