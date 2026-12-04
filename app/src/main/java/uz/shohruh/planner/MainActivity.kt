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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
fun lastSevenDays(): List<String> = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()).toString() }
fun money(n: Long): String = "%,d".format(n).replace(',', ' ')

fun chartFrom(days: List<String>, totals: List<DayTotal>): List<Pair<String, Long>> =
    days.map { d -> d.substring(5) to (totals.firstOrNull { it.day == d }?.total ?: 0L) }

@Composable
fun AppRoot() {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Reja" to "📋", "Xarajat" to "💰", "Telefon" to "📱", "Grafik" to "📊")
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
                2 -> PhoneScreen()
                else -> ChartsScreen()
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
                Text(today(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
fun StatBox(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = 0.14f)).padding(12.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = color)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun BarChart(items: List<Pair<String, Long>>, color: Color) {
    if (items.isEmpty()) {
        Text("Hali ma'lumot yo'q", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val max = (items.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    Row(Modifier.fillMaxWidth().height(170.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceEvenly) {
        items.forEach { (label, v) ->
            val frac = (v.toFloat() / max).coerceIn(0.03f, 1f)
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (v > 0) money(v) else "", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier.fillMaxWidth(0.6f).fillMaxHeight(frac)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(color)
                    )
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ---------- REJA ----------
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard {
                SectionTitle("Yangi vazifa")
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Vazifa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                SectionTitle("Bugungi natija")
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

        items(tasks, key = { it.id }) { t ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (t.done) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = t.done, onCheckedChange = { checked -> scope.launch { dao.updateTask(t.copy(done = checked)) } })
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
                    TextButton(onClick = { scope.launch { dao.updateTask(t.copy(actual = t.actual + 15)) } }) { Text("+15") }
                    TextButton(onClick = { scope.launch { dao.deleteTask(t) } }) { Text("✕", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

// ---------- XARAJAT ----------
@Composable
fun MoneyScreen() {
    val ctx = LocalContext.current
    val dao = ctx.dao()
    val scope = rememberCoroutineScope()
    val day = today()
    val expenses by dao.expenses(day).collectAsState(initial = emptyList())
    val budget by dao.setting("budget").collectAsState(initial = null)

    var quick by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(CATEGORIES.first().name) }
    var prod by remember { mutableStateOf(PRODUCTS.first().name) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("") }

    val total = expenses.sumOf { it.amount }
    val limit = budget?.toLongOrNull() ?: 0L
    val over = limit > 0 && total > limit
    val ratio = if (limit > 0) (total.toFloat() / limit).coerceIn(0f, 1f) else 0f
    val preview = if (quick.isBlank()) null else parseExpense(quick)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard {
                SectionTitle("Kunlik byudjet")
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
                    "Bugun: ${money(total)} so'm" + if (limit > 0) " / ${money(limit)} so'm" else "",
                    style = MaterialTheme.typography.bodyMedium
                )
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                if (over) Text("Limit oshdi!", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        }

        item {
            SectionCard {
                SectionTitle("Tez yozish")
                Text("Masalan: avtobus 2000  yoki  oziq-ovqat non 30000", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quick,
                        onValueChange = { quick = it },
                        label = { Text("Yozing") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        val p = parseExpense(quick)
                        if (p.amount > 0) scope.launch {
                            dao.addExpense(ExpenseEntity(day = day, amount = p.amount, category = p.category, product = p.product))
                            quick = ""
                        }
                    }) { Text("Qo'shish") }
                }
                if (preview != null && preview.amount > 0) {
                    Text(
                        "→ ${preview.category}" + (if (preview.product.isNotEmpty()) " · ${preview.product}" else "") +
                            " · ${money(preview.amount)} so'm",
                        color = Teal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            SectionCard {
                SectionTitle("Xarajat qo'shish")
                FlowChips {
                    CATEGORIES.forEach { c ->
                        FilterChip(
                            selected = cat == c.name,
                            onClick = { cat = c.name },
                            label = { Text("${c.icon} ${c.name}") }
                        )
                    }
                }
                if (cat == "Oziq-ovqat") {
                    Text("Mahsulot", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowChips {
                        PRODUCTS.forEach { p ->
                            FilterChip(selected = prod == p.name, onClick = { prod = p.name }, label = { Text(p.name) })
                        }
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter(Char::isDigit) },
                    label = { Text("Summa (so'm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Izoh (ixtiyoriy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val a = amount.toLongOrNull() ?: 0L
                        if (a > 0) scope.launch {
                            dao.addExpense(
                                ExpenseEntity(
                                    day = day,
                                    amount = a,
                                    category = cat,
                                    product = if (cat == "Oziq-ovqat") prod else "",
                                    note = note.trim()
                                )
                            )
                            amount = ""
                            note = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Qo'shish") }
            }
        }

        item { SectionTitle("Bugungi xarajatlar (jami: ${money(total)} so'm)") }

        items(expenses, key = { it.id }) { e ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${money(e.amount)} so'm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            listOfNotNull(e.category, e.product.ifBlank { null }, e.note.ifBlank { null }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { scope.launch { dao.deleteExpense(e) } }) { Text("✕", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FlowChips(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

// ---------- TELEFON ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneScreen() {
    val ctx = LocalContext.current
    val dao = ctx.dao()
    val scope = rememberCoroutineScope()
    val limits by dao.limits().collectAsState(initial = emptyList())
    val limitMap = limits.associate { it.pkg to it.minutes }
    var refresh by remember { mutableIntStateOf(0) }
    val usage = remember(refresh) { Usage.todayMinutes(ctx).filterKeys { it != ctx.packageName } }
    val apps = remember { Usage.launchableApps(ctx) }
    val totalToday = usage.values.sum()
    val hasUsage = Usage.hasUsageAccess(ctx)
    val hasBlocker = Usage.blockerEnabled(ctx)
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var minutesText by remember { mutableStateOf("") }
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    val sorted = apps.sortedWith(
        compareByDescending<Pair<String, String>> { usage[it.first] ?: 0L }.thenBy { it.second.lowercase() }
    )

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard {
                SectionTitle("Ruxsatlar")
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
                    ) { Text("2. Limitni yoqish (bloklash)") }
                }
                if (hasUsage && hasBlocker) {
                    Text("Hammasi tayyor ✅", color = Teal, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            SectionCard {
                SectionTitle("Bugun telefonda")
                StatBox(
                    "Jami ekran vaqti",
                    "${totalToday / 60} soat ${totalToday % 60} daq",
                    Indigo,
                    Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Ilovalar")
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { refresh += 1 }) { Text("Yangilash") }
            }
        }

        items(sorted, key = { it.first }) { (pkg, label) ->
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
                        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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

// ---------- GRAFIK ----------
@Composable
fun ChartsScreen() {
    val ctx = LocalContext.current
    val dao = ctx.dao()
    val days = remember { lastSevenDays() }
    val from = days.first()
    val catTotals by dao.categoryTotals(from).collectAsState(initial = emptyList())
    val prodTotals by dao.productTotals(from).collectAsState(initial = emptyList())
    val dayTotals by dao.expenseDayTotals(from).collectAsState(initial = emptyList())
    val taskTotals by dao.taskTotals(from).collectAsState(initial = emptyList())
    var phoneWeek by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }

    LaunchedEffect(Unit) {
        phoneWeek = withContext(Dispatchers.IO) { Usage.dailyMinutes(ctx, days) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard {
                SectionTitle("Kategoriya bo'yicha (7 kun)")
                BarChart(catTotals.map { it.name to it.total }, Indigo)
            }
        }
        item {
            SectionCard {
                SectionTitle("Oziq-ovqat mahsulotlari (7 kun)")
                BarChart(prodTotals.map { it.name to it.total }, Teal)
            }
        }
        item {
            SectionCard {
                SectionTitle("Kunlik xarajat (so'm)")
                BarChart(chartFrom(days, dayTotals), MaterialTheme.colorScheme.tertiary)
            }
        }
        item {
            SectionCard {
                SectionTitle("Kunlik telefon vaqti (daq)")
                BarChart(phoneWeek, Indigo)
            }
        }
        item {
            SectionCard {
                SectionTitle("Qilgan vaqtim (daq)")
                BarChart(chartFrom(days, taskTotals), Teal)
            }
        }
    }
}
