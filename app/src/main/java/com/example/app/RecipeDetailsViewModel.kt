package com.example.app

import android.util.Log
import androidx.lifecycle.ViewModel
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class RecipeDetailsViewModel : ViewModel() {

    private val firestore = Firebase.firestore

    //  za dobijanje detalja o receptu na osnovu latitude i longitude
    suspend fun getRecipeDetails(latitude: Double, longitude: Double): Map<String, Any?>? {
        return withContext(Dispatchers.IO) {
            try {
                val snapshot = firestore.collection("recipes")
                    .whereEqualTo("latitude", latitude)
                    .whereEqualTo("longitude", longitude)
                    .get()
                    .await()

                if (!snapshot.isEmpty) {
                    val document = snapshot.documents[0]
                    document.data
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.e("RecipeDetailsViewModel", "Error fetching recipe details", e)
                null
            }
        }
    }

    //  za dodavanje komentara na recept i povećanje poena korisnika
    suspend fun addRecipeComment(
        latitude: Double,
        longitude: Double,
        comment: String,
        userId: String,
        firstName: String,
        lastName: String
    ) {
        if (comment.isBlank()) {
            // Ako je komentar prazan, vraćamo i ne radimo ništa
            Log.e("RecipeDetailsViewModel", "Cannot add empty comment")
            return
        }

        withContext(Dispatchers.IO) {
            try {
                // nalazim recepta sa datim latitude i longitude
                val recipeRef = firestore.collection("recipes")
                    .whereEqualTo("latitude", latitude)
                    .whereEqualTo("longitude", longitude)
                    .get()
                    .await()
                    .documents
                    .firstOrNull()


                recipeRef?.let {
                    //u comments smestam komentare (ili prazne liste)
                    val comments = it.get("comments") as? List<Map<String, String>> ?: emptyList()


                    val newComment = mapOf(
                        "comment" to comment,
                        "userId" to userId,
                        "firstName" to firstName,
                        "lastName" to lastName
                    )

                    // auziram listu komentara za taj recept
                    firestore.collection("recipes")
                        .document(it.id)
                        .update("comments", comments + newComment)
                        .await()

                    // dodajem 1 poen korisniku koji je dodao kom
                    val userRef = firestore.collection("users").document(userId)
                    val user = userRef.get().await()
                    val currentPoints = user.getLong("points") ?: 0
                    userRef.update("points", currentPoints + 1).await()
                }
            } catch (e: Exception) {
                Log.e("RecipeDetailsViewModel", "Error adding comment to recipe", e)
            }
        }
    }
}
