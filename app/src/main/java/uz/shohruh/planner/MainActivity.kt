package uz.shohruh.planner

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.shohruh.planner.ui.*
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PlannerTheme { AppRoot() } }
    }
}

fun today(): String = LocalDate.now().toString()
fun Context.dao() = AppDb.get(this).dao()

fun lastSevenDays(): List<String> =
    (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()).toString() }

fun chartData(days: List<String>, totals: List<DayTotal>): List<Pair<String, Long>> {
    val map = totals.associate { it.day to it.total }
    return days.map { it.substring(5) to (map[it] ?: 0L) }
}

@Composable
fun AppRoot() {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Reja" to "📋", "Xarajat" to "💰", "Limit" to "📱", "Xotira" to "🧠")
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { Header() },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(icon) },
                        label = { Text(name) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> PlanScreen()
                1 -> MoneyScreen()
                2 -> LimitScreen()
                else -> NotesScreen()
            }
        }
    }
}

@Composable
fun Header() {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLogo(44.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Shohruh Planner", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    today(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun StatBox(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = color)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun BarChart(values: List<Pair<String, Long>>, color: Color) {
    val max = (values.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    Row(
        Modifier.fillMaxWidth().height(160.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        values.forEach { (label, v) ->
            val frac = (v.toFloat() / max).coerceIn(0.03f, 1f)
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.6f)
                            .fillMaxHeight(frac)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(color)
                    )
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PlanScreen() {
    val dao = LocalContext.current.dao()
    val scope = rememberCoroutineScope()
    val day = today()
    val days = remember { lastSevenDays() }
    val tasks by dao.tasks(day).collectAsState(initial = emptyList())
    val weekTotals by dao.taskTotals(days.first()).collectAsState(initial = emptyList())
    var text by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf("") }

    val planned = tasks.sumOf { it.plan }
    val actual = tasks.sumOf { it.actual }
    val doneCount = tasks.count { it.done }
    val ratio = if (planned > 0) (actual.toFloat() / planned).coerceIn(0f, 1f) else 0f

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Yangi vazifa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Vazifa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = plan,
                    onValueChange = { plan = it.filter(Char::isDigit) },
                    label = { Text("Reja (daqiqa)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (text.isNotBlank()) scope.launch {
                            dao.addTask(TaskEntity(day = day, text = text.trim(), plan = plan.toIntOrNull() ?: 0))
                            text = ""
                            plan = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Qo'shish") }
            }
        }

        item {
            SectionCard {
                Text("Bugungi natija", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("Bajarildi", "$doneCount/${tasks.size}", Teal, Modifier.weight(1f))
                    StatBox("Vaqt", "$actual / $planned daq", Indigo, Modifier.weight(1f))
                }
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = Teal,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }

        item {
            SectionCard {
                Text("Oxirgi 7 kun: qilgan vaqtim (daq)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                BarChart(chartData(days, weekTotals), Indigo)
            }
        }

        items(tasks, key = { it.id }) { t ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (t.done) MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = t.done,
                        onCheckedChange = { checked -> scope.launch { dao.updateTask(t.copy(done = checked)) } }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            t.text,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (t.done) TextDecoration.LineThrough else null
                        )
                        Text(
                            "reja ${t.plan} daq · qildim ${t.actual} daq",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { scope.launch { dao.updateTask(t.copy(actual = t.actual + 15)) } }) {
                        Text("+15")
                    }
                    TextButton(onClick = { scope.launch { dao.deleteTask(t) } }) {
                        Text("✕", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun MoneyScreen() {
    val ctx = LocalContext.current
    val dao = ctx.dao()
    val scope = rememberCoroutineScope()
    val day = today()
    val days = remember { lastSevenDays() }
    val expenses by dao.expenses(day).collectAsState(initial = emptyList())
    val budget by dao.setting("budget").collectAsState(initial = null)
    val weekTotals by dao.expenseTotals(days.first()).collectAsState(initial = emptyList())
    var amount by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("Oziq-ovqat") }
    var note by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("") }

    val total = expenses.sumOf { it.amount }
    val limit = budget?.toLongOrNull() ?: 0L
    val over = limit > 0 && total > limit
    val ratio = if (limit > 0) (total.toFloat() / limit).coerceIn(0f, 1f) else 0f

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Kunlik byudjet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter(Char::isDigit) },
                        label = { Text("Limit (so'm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        scope.launch { dao.putSetting(SettingEntity("budget", budgetText)) }
                        budgetText = ""
                    }) { Text("Saqlash") }
                }
                Text(
                    "Bugun: $total so'm" + if (limit > 0) " / $limit so'm" else "",
                    style = MaterialTheme.typography.bodyMedium
                )
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                if (over) {
                    Text("Limit oshdi!", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            SectionCard {
                Text("Xarajat qo'shish", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter(Char::isDigit) },
                    label = { Text("Summa (so'm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cat,
                    onValueChange = { cat = it },
                    label = { Text("Kategoriya") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Izoh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val a = amount.toLongOrNull() ?: 0L
                        if (a > 0) scope.launch {
                            dao.addExpense(
                                ExpenseEntity(day = day, amount = a, category = cat.ifBlank { "Boshqa" }, note = note.trim())
                            )
                            amount = ""
                            note = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Qo'shish") }
            }
        }

        item {
            SectionCard {
                Text("Oxirgi 7 kun xarajati", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                BarChart(chartData(days, weekTotals), MaterialTheme.colorScheme.tertiary)
            }
        }

        items(expenses, key = { it.id }) { e ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${e.amount} so'm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            e.category + if (e.note.isNotBlank()) " · ${e.note}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { scope.launch { dao.deleteExpense(e) } }) {
                        Text("✕", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LimitScreen() {
    val ctx = LocalContext.current
    val dao = ctx.dao()
    val scope = rememberCoroutineScope()
    val limits by dao.limits().collectAsState(initial = emptyList())
    val limitMap = limits.associate { it.pkg to it.minutes }
    var refresh by remember { mutableIntStateOf(0) }
    val usage = remember(refresh) { Usage.todayMinutes(ctx) }
    val apps = remember { Usage.launchableApps(ctx) }
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var minutesText by remember { mutableStateOf("") }

    val hasUsage = Usage.hasUsageAccess(ctx)
    val hasBlocker = Usage.blockerEnabled(ctx)
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Ruxsatlar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (!hasUsage) {
                    Button(
                        onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(flags)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("1. Usage Access ruxsatini berish") }
                }
                if (!hasBlocker) {
                    Button(
                        onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(flags)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("2. Bloklashni yoqish") }
                }
                if (hasUsage && hasBlocker) {
                    Text("Hammasi tayyor ✅", color = Teal, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Bugungi ilovalar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { refresh += 1 }) { Text("Yangilash") }
            }
        }

        items(apps, key = { it.first }) { (pkg, label) ->
            val used = usage[pkg] ?: 0L
            val lim = limitMap[pkg]
            val over = lim != null && used >= lim
            val ratio = if (lim != null && lim > 0) (used.toFloat() / lim).coerceIn(0f, 1f) else 0f

            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            editing = pkg to label
                            minutesText = lim?.toString() ?: ""
                        }) { Text("Limit") }
                    }
                    Text(
                        "$used daq" + if (lim != null) " / $lim daq" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lim != null) {
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = if (over) MaterialTheme.colorScheme.error else Indigo,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }

    editing?.let { (pkg, label) ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter(Char::isDigit) },
                    label = { Text("Kunlik limit (daqiqa, 0 = o'chirish)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = minutesText.toIntOrNull() ?: 0
                    scope.launch {
                        if (m > 0) dao.setLimit(LimitEntity(pkg, m)) else dao.removeLimit(pkg)
                    }
                    editing = null
                }) { Text("Saqlash") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Bekor") } }
        )
    }
}

@Composable
fun NotesScreen() {
    val dao = LocalContext.current.dao()
    val scope = rememberCoroutineScope()
    val notes by dao.notes().collectAsState(initial = emptyList())
    var text by remember { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard {
                Text("Eslatma / xotira", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Nimani eslab qolay?") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (text.isNotBlank()) scope.launch {
                            dao.addNote(NoteEntity(day = today(), text = text.trim()))
                            text = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Saqlash") }
            }
        }

        items(notes, key = { it.id }) { n ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(n.text, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            n.day,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { scope.launch { dao.deleteNote(n) } }) {
                        Text("✕", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
