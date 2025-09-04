package com.example.app
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.*

class MapViewModel : ViewModel() {
    private val firestore = FirebaseFirestore.getInstance()

    private val _recipes = MutableStateFlow<List<RecipeData>>(emptyList())
    val recipes: StateFlow<List<RecipeData>> = _recipes

    data class RecipeData(
        val latLng: LatLng,
        val name: String,
        val type: String,
        val firstName: String,
        val createdAt: Date
    )

    //za ucitavanje recepata na mapi
    fun loadRecipes() {
        viewModelScope.launch {
            try {
                val documents = firestore.collection("recipes").get().await()
                val fetchedRecipes = mutableListOf<RecipeData>()
                for (document in documents) {
                    val latitude = document.getDouble("latitude") ?: 0.0
                    val longitude = document.getDouble("longitude") ?: 0.0
                    val name = document.getString("name") ?: "Unknown name"
                    val type = document.getString("type") ?: "Unknown type"
                    val firstName = document.getString("firstName") ?: "Unknown Author"
                    val createdAt = document.getDate("createdAt") ?: Date()

                    val latLng = LatLng(latitude, longitude)
                    val recipeData = RecipeData(latLng, name, type, firstName, createdAt)
                    fetchedRecipes.add(recipeData)
                }
                _recipes.value = fetchedRecipes
            } catch (e: Exception) {

            }
        }
    }


}
