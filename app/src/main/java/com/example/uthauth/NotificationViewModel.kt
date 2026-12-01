package com.example.uthauth

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NotificationViewModel : ViewModel() {

    val tasks = mutableStateListOf<Task>()

    private var clearJob: Job? = null

    private val stopListening = TaskRepo.listen { list ->
        tasks.clear()
        tasks.addAll(list)

        clearJob?.cancel()

        if (tasks.isNotEmpty()) {
            clearJob = viewModelScope.launch {
                delay(10_000L)
                tasks.clear()
            }
        }
    }

    override fun onCleared() {
        clearJob?.cancel()
        stopListening()
        super.onCleared()
    }
}
