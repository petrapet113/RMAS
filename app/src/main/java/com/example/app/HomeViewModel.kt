package com.example.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.InputStream

data class UserProfile(
    val email: String = "",
    val firstName: String = "",
    val lastName: String? = null, // Prezime može biti null
    val phoneNumber: String = "",
    val profileImageUrl: String = "",
    val service: String=""
)

class HomeViewModel : ViewModel() {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> get() = _userProfile

    fun loadUserProfile() {
        val userId = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            firestore.collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener { document ->
                    if (document != null) {
                        val user = document.toObject(UserProfile::class.java)
                        _userProfile.value = user // Ažuriranje korisničkih podataka


                    }
                }
                .addOnFailureListener { exception ->
                    Log.e("FirestoreDebug", "Error loading user profile", exception)
                }
        }
    }

    fun updateServiceStatus(newStatus: String) {
        val uid = auth.currentUser?.uid ?: return
        firestore.collection("users").document(uid).update("service", newStatus)
            .addOnSuccessListener {
                loadUserProfile()
            }
            .addOnFailureListener { exception ->
                Log.e("ProfileViewModel", "Error updating service status", exception)
            }
    }
}
