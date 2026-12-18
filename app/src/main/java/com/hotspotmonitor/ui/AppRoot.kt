package com.hotspotmonitor.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotspotmonitor.data.DeviceEntity
import com.hotspotmonitor.data.EventEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Tab(val label: String) { DEVICES("الأجهزة"), HISTORY("السجل"), SETTINGS("الإعدادات") }

@Composable
fun AppRoot(vm: MonitorViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(Tab.DEVICES) }
    var openedMac by remember { mutableStateOf<String?>(null) }

    Scaffold(
        bottomBar = {
            if (openedMac == null) NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(if (t == Tab.DEVICES) "▦" else if (t == Tab.HISTORY) "◷" else "⚙") },
                        label = { Text(t.label) },
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            val device = openedMac?.let { m -> state.devices.firstOrNull { it.mac == m } }
            when {
                device != null -> DeviceDetail(
                    device = device,
                    online = device.mac in state.onlineMacs,
                    onBack = { openedMac = null },
                    onRename = { vm.rename(device.mac, it) },
                )
                tab == Tab.DEVICES -> DevicesScreen(state, vm, onOpen = { openedMac = it })
                tab == Tab.HISTORY -> HistoryScreen(state.events, state.devices)
                else -> SettingsScreen(state, vm)
            }
        }
    }
}

@Composable
private fun StatusRow(state: UiState) {
    val totalCount = state.onlineMacs.size
    Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        StatCard("متصل الآن", totalCount.toString(), Modifier.weight(1f))
        StatCard(
            "Shizuku",
            if (state.shizukuConnected) "متصل" else "غير متصل",
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun DevicesScreen(state: UiState, vm: MonitorViewModel, onOpen: (String) -> Unit) {
    val q = state.query.trim().lowercase()
    val list = state.devices.filter { d ->
        when (state.filter) {
            DeviceFilter.ALL -> true
            DeviceFilter.ONLINE -> d.mac in state.onlineMacs
            DeviceFilter.UNNAMED -> d.customName.isBlank()
        } && (q.isEmpty() || listOf(d.customName, d.vendor, d.lastIp, d.mac).any { it.lowercase().contains(q) })
    }

    StatusRow(state)
    Spacer8()
    OutlinedTextField(
        value = state.query,
        onValueChange = vm::setQuery,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("ابحث بالاسم أو IP أو MAC") },
        singleLine = true,
    )
    Spacer8()
    Row {
        FilterChip(selected = state.filter == DeviceFilter.ALL, onClick = { vm.setFilter(DeviceFilter.ALL) }, label = { Text("الكل") })
        Spacer8()
        FilterChip(selected = state.filter == DeviceFilter.ONLINE, onClick = { vm.setFilter(DeviceFilter.ONLINE) }, label = { Text("متصل الآن") })
        Spacer8()
        FilterChip(selected = state.filter == DeviceFilter.UNNAMED, onClick = { vm.setFilter(DeviceFilter.UNNAMED) }, label = { Text("غير مسمّى") })
    }
    Spacer8()
    LazyColumn(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.mac }) { d ->
            DeviceCard(d, online = d.mac in state.onlineMacs, onClick = { onOpen(d.mac) })
        }
    }
}

@Composable
private fun DeviceCard(d: DeviceEntity, online: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(if (online) Color(0xFF639922) else Color(0xFF878787), CircleShape))
            Spacer8()
            Column(Modifier.weight(1f)) {
                Text(
                    if (d.customName.isNotBlank()) d.customName else d.vendor,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                )
                Text("${d.lastIp} · ${if (online) "متصل الآن" else "آخر ظهور ${fmtTime(d.lastSeen)}"}", fontSize = 12.sp)
            }
            Text("›")
        }
    }
}

@Composable
private fun DeviceDetail(device: DeviceEntity, online: Boolean, onBack: () -> Unit, onRename: (String) -> Unit) {
    var name by remember(device.mac) { mutableStateOf(device.customName) }
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("‹ رجوع") }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("اسم الجهاز")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text(device.vendor) })
                    Spacer8()
                    Button(onClick = { onRename(name.trim()) }) { Text("حفظ") }
                }
                Spacer8()
                InfoLine("عنوان IP", device.lastIp)
                InfoLine("عنوان MAC", device.mac)
                InfoLine("الشركة المصنّعة", device.vendor)
                InfoLine("الحالة", if (online) "متصل الآن" else "غير متصل")
                InfoLine("الاستهلاك الإجمالي", "يتطلب Root")
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                Text("إجراءات التحكم", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                LockedAction("قطع الاتصال مؤقتاً")
                LockedAction("حجب الجهاز دائماً")
                LockedAction("تحديد السرعة")
                LockedAction("سقف الاستهلاك")
            }
        }
    }
}

@Composable
private fun LockedAction(label: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f))
        Text("يتطلب Root", fontSize = 12.sp)
    }
}

@Composable
private fun HistoryScreen(events: List<EventEntity>, devices: List<DeviceEntity>) {
    val names = devices.associate { it.mac to (it.customName.ifBlank { it.vendor }) }
    LazyColumn {
        items(events, key = { it.id }) { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                val label = if (e.type == "CONNECTED") "اتصل" else "انفصل"
                Text("${names[e.mac] ?: e.mac}: $label", Modifier.weight(1f))
                Text(fmtTime(e.timestamp), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SettingsScreen(state: UiState, vm: MonitorViewModel) {
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
        UpdateCard()
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("فترة التحديث", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                Row {
                    listOf(3L to "٣ ثوانٍ", 10L to "١٠ ثوانٍ", 60L to "دقيقة").forEach { (sec, label) ->
                        FilterChip(selected = state.pollIntervalSec == sec, onClick = { vm.setInterval(sec) }, label = { Text(label) })
                        Spacer8()
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("حالة الصلاحيات", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                InfoLine("Shizuku", if (state.shizukuConnected) "متصل" else "غير متصل")
                InfoLine("صلاحية su", "غير متاح")
                InfoLine("جدول الاتصالات", "مغلق، يُفعَّل بالروت")
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(title, fontSize = 12.sp)
            Text(value, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Text(value, fontSize = 13.sp)
    }
}

@Composable
private fun Spacer8() = androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))

private fun fmtTime(ms: Long): String =
    SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(ms))
