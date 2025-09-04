package com.example.app.pages

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.navigation.NavHostController
import coil.ImageLoader
import coil.request.ImageRequest

import coil.request.SuccessResult


import com.example.app.RecipeDetailsViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun RecipeDetailsPage(
    navController: NavHostController? = null,
    latitude: Double,
    longitude: Double,
    viewModel: RecipeDetailsViewModel
) {
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
    var userId by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }


    var recipeDetails by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    val context = LocalContext.current
    BackHandler {

    }
//pribavlja info o prijavljenom korisniku
    LaunchedEffect(key1 = currentUser) {
        currentUser?.let { user ->
            val db = FirebaseFirestore.getInstance()
            val userDocRef = db.collection("users").document(user.uid)

            userDocRef.get().addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    userId = user.uid
                    firstName = document.getString("firstName").orEmpty()
                    lastName = document.getString("lastName").orEmpty()
                    Log.d("RecipeDetailsPage", "User ID:$userId, First name: $firstName, Last Name: $lastName")
                } else {
                    Log.e("RecipeDetailsPage", "User document does not exist")
                }
            }.addOnFailureListener { exception ->
                Log.e("RecipeDetailsPage", "Failed to retrieve user data: $exception")
            }
        }
    }

    //pribavlja info o receptu na osnovu njegove pozicije, vidis da zove ovu fju getRecipeDetail iz RecipeDetailsViewModela
    LaunchedEffect(key1 = latitude, key2 = longitude) {
       recipeDetails = viewModel.getRecipeDetails(latitude, longitude)

        if (recipeDetails != null) {
            val imageUrl = recipeDetails?.get("imageUrl") as? String ?: ""
            Log.d("RecipeDetailsPage", "Recipe details loaded: $recipeDetails")

            if (imageUrl.isNotEmpty()) {
                try {
                    val loader = ImageLoader(context)
                    val request = ImageRequest.Builder(context)
                        .data(imageUrl)
                        .allowHardware(false)
                        .crossfade(true)
                        .build()

                    val result = (loader.execute(request) as SuccessResult).drawable
                    bitmap = (result.toBitmap())
                } catch (e: Exception) {
                    Log.e("RecipeDetailsPage", "Failed to load image: $e")
                }
            } else {
                Log.d("RecipeDetailsPage", "Image URL is empty")
            }
        } else {
            Log.e("RecipeDetailsPage", "Failed to load recipe details")
        }
    }


    if (recipeDetails != null) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            item {
                Text(
                    text = "Recipe Details",
                    style = MaterialTheme.typography.h4,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))


                Text(text = "Recipe Name:", style = MaterialTheme.typography.h6)
                Text(text = recipeDetails!!["name"] as? String ?: "Unknown", style = MaterialTheme.typography.body1)

                Spacer(modifier = Modifier.height(8.dp))


                Text(text = "Description:", style = MaterialTheme.typography.h6)
                Text(text = recipeDetails!!["description"] as? String ?: "No description", style = MaterialTheme.typography.body1)

                Spacer(modifier = Modifier.height(8.dp))


                Text(text = "Type:", style = MaterialTheme.typography.h6)
                Text(text = recipeDetails!!["type"] as? String ?: "Unknown", style = MaterialTheme.typography.body1)

                Spacer(modifier = Modifier.height(16.dp))


                Text(text = "Recipe Image:", style = MaterialTheme.typography.h6)
                bitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "Recipe Image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(onClick = {
                    navController?.navigate("recipecomments/${latitude}/${longitude}")
                }) {
                    Text("View comments")
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        navController?.navigate("map")
                    }
                ) {
                    Text(text = "Go to Map")
                }
            }
        }
    } else {
        Text(text = "Loading...")
    }
}
