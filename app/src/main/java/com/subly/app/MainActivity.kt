package com.subly.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import coil.compose.rememberAsyncImagePainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.subly.app.data.*
import com.subly.app.notifications.ReminderScheduler
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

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

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val payload = BackupData(subscriptions, payments)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(Gson().toJson(payload)) }
            message = "Backup exportado."
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Arquivo vazio")
                val data = Gson().fromJson(json, BackupData::class.java)
                repo.replaceAll(data.subscriptions ?: emptyList(), data.payments ?: emptyList())
            }.onSuccess { message = "Backup restaurado." }
                .onFailure { message = "Não foi possível restaurar: ${it.message}" }
        }
    }

    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFFB7A6FF), secondary = Color(0xFF8FD8C8),
        background = Color(0xFF101018), surface = Color(0xFF191923),
        surfaceVariant = Color(0xFF252532)
    ) else lightColorScheme(
        primary = Color(0xFF6750A4), secondary = Color(0xFF287D70),
        background = Color(0xFFF7F5FC), surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFEDEAF5)
    )
    val view = LocalView.current
    SideEffect {
        val window = (view.context as ComponentActivity).window
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
    }
    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Subly", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                            Text(listOf("Suas assinaturas", "Visão dos gastos", "Pagamentos registrados", "Preferências")[selectedTab], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            floatingActionButton = {
                if (selectedTab == 0) FloatingActionButton(onClick = { editing = null; showEditor = true }) {
                    Icon(Icons.Default.Add, "Adicionar assinatura")
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selectedTab == 0, { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Início") })
                    NavigationBarItem(selectedTab == 1, { selectedTab = 1 }, icon = { Icon(Icons.Default.Analytics, null) }, label = { Text("Análises") })
                    NavigationBarItem(selectedTab == 2, { selectedTab = 2 }, icon = { Icon(Icons.Default.History, null) }, label = { Text("Histórico") })
                    NavigationBarItem(selectedTab == 3, { selectedTab = 3 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Configurações") })
                }
            }
        ) { padding ->
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "main-pages"
            ) { page ->
                when (page) {
                    0 -> HomeScreen(subscriptions, Modifier.padding(padding), onEdit = { editing = it; showEditor = true }, onDelete = { scope.launch { repo.delete(it) } }, onPaid = { item -> scope.launch { repo.markPaid(item, nextBilling(item)) } })
                    1 -> AnalyticsScreen(subscriptions, Modifier.padding(padding))
                    2 -> HistoryScreen(payments, Modifier.padding(padding))
                    else -> SettingsScreen(dark = dark, onThemeChange = { dark = it }, onExport = { exportLauncher.launch("subly-backup.json") }, onImport = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.padding(padding))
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
                        if (item.active) ReminderScheduler.schedule(context, if (item.id == 0L) System.currentTimeMillis() else item.id, item.name, item.nextBillingDate)
                    }
                    showEditor = false
                }
            )
        }
        message?.let { text ->
            LaunchedEffect(text) { kotlinx.coroutines.delay(2500); message = null }
            SnackbarHost(hostState = remember { SnackbarHostState() }) { }
            AlertDialog(onDismissRequest = { message = null }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }, text = { Text(text) })
        }
    }
}

private data class BackupData(val subscriptions: List<Subscription>?, val payments: List<Payment>?)

@Composable
private fun HomeScreen(
    items: List<Subscription>, modifier: Modifier,
    onEdit: (Subscription) -> Unit, onDelete: (Subscription) -> Unit, onPaid: (Subscription) -> Unit
) {
    val active = items.filter { it.active }
    val monthly = active.sumOf { monthlyEquivalent(it) }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(vertical = 20.dp)) {
        item {
            Text("Olá!", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("Visão geral", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard("Por mês", money(monthly, "BRL"), Modifier.weight(1f))
                SummaryCard("Ativas", active.size.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(2.dp))
            SummaryCard("Projeção anual", money(monthly * 12, "BRL"), Modifier.fillMaxWidth())
        }
        item { Text("Suas assinaturas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (items.isEmpty()) item { Text("Nenhuma assinatura cadastrada. Toque em + para adicionar.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(items, key = { it.id }) { item ->
            Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.logoUri != null) {
                            Image(
                                painter = rememberAsyncImagePainter(Uri.parse(item.logoUri)),
                                contentDescription = "Logo de ${item.name}",
                                modifier = Modifier.size(42.dp),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${item.category} • ${cadenceLabel(item)} • ${dateLabel(item.nextBillingDate)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(money(item.amount, item.currency), fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onEdit(item) }) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(4.dp)); Text("Editar") }
                        TextButton(onClick = { onPaid(item) }, enabled = item.active) { Icon(Icons.Default.Check, null); Spacer(Modifier.width(4.dp)); Text("Pago") }
                        TextButton(onClick = { onDelete(item) }) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(4.dp)); Text("Excluir") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AnalyticsScreen(items: List<Subscription>, modifier: Modifier) {
    val active = items.filter { it.active }
    val groups = active.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { monthlyEquivalent(it) } }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 20.dp)) {
        item { Text("Análises", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item { SummaryCard("Gasto mensal estimado", money(active.sumOf { monthlyEquivalent(it) }, "BRL"), Modifier.fillMaxWidth()) }
        item { SummaryCard("Gasto anual estimado", money(active.sumOf { monthlyEquivalent(it) } * 12, "BRL"), Modifier.fillMaxWidth()) }
        item { Text("Por categoria", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        items(groups.entries.sortedByDescending { it.value }) { entry ->
            val total = groups.values.sum().coerceAtLeast(0.01)
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(entry.key, fontWeight = FontWeight.SemiBold)
                        Text(money(entry.value, "BRL"), fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = { (entry.value / total).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant)
                    Text("${(entry.value / total * 100).toInt()}% do total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 18.dp)) {
        item {
            Text("Configurações", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Personalize o Subly e cuide dos seus dados", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Aparência", fontWeight = FontWeight.SemiBold)
                            Text("Escolha o tema do aplicativo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !dark, onClick = { onThemeChange(false) }, label = { Text("Claro") }, leadingIcon = { Icon(Icons.Default.LightMode, null) })
                        FilterChip(selected = dark, onClick = { onThemeChange(true) }, label = { Text("Escuro") }, leadingIcon = { Icon(Icons.Default.DarkMode, null) })
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Backup, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Backup e restauração", fontWeight = FontWeight.SemiBold)
                            Text("Seus dados ficam no dispositivo. Exporte uma cópia para guardar em segurança.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.FileUpload, null); Spacer(Modifier.width(8.dp)); Text("Exportar backup JSON")
                    }
                    Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Restaurar backup")
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Subly", fontWeight = FontWeight.Bold)
                    Text("Gerenciador de assinaturas local e de código aberto.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Sem conta, anúncios ou sincronização obrigatória.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun HistoryScreen(payments: List<Payment>, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 20.dp)) {
        item { Text("Histórico de pagamentos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (payments.isEmpty()) item { Text("Os pagamentos registrados aparecerão aqui.") }
        items(payments, key = { it.id }) { payment ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(payment.subscriptionName, fontWeight = FontWeight.SemiBold)
                        Text(dateLabel(payment.paidAt), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(money(payment.amount, payment.currency), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionEditor(initial: Subscription?, onDismiss: () -> Unit, onSave: (Subscription) -> Unit) {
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
    val editorContext = LocalContext.current
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { editorContext.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            logoUri = uri.toString()
        }
    }
    val datePicker = rememberDatePickerState(initialSelectedDateMillis = date)
    var showDate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nova assinatura" else "Editar assinatura") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome do serviço") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(currency, { currency = it.uppercase().take(3) }, label = { Text("Moeda (ex.: BRL, USD, EUR)") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Categoria") }, singleLine = true)
                Text("Frequência", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(cadence == "MONTHLY", { cadence = "MONTHLY" }, label = { Text("Mensal") })
                    FilterChip(cadence == "YEARLY", { cadence = "YEARLY" }, label = { Text("Anual") })
                    FilterChip(cadence == "CUSTOM", { cadence = "CUSTOM" }, label = { Text("Personalizada") })
                }
                if (cadence == "CUSTOM") OutlinedTextField(customDays, { customDays = it.filter(Char::isDigit) }, label = { Text("Intervalo em dias") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) { Text("Próxima cobrança: ${dateLabel(date)}") }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (logoUri != null) {
                        Image(
                            painter = rememberAsyncImagePainter(Uri.parse(logoUri)),
                            contentDescription = "Logo do serviço",
                            modifier = Modifier.size(44.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    OutlinedButton(onClick = { logoPicker.launch(arrayOf("image/*")) }) {
                        Icon(Icons.Default.Image, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (logoUri == null) "Escolher logo" else "Trocar logo")
                    }
                    if (logoUri != null) TextButton(onClick = { logoUri = null }) { Text("Remover") }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Observações (opcional)") }, minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(active, { active = it })
                    Text("Assinatura ativa")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = amount.replace(",", ".").toDoubleOrNull()
                if (name.isBlank() || parsed == null || parsed < 0 || currency.length != 3) {
                    error = "Informe nome, valor válido e moeda com 3 letras."
                } else {
                    onSave(Subscription(
                        id = initial?.id ?: 0, name = name.trim(), amount = parsed, currency = currency,
                        cadence = cadence, customDays = customDays.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                        nextBillingDate = date, category = category.ifBlank { "Outros" }, notes = notes, logoUri = logoUri, active = active
                    ))
                }
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
    if (showDate) {
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = { datePicker.selectedDateMillis?.let { date = it }; showDate = false }) { Text("Confirmar") }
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

private fun dateLabel(time: Long): String = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(time))
private fun cadenceLabel(item: Subscription): String = when (item.cadence) {
    "YEARLY" -> "Anual"
    "CUSTOM" -> "A cada ${item.customDays} dias"
    else -> "Mensal"
}
