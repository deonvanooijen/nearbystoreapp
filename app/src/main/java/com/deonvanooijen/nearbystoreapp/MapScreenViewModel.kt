package com.deonvanooijen.nearbystoreapp.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deonvanooijen.nearbystoreapp.NearbyPlacesRepository
import com.deonvanooijen.nearbystoreapp.PlaceMarker
import com.google.android.gms.location.*
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MapScreenViewModel : ViewModel() {

    private val _currentLocation = MutableStateFlow<LatLng?>(null)
    val currentLocation: StateFlow<LatLng?> = _currentLocation

    private val _places = MutableStateFlow<List<PlaceMarker>>(emptyList())
    val places: StateFlow<List<PlaceMarker>> = _places

    private val _selectedPlace = MutableStateFlow<PlaceMarker?>(null)
    val selectedPlace: StateFlow<PlaceMarker?> = _selectedPlace

    private val categoryToTypeMap = mapOf(
        "Restaurants" to "restaurant",
        "Stores" to "store",
        "Supermarkets" to "supermarket",
        "Cafes" to "cafe",
        "Pharmacies" to "pharmacy",
        "Takeaway" to "meal_takeaway"
    )

    fun selectPlace(place: PlaceMarker?) {
        _selectedPlace.value = place
    }

    fun setCurrentLocation(location: LatLng) {
        _currentLocation.value = location
    }

    fun fetchPlaces(categoryName: String) {
        val loc = _currentLocation.value ?: return
        viewModelScope.launch {
            val type = categoryToTypeMap[categoryName]
            _places.value = NearbyPlacesRepository.fetchNearbyPlaces(
                com.deonvanooijen.nearbystoreapp.BuildConfig.GOOGLE_MAPS_API_KEY,
                loc,
                1500,
                type,
                if (type == null) categoryName else null
            )
        }
    }

    fun getCurrentLocation(context: Context) {
        val permission = Manifest.permission.ACCESS_FINE_LOCATION
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        viewModelScope.launch {
            try {
                val location = suspendCancellableCoroutine<LatLng?> { cont ->
                    val locationRequest = LocationRequest.create().apply {
                        interval = 1000
                        fastestInterval = 500
                        priority = Priority.PRIORITY_HIGH_ACCURACY
                        numUpdates = 1
                    }

                    val callback = object : LocationCallback() {
                        override fun onLocationResult(result: LocationResult) {
                            val loc = result.lastLocation
                            if (loc != null) {
                                cont.resume(LatLng(loc.latitude, loc.longitude))
                            } else {
                                cont.resume(null)
                            }
                            fusedLocationClient.removeLocationUpdates(this)
                        }
                    }

                    try {
                        fusedLocationClient.requestLocationUpdates(locationRequest, callback, null)
                    } catch (se: SecurityException) {
                        cont.resumeWithException(se)
                    }

                    cont.invokeOnCancellation { fusedLocationClient.removeLocationUpdates(callback) }
                }

                location?.let { setCurrentLocation(it) }
            } catch (e: SecurityException) {
                e.printStackTrace()
            }
        }
    }
}