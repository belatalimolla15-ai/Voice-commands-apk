package com.example.aiphoneassistant

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var commandCallback: ((String) -> Unit)? = null
    private var screenStatusCallback: ((Boolean, String) -> Unit)? = null

    private val audioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startSpeechInput()
        else Toast.makeText(this, "Microphone permission zaroori hai.", Toast.LENGTH_LONG).show()
    }

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            screenStatusCallback?.invoke(true, "Screen Capture Ready (Consent Granted)")
            Toast.makeText(this, "Screen permission mil gayi!", Toast.LENGTH_SHORT).show()
        } else {
            screenStatusCallback?.invoke(false, "Permission Cancelled")
        }
    }

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                commandCallback?.invoke(spoken)
                handleVoiceCommand(spoken)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var command by remember { mutableStateOf("No command yet") }
            var status by remember { mutableStateOf("Not connected") }
            var isSharing by remember { mutableStateOf(false) }

            MaterialTheme {
                Column(
                    modifier = Modifier.fillMaxSize().background(Color(0xFF101827)).padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Spacer(Modifier.height(18.dp))
                    Text("AI Phone Assistant", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("Your phone, assisted by AI", color = Color(0xFFB8C4D9))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        backgroundColor = Color(0xFF202D43),
                        elevation = 0.dp
                    ) {
                        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("SCREEN SESSION", color = Color(0xFFB8C4D9), fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(status, color = if (isSharing) Color(0xFF00CDAC) else Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(14.dp))
                            Button(
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = if (isSharing) Color(0xFFE53935) else Color(0xFF00CDAC),
                                    contentColor = Color.Black
                                ),
                                onClick = {
                                    if (!isSharing) {
                                        screenStatusCallback = { active, text ->
                                            isSharing = active
                                            status = text
                                        }
                                        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                                    } else {
                                        isSharing = false
                                        status = "Session Stopped"
                                    }
                                }
                            ) {
                                Text(if (isSharing) "Stop Screen Session" else "Start Screen Sharing", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        backgroundColor = Color(0xFF202D43),
                        elevation = 0.dp
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text("VOICE COMMAND", color = Color(0xFFB8C4D9), fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(command, color = Color.White, fontSize = 17.sp)
                            Spacer(Modifier.height(14.dp))
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF536DFE), contentColor = Color.White),
                                onClick = {
                                    commandCallback = { command = it }
                                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                        audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        startSpeechInput()
                                    }
                                }
                            ) { Text("🎙  Speak a command") }
                        }
                    }

                    Text(
                        "Try saying: 'Open YouTube', 'Open WhatsApp', or 'Open Chrome'.",
                        color = Color(0xFFB8C4D9), fontSize = 12.sp
                    )
                    Spacer(Modifier.weight(1f))
                    Text("Modified Build • v1.1", color = Color(0xFF7F8DA8), fontSize = 12.sp)
                }
            }
        }
    }

    private fun handleVoiceCommand(spokenText: String) {
        val lower = spokenText.lowercase(Locale.getDefault())
        if (lower.startsWith("open ")) {
            val appName = lower.removePrefix("open ").trim()
            val pm = packageManager
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            val target = apps.firstOrNull {
                pm.getApplicationLabel(it).toString().lowercase(Locale.getDefault()).contains(appName)
            }
            if (target != null) {
                val launchIntent = pm.getLaunchIntentForPackage(target.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                    return
                }
            }
            Toast.makeText(this, "App '$appName' nahi mila", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startSpeechInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Boliye: Open YouTube...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Speech recognition device par available nahi hai.", Toast.LENGTH_LONG).show()
        }
    }
}
