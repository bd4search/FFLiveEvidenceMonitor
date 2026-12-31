package com.bd4search.ffliveevidencemonitor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class AssistantMessage(val text: String, val fromUser: Boolean)

@Composable
fun AI4FFbdAssistantScreen(
    onTrain: () -> Unit,
    onEnableFloating: () -> Unit,
    onOpenEvidence: () -> Unit,
    onAsk: (String) -> String,
    onSpeak: (String) -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }
    val messageSaver = androidx.compose.runtime.saveable.listSaver<List<AssistantMessage>, Any>(
        save = { messages -> messages.flatMap { listOf(it.text, it.fromUser) } },
        restore = { saved -> saved.chunked(2).map { AssistantMessage(it[0] as String, it[1] as Boolean) } }
    )
    var messages by rememberSaveable(stateSaver = messageSaver) {
        mutableStateOf(listOf(AssistantMessage("আমি AI4FFbd। আপনার অনুমোদিত evidence ও app-এর তথ্য বুঝে সাহায্য করব। কী জানতে চান?", false)))
    }
    val navy = Color(0xFF07131D)
    val panel = Color(0xFF102332)
    val cyan = Color(0xFF00D8F5)
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFF6A00), secondary = cyan, background = navy, surface = panel)) {
        Surface(Modifier.fillMaxSize(), color = navy) {
            Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color(0xFF17394A), modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("AI", color = cyan, fontWeight = FontWeight.Black, fontSize = 20.sp) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("AI4FFbd", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Your Personal AI Game Coach", color = cyan, fontSize = 12.sp)
                    }
                    IconButton(onClick = onEnableFloating) { Text("◉", color = cyan, fontSize = 24.sp) }
                }
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("একটি AI, সহজ অভিজ্ঞতা", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("আপনার অনুমতি অনুযায়ী local evidence বিশ্লেষণ, settings বোঝা ও report তৈরি করতে সাহায্য করব।", color = Color(0xFFB6C7D2), fontSize = 13.sp)
                        Button(onClick = onTrain, modifier = Modifier.fillMaxWidth()) {
                            Text("Train AI")
                        }
                    }
                }
                Text("AI CHAT", color = cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(messages) { message ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                            Surface(color = if (message.fromUser) Color(0xFF17445A) else panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 310.dp)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(message.text, color = Color.White, fontSize = 14.sp)
                                    if (!message.fromUser) {
                                        TextButton(onClick = { onSpeak(message.text) }, contentPadding = PaddingValues(0.dp)) {
                                            Text("শুনুন", color = cyan, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("AI-কে কিছু জিজ্ঞেস করুন…") }, maxLines = 3)
                    Button(onClick = {
                        val question = input.trim()
                        if (question.isNotEmpty()) {
                            messages = (messages + AssistantMessage(question, true)).takeLast(80)
                            val answer = runCatching { onAsk(question) }
                                .getOrElse { "এই প্রশ্নটি বিশ্লেষণ করা যায়নি। পরে আবার চেষ্টা করুন।" }
                            messages = (messages + AssistantMessage(answer, false)).takeLast(80)
                            input = ""
                        }
                    }, enabled = input.isNotBlank()) { Text("➤") }
                }
                OutlinedButton(onClick = onOpenEvidence, modifier = Modifier.fillMaxWidth()) { Text("Evidence & Reports") }
                Text("Privacy: কোনো screen capture বা microphone কাজ user consent ছাড়া শুরু হয় না।", color = Color(0xFF8FA6B5), fontSize = 11.sp)
            }
        }
    }
}
