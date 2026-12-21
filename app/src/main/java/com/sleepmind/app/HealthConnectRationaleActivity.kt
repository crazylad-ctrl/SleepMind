package com.sleepmind.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sleepmind.ui.theme.SleepMindTheme

class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SleepMindTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("SleepMind & Health Connect Privacy", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "SleepMind reads sleep sessions, heart rate, resting heart rate, SpO2, respiratory rate, steps, and exercise sessions from Health Connect solely to display your personal sleep analytics locally.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            "SleepMind writes only estimated sleep session start/end intervals when no wearable record exists for that night—and never fabricates sleep stages. Your data is encrypted locally with SQLCipher and never sold or uploaded to third-party servers.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Button(onClick = { finish() }) { Text("Close") }
                    }
                }
            }
        }
    }
}
