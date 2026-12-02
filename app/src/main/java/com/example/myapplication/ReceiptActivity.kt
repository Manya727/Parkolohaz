package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class ReceiptActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val plate = intent.getStringExtra("plate") ?: "-"
        val arrival = intent.getLongExtra("arrival", 0L)
        val departure = intent.getLongExtra("departure", 0L)
        val fee = intent.getIntExtra("fee", 0)

        setContent {
            MaterialTheme {
                ReceiptScreen(
                    plate = plate,
                    arrival = arrival,
                    departure = departure,
                    fee = fee,
                    onBack = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun ReceiptScreen(
    plate: String,
    arrival: Long,
    departure: Long,
    fee: Int,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Fizetési bizonylat",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReceiptRow("Rendszám", plate)
                ReceiptRow("Érkezés", formatDateTime(arrival))
                ReceiptRow("Távozás", formatDateTime(departure))
                ReceiptRow("Parkolási idő", formatDuration(departure - arrival))
                HorizontalDivider()
                ReceiptRow("Fizetendő összeg", formatMoney(fee), bold = true)
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Vissza a parkolóhoz")
        }
    }
}

@Composable
fun ReceiptRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}