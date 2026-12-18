package com.hotspotmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotspotmonitor.data.DeviceEntity
import com.hotspotmonitor.data.EventEntity
import com.hotspotmonitor.data.OuiLookup
import com.hotspotmonitor.update.UpdateCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Tab(val label: String) {
    DEVICES("الأجهزة"), HISTORY("السجل"), SETTINGS("الإعدادات")
}

@Composable
fun AppRoot(vm: MonitorViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(Tab.DEVICES) }
    var openedMac by remember { mutableStateOf<String?>(null) }
    val opened = openedMac?.let { m -> state.devices.firstOrNull { it.mac == m } }

    Scaffold(
        bottomBar = {
            if (opened == null) {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = {
                                Box(
                                    Modifier.size(8.dp).background(
                                        if (tab == t) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        CircleShape,
                                    )
                                )
                            },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (opened != null) {
                DeviceDetail(
                    device = opened,
                    online = opened.mac in state.onlineMacs,
                    onBack = { openedMac = null },
                    onRename = { vm.rename(opened.mac, it) },
                )
            } else {
                when (tab) {
                    Tab.DEVICES -> DevicesScreen(state, vm) { openedMac = it }
                    Tab.HISTORY -> HistoryScreen(state.events, state.devices)
                    Tab.SETTINGS -> SettingsScreen(state, vm)
                }
            }
        }
    }
}

// ---------- شاشة الأجهزة ----------

@Composable
private fun DevicesScreen(state: UiState, vm: MonitorViewModel, onOpen: (String) -> Unit) {
    val q = state.query.trim().lowercase()
    val list = state.devices.filter { d ->
        val matchesFilter = when (state.filter) {
            DeviceFilter.ALL -> true
            DeviceFilter.ONLINE -> d.mac in state.onlineMacs
            DeviceFilter.UNNAMED -> d.customName.isBlank()
        }
        val matchesQuery = q.isEmpty() ||
            listOf(label(d), d.vendor, d.lastIp, d.mac).any { it.lowercase().contains(q) }
        matchesFilter && matchesQuery
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                Text("المراقب", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    if (state.shizukuConnected) "متصل بـ Shizuku" else "Shizuku غير متصل",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.shizukuConnected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("متصل الآن", state.onlineMacs.size.toString(), Modifier.weight(1f))
                StatCard("إجمالي الأجهزة", state.devices.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::setQuery,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث بالاسم أو IP أو MAC") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.filter == DeviceFilter.ALL,
                    onClick = { vm.setFilter(DeviceFilter.ALL) },
                    label = { Text("الكل") },
                )
                FilterChip(
                    selected = state.filter == DeviceFilter.ONLINE,
                    onClick = { vm.setFilter(DeviceFilter.ONLINE) },
                    label = { Text("متصل الآن") },
                )
                FilterChip(
                    selected = state.filter == DeviceFilter.UNNAMED,
                    onClick = { vm.setFilter(DeviceFilter.UNNAMED) },
                    label = { Text("غير مسمّى") },
                )
            }
        }
        if (list.isEmpty()) {
            item {
                Text(
                    if (state.devices.isEmpty()) "لا توجد أجهزة بعد. ستظهر هنا عند اتصالها بالهوتسبوت."
                    else "لا توجد أجهزة تطابق البحث أو الفلتر.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(label(d), online)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    label(d),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    d.lastIp,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (online) "متصل الآن" else "آخر ظهور ${fmtTime(d.lastSeen)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (online) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Avatar(name: String, online: Boolean) {
    Box(
        Modifier
            .size(44.dp)
            .background(
                if (online) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

// ---------- شاشة التفاصيل ----------

@Composable
private fun DeviceDetail(
    device: DeviceEntity,
    online: Boolean,
    onBack: () -> Unit,
    onRename: (String) -> Unit,
) {
    var name by remember(device.mac) { mutableStateOf(device.customName) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TextButton(onClick = onBack) { Text("رجوع") } }
        item {
            SectionCard {
                Text(label(device), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    if (online) "متصل الآن" else "آخر ظهور ${fmtTime(device.lastSeen)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (online) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("اسم مخصص") },
                    )
                    Button(onClick = { onRename(name.trim()) }) { Text("حفظ") }
                }
            }
        }
        item {
            SectionCard {
                InfoLine("عنوان IP", device.lastIp)
                InfoLine("عنوان MAC", device.mac)
                InfoLine("الشركة المصنّعة", OuiLookup.vendorFor(device.mac))
                InfoLine("نوع العنوان", if (OuiLookup.isRandomized(device.mac)) "عشوائي (خصوصية)" else "ثابت")
                InfoLine("أول ظهور", fmtDate(device.firstSeen))
            }
        }
        item {
            SectionCard {
                Text("إجراءات التحكم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                LockedAction("قطع الاتصال مؤقتاً")
                LockedAction("حجب الجهاز دائماً")
                LockedAction("تحديد السرعة")
                LockedAction("سقف الاستهلاك")
            }
        }
    }
}

// ---------- شاشة السجل ----------

@Composable
private fun HistoryScreen(events: List<EventEntity>, devices: List<DeviceEntity>) {
    val names = devices.associate { it.mac to label(it) }
    if (events.isEmpty()) {
        Text("لا توجد أحداث بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(events, key = { it.id }) { e ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val connected = e.type == "CONNECTED"
                    Box(
                        Modifier.size(8.dp).background(
                            if (connected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            CircleShape,
                        )
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "${names[e.mac] ?: e.mac} ${if (connected) "اتصل" else "انفصل"}",
                        modifier = Modifier.weight(1f),
                    )
                    Text(fmtTime(e.timestamp), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

// ---------- شاشة الإعدادات ----------

@Composable
private fun SettingsScreen(state: UiState, vm: MonitorViewModel) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("الإعدادات", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        item {
            SectionCard {
                Text("فترة التحديث", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3L to "3 ثوانٍ", 10L to "10 ثوانٍ", 60L to "دقيقة").forEach { (sec, text) ->
                        FilterChip(
                            selected = state.pollIntervalSec == sec,
                            onClick = { vm.setInterval(sec) },
                            label = { Text(text) },
                        )
                    }
                }
            }
        }
        item {
            SectionCard {
                Text("الصلاحيات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                InfoLine("Shizuku", if (state.shizukuConnected) "متصل" else "غير متصل")
                InfoLine("صلاحية su", "غير متاح")
                InfoLine("جدول الاتصالات", "مغلق، يُفعَّل بالروت")
            }
        }
        item { UpdateCard() }
    }
}

// ---------- مكوّنات مشتركة ----------

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LockedAction(label: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text(
            "يتطلب Root",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun label(d: DeviceEntity): String = OuiLookup.label(d.mac, d.customName)

private fun fmtTime(ms: Long): String = SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(ms))

private fun fmtDate(ms: Long): String = SimpleDateFormat("d MMM yyyy HH:mm", Locale.ENGLISH).format(Date(ms))
