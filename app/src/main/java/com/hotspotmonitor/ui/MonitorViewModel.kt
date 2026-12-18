package com.hotspotmonitor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hotspotmonitor.data.DeviceEntity
import com.hotspotmonitor.data.EventEntity
import com.hotspotmonitor.data.LiveState
import com.hotspotmonitor.data.MonitorRepository
import com.hotspotmonitor.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DeviceFilter { ALL, ONLINE, UNNAMED }

data class UiState(
    val devices: List<DeviceEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
    val onlineMacs: Set<String> = emptySet(),
    val shizukuConnected: Boolean = false,
    val query: String = "",
    val filter: DeviceFilter = DeviceFilter.ALL,
    val pollIntervalSec: Long = 10,
)

/** لا تستطلع هنا. تقرأ الحالة من الخدمة ومن قاعدة البيانات. */
class MonitorViewModel(private val repo: MonitorRepository) : ViewModel() {

    private val _state = MutableStateFlow(UiState(pollIntervalSec = Prefs.intervalSec()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { repo.devices.collect { d -> _state.update { it.copy(devices = d) } } }
        viewModelScope.launch { repo.events.collect { e -> _state.update { it.copy(events = e) } } }
        viewModelScope.launch { LiveState.onlineMacs.collect { m -> _state.update { it.copy(onlineMacs = m) } } }
        viewModelScope.launch { LiveState.shizukuConnected.collect { s -> _state.update { it.copy(shizukuConnected = s) } } }
    }

    fun setQuery(q: String) = _state.update { it.copy(query = q) }
    fun setFilter(f: DeviceFilter) = _state.update { it.copy(filter = f) }

    fun setInterval(sec: Long) {
        Prefs.setIntervalSec(sec)
        _state.update { it.copy(pollIntervalSec = sec) }
    }

    fun rename(mac: String, name: String) {
        viewModelScope.launch { repo.rename(mac, name) }
    }
}
