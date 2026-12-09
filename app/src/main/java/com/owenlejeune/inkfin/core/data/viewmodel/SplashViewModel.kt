package com.owenlejeune.inkfin.core.data.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.owenlejeune.inkfin.core.data.usecase.ValidateSessionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SplashDestination {
    LOADING,
    MAIN,
    ONBOARDING
}

class SplashViewModel(
    private val validateSessionUseCase: ValidateSessionUseCase
) : ViewModel() {

    private val _destination = MutableStateFlow(SplashDestination.LOADING)
    val destination: StateFlow<SplashDestination> = _destination.asStateFlow()

    init {
        checkSession()
    }

    private fun checkSession() {
        viewModelScope.launch {
            val isValid = validateSessionUseCase()
            _destination.value = if (isValid) {
                SplashDestination.MAIN
            } else {
                SplashDestination.ONBOARDING
            }
        }
    }
}
