package com.example.app.pages

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.app.saveRecipe
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

//dodavanje recepta na odredjenu geografsku lokaciju
@Composable
fun AddRecipePage(
    navController: NavHostController? = null,
    latitude: Double,
    longitude: Double
) {
    val context = LocalContext.current
    var recipeName by rememberSaveable { mutableStateOf("") }
    var recipeType by rememberSaveable { mutableStateOf("") }
    var recipeDescription by rememberSaveable { mutableStateOf("") }
    var selectedImageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var imageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showSuccessMessage by remember { mutableStateOf(false) }

    val currentLocation = LatLng(latitude, longitude)
    Log.d("AddRecipePage", "Received Latitude: $latitude, Longitude: $longitude")


    val firestore = FirebaseFirestore.getInstance()
    val storage = FirebaseStorage.getInstance()

    // ovako cu da skupim sliku recepta koju postavi
    val getImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        selectedImageUri = uri
        if (uri != null) {
            val inputStream = context.contentResolver.openInputStream(uri)
            imageBitmap = BitmapFactory.decodeStream(inputStream)
        }
    }
    //ovde ima mogucnost i da direktno napravi sliku jela
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        imageBitmap = bitmap
        selectedImageUri = null
    }


    LazyColumn(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxSize()
    ) {
        item {
            Text(text = "Add New Recipe", style = MaterialTheme.typography.h6)

            TextField(
                value = recipeName,
                onValueChange = { recipeName = it },
                label = { Text("Recipe Name") }
            )

            TextField(
                value = recipeType,
                onValueChange = { recipeType = it },
                label = { Text("Recipe Type (e.g., Dessert, Main Course)") }
            )

            TextField(
                value = recipeDescription,
                onValueChange = { recipeDescription = it },
                label = { Text("Recipe Description") }
            )

            Spacer(modifier = Modifier.height(8.dp))


            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { getImageLauncher.launch("image/*") }) {
                    Text("Select from Gallery")
                }

                Button(onClick = { takePictureLauncher.launch(null) }) {
                    Text("Take Photo")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // prikaz slika
            imageBitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = "Selected Image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            //recept se cuva
            Button(onClick = {
                saveRecipe(
                    name = recipeName,
                    type = recipeType,
                    description = recipeDescription,
                    imageUri = selectedImageUri,
                    imageBitmap = imageBitmap,
                    currentLocation = currentLocation,
                    firestore = firestore,
                    storage = storage,
                    onSuccess = {
                        Log.d("AddRecipePage", "Recipe saved successfully")
                        showSuccessMessage = true
                        navController?.popBackStack()
                    },
                    onError = { errorMessage ->
                        Log.e("AddRecipePage", "Error saving recipe: $errorMessage")
                    }
                )
            }) {
                Text("Submit Recipe")
            }

            Spacer(modifier = Modifier.height(8.dp))


            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    navController?.navigate("mapscreen")
                }
            ) {
                Text(text = "Go to Map")
            }

            if (showSuccessMessage) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Recipe added successfully!", color = MaterialTheme.colors.primary)
            }
        }
    }
}
