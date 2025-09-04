package com.example.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

import com.example.app.pages.LoginPage
import com.example.app.pages.SignupPage
import com.example.app.pages.HomePage
import com.example.app.pages.MapPage
import com.example.app.MapViewModel
import com.example.app.pages.AddRecipePage
import com.example.app.pages.RecipeCommentsPage
import com.example.app.pages.RecipeDetailsPage
import com.example.app.pages.UserRankingPage


@Composable
fun AppNavigation(modifier: Modifier = Modifier, authViewModel: AuthViewModel) {
    val navController = rememberNavController()

    val homeViewModel: HomeViewModel = remember { HomeViewModel() }


    NavHost(navController = navController, startDestination = "login", builder = {
        composable("login") {
            LoginPage(modifier, navController, authViewModel)
        }
        composable("signup") {
            SignupPage(modifier, navController, authViewModel)
        }
       composable("home") {
            HomePage(modifier, navController, authViewModel, homeViewModel)
        }
        composable("map") {
            MapPage(navController)
        }
        composable("addrecipe/{latitude}/{longitude}") { backStackEntry ->
            val latitude = backStackEntry.arguments?.getString("latitude")?.toDouble() ?: 0.0
            val longitude = backStackEntry.arguments?.getString("longitude")?.toDouble() ?: 0.0
            AddRecipePage(
                navController,
                latitude = latitude,
                longitude = longitude
            )
        }
        composable("recipedetails/{latitude}/{longitude}") { backStackEntry ->
            val latitude = backStackEntry.arguments?.getString("latitude")?.toDoubleOrNull() ?: 0.0
            val longitude = backStackEntry.arguments?.getString("longitude")?.toDoubleOrNull() ?: 0.0

            val viewModel: RecipeDetailsViewModel = viewModel()
            RecipeDetailsPage(navController,latitude = latitude, longitude = longitude, viewModel = viewModel)
        }
        composable("recipecomments/{latitude}/{longitude}") { backStackEntry ->
            val latitude = backStackEntry.arguments?.getString("latitude")?.toDoubleOrNull() ?: 0.0
            val longitude = backStackEntry.arguments?.getString("longitude")?.toDoubleOrNull() ?: 0.0
            val viewModel: RecipeDetailsViewModel = viewModel()

            RecipeCommentsPage(
                navController,
                latitude = latitude,
                longitude = longitude,
                viewModel = viewModel

            )
        }
        composable("ranking") { UserRankingPage(navController) }
    })
}