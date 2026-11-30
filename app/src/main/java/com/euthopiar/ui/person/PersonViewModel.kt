package com.euthopiar.ui.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.euthopiar.core.model.PersonDetail
import com.euthopiar.core.util.TmdbPeople
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PersonUiState {
    data object Loading : PersonUiState
    data class Success(val person: PersonDetail) : PersonUiState
    data object Error : PersonUiState
}

class PersonViewModel : ViewModel() {
    private val _state = MutableStateFlow<PersonUiState>(PersonUiState.Loading)
    val state: StateFlow<PersonUiState> = _state.asStateFlow()
    private var loadedId: String? = null

    fun load(personId: String, force: Boolean = false) {
        if (!force && loadedId == personId && _state.value is PersonUiState.Success) return
        loadedId = personId
        _state.value = PersonUiState.Loading
        viewModelScope.launch {
            val person = TmdbPeople.fetchPersonDetail(personId)
            _state.value = if (person != null) PersonUiState.Success(person) else PersonUiState.Error
        }
    }
}
