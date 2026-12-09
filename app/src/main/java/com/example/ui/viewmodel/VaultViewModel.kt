package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.PasswordVaultRepository
import com.example.data.remote.SavedPassword
import com.example.data.remote.VaultLoadState
import java.security.SecureRandom
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VaultUiState(
    val loadState: VaultLoadState = VaultLoadState.Loading,
    val searchQuery: String = "",
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
) {
    val allEntries: List<SavedPassword>
        get() = (loadState as? VaultLoadState.Success)?.entries.orEmpty()

    val filteredEntries: List<SavedPassword>
        get() {
            val q = searchQuery.trim()
            if (q.isEmpty()) return allEntries
            return allEntries.filter { entry ->
                entry.siteTitle.contains(q, ignoreCase = true) ||
                    entry.siteHost.contains(q, ignoreCase = true) ||
                    entry.username.contains(q, ignoreCase = true)
            }
        }
}

class VaultViewModel(
    userId: String,
    private val repository: PasswordVaultRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _isBusy = MutableStateFlow(false)
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<VaultUiState> = combine(
        repository.observePasswords(userId),
        _searchQuery,
        _isBusy,
        _feedbackMessage,
        _errorMessage,
    ) { loadState, query, busy, feedback, error ->
        VaultUiState(
            loadState = loadState,
            searchQuery = query,
            isBusy = busy,
            feedbackMessage = feedback,
            errorMessage = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VaultUiState(),
    )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun saveCredential(
        entryId: String?,
        siteHost: String,
        siteTitle: String,
        username: String,
        passwordValue: String,
        notes: String,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val result = repository.savePassword(
                entryId = entryId,
                siteHost = siteHost,
                siteTitle = siteTitle,
                username = username,
                passwordValue = passwordValue,
                notes = notes,
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _feedbackMessage.value = if (entryId == null) "Credential saved to vault" else "Credential updated"
                    onSaved()
                },
                onFailure = { err ->
                    _errorMessage.value = err.message ?: "Unable to save credential"
                },
            )
        }
    }

    fun deleteCredential(entryId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val result = repository.deletePassword(entryId)
            _isBusy.value = false
            result.fold(
                onSuccess = { _feedbackMessage.value = "Credential deleted" },
                onFailure = { err -> _errorMessage.value = err.message ?: "Unable to delete credential" },
            )
        }
    }

    fun clearMessages() {
        _feedbackMessage.value = null
        _errorMessage.value = null
    }

    companion object {
        private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
        private const val DIGITS = "23456789"
        private const val SYMBOLS = "!@#\$%^&*-_=+"
        private const val ALL = UPPER + LOWER + DIGITS + SYMBOLS

        fun generateStrongPassword(length: Int = 18): String {
            val rng = SecureRandom()
            val chars = mutableListOf(
                UPPER[rng.nextInt(UPPER.length)],
                LOWER[rng.nextInt(LOWER.length)],
                DIGITS[rng.nextInt(DIGITS.length)],
                SYMBOLS[rng.nextInt(SYMBOLS.length)],
            )
            while (chars.size < length) {
                chars.add(ALL[rng.nextInt(ALL.length)])
            }
            chars.shuffle(rng)
            return chars.joinToString("")
        }
    }
}
