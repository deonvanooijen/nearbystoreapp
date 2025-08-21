package com.deonvanooijen.nearbystoreapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.deonvanooijen.nearbystoreapp.PlaceMarker
import com.deonvanooijen.nearbystoreapp.fetchNearbyPlacesHttp
import com.google.android.gms.location.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException


@Composable
fun MapScreen(
    categoryName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fusedLocationClient = remember {
        LocationServices.getFusedLocationProviderClient(context)
    }

    var currentLocation by remember { mutableStateOf<LatLng?>(null) }
    var places by remember { mutableStateOf<List<PlaceMarker>>(emptyList()) }

    val apiKey = com.deonvanooijen.nearbystoreapp.BuildConfig.GOOGLE_MAPS_API_KEY

    val categoryToTypeMap = mapOf(
        "Restaurants" to "restaurant",
        "Stores" to "store",
        "Supermarkets" to "supermarket",
        "Cafes" to "cafe",
        "Pharmacies" to "pharmacy",
        "Takeaway" to "meal_takeaway"
    )

    LaunchedEffect(Unit) {
        val permission = Manifest.permission.ACCESS_FINE_LOCATION
        val hasPermission = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        currentLocation = if (hasPermission) {
            try {
                getCurrentLocation(fusedLocationClient) ?: LatLng(52.3702, 4.8952)
            } catch (se: SecurityException) {
                Log.e("MapScreen", "SecurityException bij locatie ophalen", se)
                LatLng(52.3702, 4.8952)
            }
        } else {
            Log.e("MapScreen", "Geen locatie permissie, fallback naar Amsterdam")
            LatLng(52.3702, 4.8952)
        }
    }

    LaunchedEffect(currentLocation, categoryName) {
        currentLocation?.let { loc ->
            val type = categoryToTypeMap[categoryName]
            Log.d("MapScreen", "Zoek type: $type voor category: $categoryName")

            places = fetchNearbyPlacesHttp(
                apiKey = apiKey,
                location = loc,
                radiusMeters = 1500,
                type = type,
                keyword = if (type == null) categoryName else null
            )

            Log.d("MapScreen", "Aantal gevonden plaatsen via HTTP API: ${places.size}")
        }
    }

    val cameraPositionState = rememberCameraPositionState {
        currentLocation?.let {
            position = CameraPosition.fromLatLngZoom(it, 14f)
        }
    }

    LaunchedEffect(places) {
        if (places.isNotEmpty()) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(places[0].latLng, 14f)
            )
        }
    }

    GoogleMap(
        modifier = modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState
    ) {
        currentLocation?.let {
            Marker(
                state = MarkerState(position = it),
                title = "You are here"
            )
        }
        places.forEach { place ->
            Marker(
                state = MarkerState(position = place.latLng),
                title = place.name
            )
        }
    }
}

private suspend fun getCurrentLocation(
    fusedLocationClient: FusedLocationProviderClient
): LatLng? = suspendCancellableCoroutine { cont ->
    try {
        val locationRequest = LocationRequest.create().apply {
            interval = 1000
            fastestInterval = 500
            priority = Priority.PRIORITY_HIGH_ACCURACY
            numUpdates = 1
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation
                if (location != null) {
                    cont.resume(LatLng(location.latitude, location.longitude))
                } else {
                    cont.resume(null)
                }
                fusedLocationClient.removeLocationUpdates(this)
            }
        }

        fusedLocationClient.requestLocationUpdates(locationRequest, callback, null)
        cont.invokeOnCancellation {
            fusedLocationClient.removeLocationUpdates(callback)
        }
    } catch (e: SecurityException) {
        cont.resumeWithException(e)
    }
}