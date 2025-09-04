package com.example.app

import android.graphics.Bitmap
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import java.io.ByteArrayOutputStream



//unosim podatke o receptu i onda proveravam je l' su ok podaci,zovem ovu drugu fju
fun saveRecipe(
    name: String,
    type: String,
    description: String,
    imageUri: Uri? = null,
    imageBitmap: Bitmap? = null,
    currentLocation: com.google.android.gms.maps.model.LatLng,
    firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    storage: FirebaseStorage = FirebaseStorage.getInstance(),
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    if (name.isBlank() || type.isBlank() || description.isBlank()) {
        onError("All fields are required.")
        return
    }

    addRecipeData(name, type, description, currentLocation, imageUri, imageBitmap, firestore, storage) { error, status ->
        if (error != null) {
            onError(error)
        } else {
            status?.let { onSuccess() }
        }
    }
}

//trazim korisnika koji je ulogovan koji hoce da postavi recept(uz firestore) i dodajem recept u kolekciju recepti
private fun addRecipeData(
    name: String,
    type: String,
    description: String,
    currentLocation: com.google.android.gms.maps.model.LatLng,
    imageUri: Uri?,
    imageBitmap: Bitmap?,
    firestore: FirebaseFirestore,
    storage: FirebaseStorage,
    onComplete: (String?, String?) -> Unit
) {
    val auth = FirebaseAuth.getInstance()
    val userId = auth.currentUser?.uid

    if (userId == null) {
        onComplete("User not authenticated.", null)
        return
    }

    // Dohvatamo firstName korisnika
    val userRef = firestore.collection("users").document(userId)
    userRef.get().addOnSuccessListener { document ->
        if (document != null && document.exists()) {
            val firstName = document.getString("firstName") ?: "Unknown"

            val recipeData = hashMapOf(
                "name" to name,
                "type" to type,
                "description" to description,
                "latitude" to currentLocation.latitude,
                "longitude" to currentLocation.longitude,
                "userId" to userId,
                "firstName" to firstName,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val recipeId = firestore.collection("recipes").document().id

            firestore.collection("recipes")
                .document(recipeId)
                .set(recipeData)
                .addOnSuccessListener {
                    // dodajem poene korisniku
                    updateUserPoints(userId, firestore) { pointsError ->
                        if (pointsError != null) {//ako je doslo do greske
                            onComplete(pointsError, null)//onda ce points error da bude tekst greske (npr poruka o gresci), a ako ne dodje do greske onda ce pointserror da bude null
                        } else {
                            if (imageUri != null) {//ako sam dodala i sliku recepte zovem ovu trecu metodu
                                uploadImage(recipeId, imageUri, storage) { error, imageUrl ->
                                    if (error != null) {//ako je doslo do greske
                                        onComplete(error, null)//onda ce error da bude error (npr poruka o gresci), a ako ne dodje do greske onda ce error=null
                                    } else {
                                        updateRecipeWithImageUrl(recipeId, imageUrl!!, firestore) { updateError, status ->
                                            if (updateError != null) {
                                                onComplete(updateError, null)
                                            } else {
                                                onComplete(null, status)
                                            }
                                        }
                                    }
                                }
                            } else if (imageBitmap != null) {//ako sam dodala i sliku recepte zovem ovu trecu metodu(ovde je slika bitmapa)
                                uploadImage(recipeId, imageBitmap, storage) { error, imageUrl ->
                                    if (error != null) {
                                        onComplete(error, null)
                                    } else {
                                        updateRecipeWithImageUrl(recipeId, imageUrl!!, firestore) { updateError, status ->
                                            if (updateError != null) {
                                                onComplete(updateError, null)
                                            } else {
                                                onComplete(null, status)
                                            }
                                        }
                                    }
                                }
                            } else {
                                onComplete(null, "Recipe saved successfully.")
                            }
                        }
                    }
                }
                .addOnFailureListener { e ->
                    onComplete("Error saving recipe data: ${e.message}", null)
                }
        } else {
            onComplete("Error fetching user first name.", null)
        }
    }.addOnFailureListener { e ->
        onComplete("Error fetching user data: ${e.message}", null)
    }
}

private fun updateUserPoints(userId: String, firestore: FirebaseFirestore, onComplete: (String?) -> Unit) {
    val userRef = firestore.collection("users").document(userId)

    firestore.runTransaction { transaction ->
        val snapshot = transaction.get(userRef)
        val currentPoints = snapshot.getLong("points") ?: 0L
        val newPoints = currentPoints + 3
        transaction.update(userRef, "points", newPoints)
    }.addOnSuccessListener {
        onComplete(null)
    }.addOnFailureListener { e ->
        onComplete("Error updating points: ${e.message}")
    }
}

private fun uploadImage(
    recipeId: String,
    imageUri: Uri,
    storage: FirebaseStorage,
    onComplete: (String?, String?) -> Unit
) {
    val storageRef: StorageReference = storage.reference.child("images/$recipeId")
    val uploadTask = storageRef.putFile(imageUri)

    uploadTask.addOnSuccessListener {
        storageRef.downloadUrl.addOnSuccessListener { uri ->
            onComplete(null, uri.toString())
        }.addOnFailureListener { e ->
            onComplete("Error getting image URL: ${e.message}", null)
        }
    }.addOnFailureListener { e ->
        onComplete("Error uploading image: ${e.message}", null)
    }
}

private fun uploadImage(
    recipeId: String,
    imageBitmap: Bitmap,
    storage: FirebaseStorage,
    onComplete: (String?, String?) -> Unit
) {
    val storageRef: StorageReference = storage.reference.child("images/$recipeId")

    // Konverzija Bitmap u ByteArray
    val baos = ByteArrayOutputStream()
    imageBitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
    val data = baos.toByteArray()

    val uploadTask = storageRef.putBytes(data)

    uploadTask.addOnSuccessListener {
        storageRef.downloadUrl.addOnSuccessListener { uri ->
            onComplete(null, uri.toString())
        }.addOnFailureListener { e ->
            onComplete("Error getting image URL: ${e.message}", null)
        }
    }.addOnFailureListener { e ->
        onComplete("Error uploading image: ${e.message}", null)
    }
}

private fun updateRecipeWithImageUrl(
    recipeId: String,
    imageUrl: String,
    firestore: FirebaseFirestore,
    onComplete: (String?, String?) -> Unit
) {
    firestore.collection("recipes").document(recipeId)
        .update("imageUrl", imageUrl)
        .addOnSuccessListener {
            onComplete(null, "Recipe saved successfully with image.")
        }
        .addOnFailureListener { e ->
            onComplete("Error updating recipe with image URL: ${e.message}", null)
        }
}


