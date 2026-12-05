package com.zachvlat.instakitty.ui.setup

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zachvlat.instakitty.data.local.SettingsDataStore
import com.zachvlat.instakitty.data.remote.KittygramRepository
import com.zachvlat.instakitty.util.InstanceUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SetupUiState(
    val instanceUrl: String = "",
    val apiToken: String = "",
    val status: String = "",
    val isTesting: Boolean = false,
    val isConfigured: Boolean = false
)

class SetupViewModel(application: Application) : AndroidViewModel(application) {

    private val dataStore = SettingsDataStore(application)
    private val repository = KittygramRepository(dataStore)

    private val _state = MutableStateFlow(SetupUiState())
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val configured = dataStore.isConfigured.first()
            if (configured) {
                val url = dataStore.instanceUrl.first()
                val token = dataStore.apiToken.first()
                _state.value = _state.value.copy(
                    isConfigured = true,
                    instanceUrl = url,
                    apiToken = token
                )
            }
        }
    }

    fun onUrlChange(url: String) {
        _state.value = _state.value.copy(instanceUrl = url, status = "")
    }

    fun onTokenChange(token: String) {
        _state.value = _state.value.copy(apiToken = token)
    }

    fun testAndSave() {
        val url = InstanceUrl.normalize(_state.value.instanceUrl)
        if (url == null) {
            _state.value = _state.value.copy(status = "Use an http:// or https:// URL")
            return
        }
        _state.value = _state.value.copy(isTesting = true, status = "Testing...")
        viewModelScope.launch {
            val token = _state.value.apiToken.trim()
            val result = repository.testConnection(url, token)
            if (result.success) {
                dataStore.saveInstance(url, token)
                _state.value = _state.value.copy(
                    isTesting = false,
                    status = "Saved!",
                    isConfigured = true
                )
            } else {
                _state.value = _state.value.copy(
                    isTesting = false,
                    status = result.message
                )
            }
        }
    }
}
