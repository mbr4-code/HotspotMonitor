package com.hotspotmonitor.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data object Downloading : UpdateState
    data object Failed : UpdateState
}

@Composable
fun UpdateCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    val current = Updates.currentVersion(ctx)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text("التحديثات", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
            Text("الإصدار الحالي: $current", fontSize = 13.sp)

            when (val s = state) {
                UpdateState.Idle -> OutlinedButton(onClick = {
                    state = UpdateState.Checking
                    scope.launch {
                        val r = Updates.latest()
                        state = when {
                            r == null -> UpdateState.Failed
                            Updates.isNewer(r.version, current) -> UpdateState.Available(r)
                            else -> UpdateState.UpToDate
                        }
                    }
                }) { Text("التحقق من التحديثات") }

                UpdateState.Checking -> Row { CircularProgressIndicator(); Text("  جارٍ الفحص...") }

                UpdateState.UpToDate -> Text("أنت على آخر إصدار.")

                UpdateState.Failed -> Text("تعذّر الفحص. تأكد من الإنترنت ثم حاول مرة أخرى.")

                is UpdateState.Available -> {
                    Text("يتوفر إصدار ${s.release.version}")
                    if (s.release.notes.isNotBlank()) Text(s.release.notes.take(300), fontSize = 12.sp)
                    Button(onClick = {
                        state = UpdateState.Downloading
                        scope.launch {
                            try {
                                val apk = Updates.download(ctx, s.release.apkUrl)
                                Updates.install(ctx, apk)
                                state = UpdateState.Idle
                            } catch (_: Exception) {
                                state = UpdateState.Failed
                            }
                        }
                    }) { Text("تحديث الآن") }
                }

                UpdateState.Downloading -> Row { CircularProgressIndicator(); Text("  جارٍ التنزيل...") }
            }
        }
    }
}
