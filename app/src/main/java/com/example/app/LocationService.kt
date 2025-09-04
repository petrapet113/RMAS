package com.example.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.example.app.MainActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.GeoPoint
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng

class LocationService : Service() {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    //api za pracenje lokacije korisnika
    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(this)
    }
    //callback za azurianje lokacije korisnika i provera da li u blziini ima recepata
    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(locationResult: LocationResult) {
            locationResult.lastLocation?.let { location ->
                sendLocationToFirestore(location)
                checkNearbyRecipes(location)
            }
        }
    }

    private var recipeLocations: List<Pair<LatLng, String>> = emptyList()


    //poziva foreground service za pracenje lokacije, cak i ako app nije aktivna, ucitava recepte i prati lokaciju korisnika i aktivira servis
    @RequiresApi(Build.VERSION_CODES.O)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundService()
        loadRecipeLocations()  // Učitaj recepte iz Firestore-a
        startLocationUpdates()
        updateServiceStatus(true)
        return START_STICKY//ako se servis ugasi, automatski ce se ponovi aktivirati
    }

    //poziva foreground service za pracenje lokacije, i onda salje obavestenje o tome korisniku
    @SuppressLint("ForegroundServiceType")
    @RequiresApi(Build.VERSION_CODES.O)
    private fun startForegroundService() {
        val channelId = "location_channel"//kreiram kanal za obavestanja o servisu
        val channelName = "Location Service"
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel =
            NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH)
        notificationManager.createNotificationChannel(channel)

        val notificationIntent = Intent(this, MainActivity::class.java)//kad se otvori obavestenje vodi se na glavni ekran app
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)//kakva ce biti notifikacija
            .setContentTitle("Location Service")
            .setContentText("Tracking your location in the background")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pendingIntent)
            .build()

        startForeground(1, notification)
    }

    //konstantno azuriranje korisnikove lokacije
    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000)//na svakih 10s
            .setMinUpdateIntervalMillis(5000)
            .build()

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, null)
    }

    //ucitava recepte sa njihovim nazivom i adresom
    private fun loadRecipeLocations() {
        firestore.collection("recipes")
            .get()
            .addOnSuccessListener { documents ->
                val fetchedLocations = mutableListOf<Pair<LatLng, String>>()
                for (document in documents) {
                    val latitude = document.getDouble("latitude") ?: 0.0
                    val longitude = document.getDouble("longitude") ?: 0.0
                    val name = document.getString("name") ?: "Unknown Recipe"
                    val latLng = LatLng(latitude, longitude)
                    fetchedLocations.add(Pair(latLng, name))
                }
                recipeLocations = fetchedLocations
            }
        Log.d("LocationService", "Loaded recipes: $recipeLocations")

    }

    //prolazi kroz sve recepte i ako je neki u krugu od 1km salje obavestenje
    private fun checkNearbyRecipes(currentLocation: Location) {
        for (recipe in recipeLocations) {
            val results = FloatArray(1)
            Location.distanceBetween(
                currentLocation.latitude, currentLocation.longitude,
                recipe.first.latitude, recipe.first.longitude,
                results
            )
            Log.d("LocationService", "Distance to ${recipe.second}: ${results[0]} meters")
            if (results[0] < 1000) { //  da li je udaljenost manja od 1000 metara
                sendNotification(recipe.second)
                break // prikazujemo notifikaciju o imenu onog recepta koji je najbliži
            }
        }
    }


    //kad je korisnik blizu nekog recepta onda mu stize obavestenje (sa imenom recepta), na koje kad klikne ide na homepage
    @SuppressLint("NotificationPermission")
    private fun sendNotification(recipeName: String) {
        val channelId = "nearby_recipe_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Nearby Recipe",
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)//izgled obavestenja
            .setContentTitle("Nearby Recipe")
            .setContentText("You are near the recipe: $recipeName")
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(2, notification)
    }


    //ocitavam lokaciju korisnika i cuvam je
    private fun sendLocationToFirestore(location: Location) {
        val uid = auth.currentUser?.uid ?: return
        val userLocation = mapOf(
            "location" to GeoPoint(location.latitude, location.longitude),
            "timestamp" to System.currentTimeMillis()
        )

        firestore.collection("users")
            .document(uid)
            .update(userLocation)
            .addOnSuccessListener {

            }
            .addOnFailureListener { e ->

            }
    }

    //ovo mi je da postavim da li mi je upaljen ili ne servis u home page kad kliknem na dugmice on i off
    private fun updateServiceStatus(isRunning: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val status = if (isRunning) "on" else "off"
        firestore.collection("users").document(uid)
            .update("service", status)
            .addOnSuccessListener {
                // Successfully updated service status
            }
            .addOnFailureListener { e ->
                // Handle failure
            }
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        updateServiceStatus(false)
    }
}
