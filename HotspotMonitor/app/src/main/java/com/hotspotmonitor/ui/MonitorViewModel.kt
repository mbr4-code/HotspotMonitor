package com.hotspotmonitor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hotspotmonitor.data.DeviceEntity
import com.hotspotmonitor.data.EventEntity
import com.hotspotmonitor.data.MonitorRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

class MonitorViewModel(
    private val repo: MonitorRepository,
    private val shizukuCheck: () -> Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var pollJob: Job? = null

    init {
        viewModelScope.launch { repo.devices.collect { d -> _state.value = _state.value.copy(devices = d) } }
        viewModelScope.launch { repo.events.collect { e -> _state.value = _state.value.copy(events = e) } }
        startPolling()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                val online = repo.poll().map { it.mac }.toSet()
                _state.value = _state.value.copy(
                    onlineMacs = online,
                    shizukuConnected = shizukuCheck(),
                )
                delay(_state.value.pollIntervalSec * 1000)
            }
        }
    }

    fun setQuery(q: String) { _state.value = _state.value.copy(query = q) }
    fun setFilter(f: DeviceFilter) { _state.value = _state.value.copy(filter = f) }

    fun setInterval(sec: Long) {
        _state.value = _state.value.copy(pollIntervalSec = sec)
        startPolling()
    }

    fun rename(mac: String, name: String) {
        viewModelScope.launch { repo.rename(mac, name) }
    }
}
