package com.example.voicetorch

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private var statusState = mutableStateOf("اضغط تفعيل لبدء الاستماع (يتطلب إنترنت)")
    private var activeState = mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.CAMERA] == true &&
            grants[Manifest.permission.RECORD_AUDIO] == true
        if (ok) startVoiceService() else statusState.value = "يلزم منح صلاحية الكاميرا والميكروفون"
    }

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.getStringExtra(TorchVoiceService.EXTRA_STATUS)?.let {
                statusState.value = it
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val filter = IntentFilter(TorchVoiceService.ACTION_STATUS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statusReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(statusReceiver, filter)
        }

        setContent {
            val isActive by activeState
            val status by statusState

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0F17))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = "الكشاف الصوتي",
                        color = Color(0xFFF8FAFC),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "قل: «شغل الكشاف» أو «اطفي الكشاف»",
                        color = Color(0xFF94A3B8),
                        fontSize = 15.sp
                    )
                    Surface(
                        color = Color(0xFF151C2C),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = status,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier.padding(16.dp),
                            fontSize = 14.sp
                        )
                    }
                    Button(
                        onClick = { if (isActive) stopVoiceService() else ensurePermissionsAndStart() },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActive) Color(0xFFDC2626) else Color(0xFF2563EB)
                        ),
                        modifier = Modifier.height(56.dp).fillMaxWidth(0.75f)
                    ) {
                        Text(
                            text = if (isActive) "إيقاف الخدمة" else "تفعيل الاستماع",
                            fontSize = 16.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    private fun ensurePermissionsAndStart() {
        val camOk = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micOk = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (camOk && micOk) startVoiceService()
        else permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
    }

    private fun startVoiceService() {
        val intent = Intent(this, TorchVoiceService::class.java)
        ContextCompat.startForegroundService(this, intent)
        activeState.value = true
        statusState.value = "الخدمة تعمل في المقدمة..."
    }

    private fun stopVoiceService() {
        stopService(Intent(this, TorchVoiceService::class.java))
        activeState.value = false
        statusState.value = "تم إيقاف الخدمة وإطفاء الكشاف"
    }

    override fun onDestroy() {
        unregisterReceiver(statusReceiver)
        super.onDestroy()
    }
}
