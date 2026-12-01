package com.example.uthauth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import android.content.Context
class TaskViewModel : ViewModel() {

    var title by mutableStateOf("")
        private set

    var tag by mutableStateOf("Học tập")
        private set

    var date by mutableStateOf("")
        private set

    var time by mutableStateOf("08:00")
        private set

    var note by mutableStateOf("")
        private set

    var reminderEnabled by mutableStateOf(true)
        private set

    var priority by mutableStateOf("Vừa")
        private set

    fun updateTitle(value: String) {
        title = value
    }

    fun updateTag(value: String) {
        tag = value
    }

    fun updateDate(value: String) {
        date = value
    }

    fun updateTime(value: String) {
        time = value
    }

    fun updateNote(value: String) {
        note = value
    }

    fun updateReminder(value: Boolean) {
        reminderEnabled = value
    }

    fun updatePriority(value: String) {
        priority = value
    }

    var isSaving by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set
    var timeSelected by mutableStateOf(false)
        private set

    fun markTimeSelected() {
        timeSelected = true
    }
    fun addTask(
        context: Context,
        onSuccess: () -> Unit
    ) {
        if (title.isBlank()) {
            errorMessage = "Vui lòng nhập tên công việc"
            return
        }

        if (date.isBlank()) {
            errorMessage = "Vui lòng chọn ngày thực hiện"
            return
        }

        if (!timeSelected) {
            errorMessage = "Vui lòng chọn giờ thực hiện"
            return
        }

        if (isSaving) return

        isSaving = true
        errorMessage = null

        val task = Task(
            title = title.trim(),
            tag = tag,
            date = date,
            time = time,
            note = note,
            reminderEnabled = reminderEnabled,
            priority = priority,
            done = false
        )

        TaskRepo.add(
            context = context,
            task = task,
            onSuccess = {
                isSaving = false
                onSuccess()
            },
            onError = { message ->
                isSaving = false
                errorMessage = message
            }
        )
    }


    fun resetForm() {
        title = ""
        tag = "Học tập"
        date = ""
        time = "08:00"
        note = ""
        reminderEnabled = true
        priority = "Vừa"
        errorMessage = null
        isSaving = false
        timeSelected = false
    }
}
