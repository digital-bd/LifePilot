
package com.digitalbd.lifepilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LifePilotHome()
                }
            }
        }
    }
}

@Composable
private fun LifePilotHome() {
    val completed = remember { mutableIntStateOf(0) }
    val totalTasks = 5
    val progress = (completed.intValue.coerceAtMost(totalTasks) * 100) / totalTasks

    val today = SimpleDateFormat(
        "EEEE, dd MMMM yyyy",
        Locale("bn", "BD")
    ).format(Date())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "LifePilot",
            style = MaterialTheme.typography.headlineLarge
        )

        Text(
            text = "Your Life, Your Plan, Your Progress",
            style = MaterialTheme.typography.bodyMedium
        )

        Text(
            text = today,
            style = MaterialTheme.typography.titleMedium
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "আজকের অগ্রগতি",
                    style = MaterialTheme.typography.titleLarge
                )

                Text("মোট কাজ: $totalTasks")
                Text("সম্পন্ন কাজ: ${completed.intValue}")
                Text("বাকি কাজ: ${(totalTasks - completed.intValue).coerceAtLeast(0)}")
                Text("অগ্রগতি: $progress%")

                Button(
                    onClick = {
                        if (completed.intValue < totalTasks) {
                            completed.intValue++
                        }
                    },
                    contentPadding = PaddingValues(
                        horizontal = 18.dp,
                        vertical = 10.dp
                    )
                ) {
                    Text("একটি কাজ সম্পন্ন")
                }
            }
        }

        Text(
            text = "স্বাগতম! ধাপে ধাপে আপনার লক্ষ্য, কাজ ও অভ্যাস গুছিয়ে নিন।",
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
