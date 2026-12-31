package com.bd4search.ffliveevidencemonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CoachNavy = Color(0xFF07131D)
private val CoachPanel = Color(0xFF102332)
private val CoachOrange = Color(0xFFFF6A00)
private val CoachCyan = Color(0xFF00D8F5)
private val CoachWhite = Color(0xFFF4F7FA)
private val CoachMuted = Color(0xFF9CB0BF)

@Composable
fun AI4FFbdHomeScreen(
    sessionActive: Boolean,
    evidenceCount: Int,
    deviceLabel: String,
    captureStatus: String,
    revision: Int,
    onToggleSession: () -> Unit,
    onStartCapture: () -> Unit,
    onCaptureDiagnostics: () -> Unit,
    onCheckpoint: () -> Unit,
    onProfiles: () -> Unit,
    onCreateProfile: () -> Unit,
    onScanScreenshots: () -> Unit,
    onAnnotateHud: () -> Unit,
    onImportProfile: () -> Unit,
    onCompareProfiles: () -> Unit,
    onCoach: () -> Unit,
    onHistory: () -> Unit,
    onCompareSessions: () -> Unit,
    onUpdates: () -> Unit
) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = CoachOrange,
        secondary = CoachCyan,
        background = CoachNavy,
        surface = CoachPanel,
        onPrimary = Color.White,
        onBackground = CoachWhite,
        onSurface = CoachWhite
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = CoachNavy) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(18.dp), color = CoachPanel) {
                        Text("AI4", color = CoachOrange, fontSize = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI4FFbd", color = CoachWhite, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Your Personal AI Game Coach", color = CoachCyan, fontSize = 12.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = CoachPanel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("COACH DASHBOARD", color = CoachCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Train with evidence. Improve with insight.", color = CoachWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Read-only coaching • Local evidence • No gameplay automation", color = CoachMuted, fontSize = 12.sp)
                        Text("Device: $deviceLabel", color = CoachMuted, fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusTile("SESSION", if (sessionActive) "ACTIVE" else "IDLE", if (sessionActive) CoachCyan else CoachMuted, Modifier.weight(1f))
                    StatusTile("EVIDENCE", evidenceCount.toString(), CoachOrange, Modifier.weight(1f))
                }
                Card(colors = CardDefaults.cardColors(containerColor = CoachPanel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("TRAINING SESSION", color = CoachCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(if (sessionActive) "Your local session is running." else "Start a session before capturing diagnostics or screen evidence.", color = CoachMuted, fontSize = 13.sp)
                        Button(onClick = onToggleSession, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = if (sessionActive) Color(0xFF9B3C2C) else CoachOrange)) {
                            Text(if (sessionActive) "Stop session" else "Start training session", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onCaptureDiagnostics, enabled = sessionActive, modifier = Modifier.fillMaxWidth()) { Text("Capture device diagnostics") }
                        OutlinedButton(onClick = onCheckpoint, enabled = sessionActive, modifier = Modifier.fillMaxWidth()) { Text("Add manual evidence checkpoint") }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = CoachPanel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("CONSENT-BASED SCREEN CAPTURE", color = CoachCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Android will show its own screen-sharing permission. Capture stays on this device and runs with a visible foreground notification. You can stop it from that notification.", color = CoachMuted, fontSize = 12.sp)
                        Text(captureStatus, color = CoachWhite, fontSize = 12.sp)
                        Button(onClick = onStartCapture, enabled = sessionActive, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = CoachCyan, contentColor = CoachNavy)) {
                            Text("Review permission & start capture", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("PERSONAL COACH TOOLS", color = CoachCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                ActionCard("AI Coach", "Ask questions and get cautious, evidence-grounded guidance.", onCoach)
                ActionCard("HUD & sensitivity profiles", "Create, import, view and compare values you provide.", onCreateProfile)
                ActionCard("Scan sensitivity screenshot", "Extract OCR candidates on-device; review before using them.", onScanScreenshots)
                ActionCard("Annotate HUD screenshot", "Mark the visible Fire Button area yourself; save normalized geometry locally.", onAnnotateHud)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onProfiles, modifier = Modifier.weight(1f)) { Text("Saved profiles") }
                    OutlinedButton(onClick = onImportProfile, modifier = Modifier.weight(1f)) { Text("Import JSON") }
                }
                OutlinedButton(onClick = onCompareProfiles, modifier = Modifier.fillMaxWidth()) { Text("Compare profiles") }
                Text("LOCAL SESSION LIBRARY", color = CoachCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onHistory, modifier = Modifier.weight(1f)) { Text("Session history") }
                    OutlinedButton(onClick = onCompareSessions, modifier = Modifier.weight(1f)) { Text("Compare sessions") }
                }
                OutlinedButton(onClick = onUpdates, modifier = Modifier.fillMaxWidth()) { Text("Check for app updates") }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF18202A)), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("PRIVACY & LIMITATIONS", color = CoachOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text("AI4FFbd does not read game memory, inject touches or control gameplay. Screen pixels cannot confirm server-side hit registration or hidden game state. Vision analysis is not enabled in this Phase 1 build.", color = CoachMuted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION")
    revision
}

@Composable
private fun StatusTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = CoachPanel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = CoachMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(value, color = accent, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ActionCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = CoachPanel), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = CoachWhite, fontWeight = FontWeight.Bold)
                Text(subtitle, color = CoachMuted, fontSize = 12.sp)
            }
            Text("OPEN  ›", color = CoachOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
