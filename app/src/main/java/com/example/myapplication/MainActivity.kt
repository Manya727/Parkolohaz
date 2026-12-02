package com.example.myapplication

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val PREFS_NAME = "parking_prefs"
const val KEY_RATE = "hourly_rate"
const val DEFAULT_RATE = 600

fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

fun formatDateTime(millis: Long): String =
    SimpleDateFormat("yyyy.MM.dd. HH:mm", Locale.getDefault()).format(Date(millis))

fun formatMoney(amount: Int): String =
    String.format(Locale("hu", "HU"), "%,d Ft", amount)

fun formatDuration(millis: Long): String {
    val totalMin = millis / 60000
    return "${totalMin / 60} óra ${totalMin % 60} perc"
}

fun calculateFee(arrival: Long, departure: Long, rate: Int): Int {
    val ms = (departure - arrival).coerceAtLeast(0)
    val hours = ((ms + 3_599_999L) / 3_600_000L).coerceAtLeast(1L)
    return (hours * rate).toInt()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                ParkingApp()
            }
        }
    }
}

@Composable
fun ParkingApp() {
    val context = LocalContext.current
    val db = remember { ParkingDbHelper(context) }
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    val active = remember { mutableStateListOf<ParkingRecord>() }
    val history = remember { mutableStateListOf<ParkingRecord>() }
    var rate by remember { mutableIntStateOf(prefs.getInt(KEY_RATE, DEFAULT_RATE)) }
    var tab by remember { mutableIntStateOf(0) }

    fun refresh() {
        active.clear(); active.addAll(db.getActive())
        history.clear(); history.addAll(db.getHistory())
    }

    LaunchedEffect(Unit) { refresh() }

    val tabs = listOf("Parkoló", "Előzmények", "Beállítások")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Text(
            "Parkolóház",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.CenterHorizontally)
        )
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { i, title ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
            }
        }
        when (tab) {
            0 -> ParkingScreen(
                active = active,
                onArrive = { plate ->
                    val p = plate.trim().uppercase()
                    when {
                        p.isEmpty() -> "A rendszám megadása kötelező!"
                        db.isPlateParked(p) -> "Ez a rendszám már parkol a házban!"
                        else -> {
                            db.insertArrival(p, System.currentTimeMillis())
                            refresh()
                            null
                        }
                    }
                },
                onDepart = { car ->
                    val now = System.currentTimeMillis()
                    val currentRate = prefs.getInt(KEY_RATE, DEFAULT_RATE)
                    val fee = calculateFee(car.arrivalTime, now, currentRate)
                    if (db.setDeparture(car.id, now, fee)) {
                        refresh()
                        context.startActivity(
                            Intent(context, ReceiptActivity::class.java).apply {
                                putExtra("plate", car.plate)
                                putExtra("arrival", car.arrivalTime)
                                putExtra("departure", now)
                                putExtra("fee", fee)
                            }
                        )
                    }
                }
            )
            1 -> HistoryScreen(
                history = history,
                onDelete = { rec ->
                    db.deleteHistory(rec.id)
                    refresh()
                }
            )
            else -> SettingsScreen(
                currentRate = rate,
                onSave = { newRate ->
                    prefs.edit().putInt(KEY_RATE, newRate).apply()
                    rate = newRate
                }
            )
        }
    }
}

@Composable
fun ParkingScreen(
    active: List<ParkingRecord>,
    onArrive: (String) -> String?,
    onDepart: (ParkingRecord) -> Unit
) {
    var plate by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Jelenleg parkoló autók", style = MaterialTheme.typography.labelLarge)
                    Text(
                        active.size.toString(),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = plate,
                onValueChange = { plate = it; error = null },
                label = { Text("Rendszám") },
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = {
                    val result = onArrive(plate)
                    error = result
                    if (result == null) plate = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Behajtás") }
        }
        item { HorizontalDivider() }
        if (active.isEmpty()) {
            item {
                Text(
                    "Nincs parkoló autó.",
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            items(active, key = { it.id }) { car ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                car.plate,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Érkezés: ${formatTime(car.arrivalTime)}")
                        }
                        Button(onClick = { onDepart(car) }) { Text("Távozás") }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<ParkingRecord>,
    onDelete: (ParkingRecord) -> Unit
) {
    var toDelete by remember { mutableStateOf<ParkingRecord?>(null) }

    if (history.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Még nincs távozott autó.")
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(history, key = { it.id }) { rec ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                rec.plate,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Érkezés: ${formatDateTime(rec.arrivalTime)}")
                            Text("Távozás: ${rec.departureTime?.let { formatDateTime(it) } ?: "-"}")
                            Text(
                                "Fizetett: ${rec.fee?.let { formatMoney(it) } ?: "-"}",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(onClick = { toDelete = rec }) { Text("Törlés") }
                    }
                }
            }
        }
    }

    toDelete?.let { rec ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Előzmény törlése") },
            text = { Text("Biztosan törlöd a(z) ${rec.plate} rekordját?") },
            confirmButton = {
                TextButton(onClick = { onDelete(rec); toDelete = null }) { Text("Törlés") }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Mégse") }
            }
        )
    }
}

@Composable
fun SettingsScreen(currentRate: Int, onSave: (Int) -> Unit) {
    var input by remember { mutableStateOf(currentRate.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Jelenlegi óradíj: ${formatMoney(currentRate)}", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = input,
            onValueChange = { input = it; error = null; saved = false },
            label = { Text("Óradíj (Ft)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                val v = input.trim().toIntOrNull()
                if (v == null || v <= 0) {
                    error = "Csak pozitív egész szám adható meg!"
                } else {
                    onSave(v)
                    saved = true
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Óradíj mentése") }
        if (saved) Text("Mentve. Az új díj a következő távozástól érvényes.")
    }
}