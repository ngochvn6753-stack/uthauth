
package com.example.uthauth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TaskReminderReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        val taskTitle = intent.getStringExtra("taskTitle")
            ?: "Bạn có công việc cần hoàn thành"

        TaskNotificationHelper.showNotification(
            context = context,
            taskTitle = taskTitle
        )

        val pendingResult = goAsync()

        try {
            val uid = com.google.firebase.auth.FirebaseAuth
                .getInstance().currentUser?.uid

            if (uid == null) {
                pendingResult.finish()
                return
            }

            val ref = com.google.firebase.database.FirebaseDatabase
                .getInstance()
                .getReference("users")
                .child(uid)
                .child("notifications")
                .push()

            val id = ref.key

            if (id == null) {
                pendingResult.finish()
                return
            }

            ref.setValue(
                AppNotification(
                    id = id,
                    title = "Nhắc việc",
                    message = taskTitle,
                    createdAt = System.currentTimeMillis()
                )
            ).addOnCompleteListener {
                pendingResult.finish()
            }

        } catch (e: Exception) {
            android.util.Log.e(
                "TaskReminderReceiver",
                "Không thể lưu thông báo",
                e
            )
            pendingResult.finish()
        }
    }
}
