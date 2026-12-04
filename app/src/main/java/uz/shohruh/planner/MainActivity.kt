package uz.shohruh.planner

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AppRoot() } }
    }
}

fun today(): String = LocalDate.now().toString()
fun Context.dao() = AppDb.get(this).dao()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    var tab by remember { mutableIntStateOf(0) }
    val names = listOf("Reja", "Xarajat", "Limit", "Xotira")
    Scaffold(
        bottomBar = {
            NavigationBar {
                names.forEachIndexed { i, n ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text("${i + 1}") },
                        label = { Text(n) }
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
fun PlanScreen() {
    val dao = LocalContext.current.dao()
    val scope = rememberCoroutineScope()
    val day = today()
    val tasks by dao.tasks(day).collectAsState(initial = emptyList())
    var text by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Bugungi reja", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(text, { text = it }, label = { Text("Vazifa") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(plan, { plan = it.filter(Char::isDigit) }, label = { Text("Reja (daqiqa)") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            if (text.isNotBlank()) scope.launch {
                dao.addTask(TaskEntity(day = day, text = text.trim(), plan = plan.toIntOrNull() ?: 0))
                text = ""; plan = ""
            }
        }) { Text("Qo'shish") }

        Spacer(Modifier.height(8.dp))
        val planned = tasks.sumOf { it.plan }
        val actual = tasks.sumOf { it.actual }
        Text("${tasks.count { it.done }}/${tasks.size} bajarildi · $actual / $planned daq")

        LazyColumn {
            items(tasks, key = { it.id }) { t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = t.done, onCheckedChange = { scope.launch { dao.updateTask(t.copy(done = it)) } })
                    Column(Modifier.weight(1f)) {
                        Text(t.text)
                        Text("reja ${t.plan} daq · qildim ${t.actual} daq", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { scope.launch { dao.updateTask(t.copy(actual = t.actual + 15)) } }) { Text("+15") }
                    TextButton(onClick = { scope.launch { dao.deleteTask(t) } }) { Text("✕") }
                }
            }
        }
    }
}

@Composable
fun MoneyScreen() {
    val dao = LocalContext.current.dao()
    val scope = rememberCoroutineScope()
    val day = today()
    val expenses by dao.expenses(day).collectAsState(initial = emptyList())
    val budget by dao.setting("budget").collectAsState(initial = null)
    var amount by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("Oziq-ovqat") }
    var note by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("") }

    val total = expenses.sumOf { it.amount }
    val limit = budget?.toLongOrNull() ?: 0L
    val over = limit > 0 && total > limit

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Kunlik byudjet", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(budgetText, { budgetText = it.filter(Char::isDigit) },
                label = { Text("Limit (so'm)") }, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                scope.launch { dao.putSetting(SettingEntity("budget", budgetText)) }
                budgetText = ""
            }) { Text("Saqlash") }
        }
        Text("Bugun: $total so'm" + if (limit > 0) " / $limit so'm" else "")
        if (over) Text("LIMIT OSHDI!", color = MaterialTheme.colorScheme.error)

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("Summa") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cat, { cat = it }, label = { Text("Kategoriya") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(note, { note = it }, label = { Text("Izoh") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            val a = amount.toLongOrNull() ?: 0L
            if (a > 0) scope.launch {
                dao.addExpense(ExpenseEntity(day = day, amount = a, category = cat.ifBlank { "Boshqa" }, note = note))
                amount = ""; note = ""
            }
        }) { Text("Qo'shish") }

        Spacer(Modifier.height(8.dp))
        LazyColumn {
            items(expenses, key = { it.id }) { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${e.amount} so'm · ${e.category}")
                        if (e.note.isNotBlank()) Text(e.note, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { scope.launch { dao.deleteExpense(e) } }) { Text("✕") }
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

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        if (!hasUsage) Button(onClick = {
            ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(flags))
        }) { Text("1. Usage Access ruxsatini berish") }

        if (!hasBlocker) Button(onClick = {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(flags))
        }) { Text("2. Shohruh Planner bloklashni yoqish") }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ilovalar (bugun / limit)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { refresh += 1 }) { Text("Yangilash") }
        }

        LazyColumn {
            items(apps, key = { it.first }) { (pkg, label) ->
                val used = usage[pkg] ?: 0L
                val lim = limitMap[pkg]
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label)
                        Text(
                            "$used daq" + (if (lim != null) " / $lim daq" else ""),
                            color = if (lim != null && used >= lim) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(onClick = {
                        editing = pkg to label
                        minutesText = lim?.toString() ?: ""
                    }) { Text("Limit") }
                }
            }
        }
    }

    editing?.let { (pkg, label) ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(label) },
            text = {
                OutlinedTextField(minutesText, { minutesText = it.filter(Char::isDigit) },
                    label = { Text("Kunlik limit (daqiqa, 0 = o'chirish)") })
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

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Eslatma / xotira", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(text, { text = it }, label = { Text("Nimani eslab qolay?") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            if (text.isNotBlank()) scope.launch {
                dao.addNote(NoteEntity(day = today(), text = text.trim()))
                text = ""
            }
        }) { Text("Saqlash") }

        Spacer(Modifier.height(8.dp))
        LazyColumn {
            items(notes, key = { it.id }) { n ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(n.text)
                        Text(n.day, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { scope.launch { dao.deleteNote(n) } }) { Text("✕") }
                }
            }
        }
    }
}
