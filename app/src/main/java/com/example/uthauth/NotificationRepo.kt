
package com.example.uthauth

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

data class AppNotification(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val createdAt: Long = 0L
)

object NotificationRepo {

    private fun ref(): DatabaseReference? {
        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid ?: return null

        return FirebaseDatabase.getInstance()
            .getReference("users")
            .child(uid)
            .child("notifications")
    }

    fun add(title: String, message: String) {
        val r = ref() ?: run {
            Log.e("NotificationRepo", "Chưa đăng nhập")
            return
        }

        val newRef = r.push()
        val id = newRef.key ?: return

        val notification = AppNotification(
            id = id,
            title = title,
            message = message,
            createdAt = System.currentTimeMillis()
        )

        newRef.setValue(notification)
            .addOnFailureListener { e ->
                Log.e("NotificationRepo", "Lỗi lưu thông báo", e)
            }
    }

    fun listen(
        onChange: (List<AppNotification>) -> Unit
    ): () -> Unit {
        val r = ref() ?: return {}

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull {
                    it.getValue(AppNotification::class.java)
                }.sortedByDescending { it.createdAt }

                onChange(list)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(
                    "NotificationRepo",
                    "Lỗi đọc thông báo",
                    error.toException()
                )
            }
        }

        r.addValueEventListener(listener)

        return {
            r.removeEventListener(listener)
        }
    }
}
