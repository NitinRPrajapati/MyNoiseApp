package com.ahmedabad.noisemeter.storage

import android.app.Application
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ahmedabad.noisemeter.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @property measurements null until they have been read. */
data class SavedUiState(
    val measurements: List<SavedMeasurement>? = null,
    val copying: Boolean = false,
    @param:StringRes val message: Int? = null,
)

class SavedViewModel(application: Application) : AndroidViewModel(application) {
    private val store = MeasurementStore(application)
    private val _state = MutableStateFlow(SavedUiState())
    val state: StateFlow<SavedUiState> = _state.asStateFlow()

    /** Call when the screen opens. */
    fun refresh() {
        _state.update { it.copy(message = null) }
        viewModelScope.launch { reload() }
    }

    fun delete(measurement: SavedMeasurement) {
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) { store.delete(measurement) }
            _state.update { it.copy(message = if (deleted) null else R.string.message_delete_failed) }
            reload()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    fun copyToDownloads(measurement: SavedMeasurement) {
        _state.update { it.copy(copying = true, message = null) }
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) {
                getApplication<Application>().copyToDownloads(measurement)
            }
            _state.update {
                it.copy(
                    copying = false,
                    message = if (copied) R.string.message_copied else R.string.message_copy_failed,
                )
            }
        }
    }

    private suspend fun reload() {
        val measurements = withContext(Dispatchers.IO) { store.list() }
        _state.update { it.copy(measurements = measurements) }
    }
}
