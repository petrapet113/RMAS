package com.example.app.pages
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import com.example.app.AuthState
import com.example.app.AuthViewModel
import com.example.app.HomeViewModel
import com.example.app.LocationService
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.io.InputStream




@SuppressLint("NewApi")
@Composable
fun HomePage(
    modifier: Modifier = Modifier,
    navController: NavController,
    authViewModel: AuthViewModel,
    homeViewModel: HomeViewModel
) {
    val authState = authViewModel.authState.observeAsState()
    val context = LocalContext.current

    LaunchedEffect(authState.value) {
        when (authState.value) {
            is AuthState.Unauthenticated -> navController.navigate("login")
            else -> Unit
        }
    }


    val userProfile = homeViewModel.userProfile.collectAsState().value


    LaunchedEffect(Unit) {
        homeViewModel.loadUserProfile()
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "Welcome to Home Page", fontSize = 32.sp)

        Spacer(modifier = Modifier.height(20.dp))

        userProfile?.let {
            Text(text = "Email address: ${it.email}")
            Text(text = "First name: ${it.firstName}")
            Text(text = "Phone Number: ${it.phoneNumber}")

            it.lastName?.takeIf { name -> name.isNotBlank() }?.let { lastName ->
                Text(text = "Last name: $lastName")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (userProfile != null) {
                    if (userProfile.service == "on") {

                        stopLocationService(context)
                        homeViewModel.updateServiceStatus("off")
                    } else {
                        startLocationService(context)
                        homeViewModel.updateServiceStatus("on")
                    }
                }
            }
        ) {
            if (userProfile != null) {
                Text(text = if (userProfile.service == "on") "Stop Location Service" else "Start Location Service")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { navController.navigate("map") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(text = "Open Map")
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                navController?.navigate("ranking")
            }
        ) {
            androidx.compose.material.Text(text = "Ranking")
        }

        Spacer(modifier = Modifier.height(24.dp))

        TextButton(onClick = {
            authViewModel.signout()
        }) {
            Text(text = "Log out")
        }

    }
}




private fun startLocationService(context: Context) {
    val intent = Intent(context, LocationService::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
    } else {
        context.startService(intent)
    }
}

private fun stopLocationService(context: Context) {
    val intent = Intent(context, LocationService::class.java)
    context.stopService(intent)
}






