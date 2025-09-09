package com.deonvanooijen.nearbystoreapp.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.deonvanooijen.nearbystoreapp.R
import com.deonvanooijen.nearbystoreapp.PlaceMarker
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.maps.android.compose.*

import kotlinx.coroutines.launch

@Composable
fun MapScreen(
    categoryName: String,
    onBackClick: () -> Unit = {},
    viewModel: MapScreenViewModel = viewModel()
) {
    val context = LocalContext.current
    val cameraPositionState = rememberCameraPositionState()
    val coroutineScope = rememberCoroutineScope()

    val currentLocation by viewModel.currentLocation.collectAsState()
    val places by viewModel.places.collectAsState()
    val selectedPlace by viewModel.selectedPlace.collectAsState()

    // Huidige locatie ophalen
    LaunchedEffect(Unit) {
        val permission = Manifest.permission.ACCESS_FINE_LOCATION
        val hasPermission =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.getCurrentLocation(context)
        }
    }

    // Plaatsen ophalen bij categorie of locatie update
    LaunchedEffect(categoryName, currentLocation) {
        currentLocation?.let {
            viewModel.fetchPlaces(categoryName)
            coroutineScope.launch {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(it, 15f),
                    1000
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(isMyLocationEnabled = true),
            onMapClick = { viewModel.selectPlace(null) }
        ) {
            places.forEach { place ->
                Marker(
                    state = MarkerState(position = place.latLng),
                    title = place.name,
                    onClick = {
                        viewModel.selectPlace(place)
                        true
                    }
                )
            }
        }

        // Back arrow
        Box(
            modifier = Modifier
                .padding(start = 28.dp, top = 60.dp)
                .size(48.dp)
                .background(Color(0x99CCCCCC), CircleShape)
                .clickable { onBackClick() }
                .align(Alignment.TopStart),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.icon_arrow_back),
                contentDescription = "Back",
                modifier = Modifier.size(28.dp)
            )
        }

        // Custom info window onderaan
        selectedPlace?.let { place ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter
            ) {
                CustomInfoWindow(
                    title = place.name,
                    types = place.types,
                    rating = place.rating,
                    userRatingsTotal = place.userRatingsTotal,
                    modifier = Modifier.padding(bottom = 80.dp),
                    place = place
                )
            }
        }

        // FAB voor mijn locatie
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 160.dp, end = 20.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            FloatingActionButton(
                onClick = {
                    currentLocation?.let { loc ->
                        coroutineScope.launch {
                            cameraPositionState.animate(
                                CameraUpdateFactory.newLatLngZoom(loc, 15f),
                                1000
                            )
                        }
                    }
                },
                containerColor = Color.White,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(6.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.icon_my_location),
                    contentDescription = "My Location",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun CustomInfoWindow(
    title: String,
    types: List<String>,
    rating: Double? = null,
    userRatingsTotal: Int? = null,
    modifier: Modifier = Modifier,
    place: PlaceMarker
) {
    val context = LocalContext.current

    val typePriority = listOf(
        "restaurant",
        "store",
        "supermarket",
        "cafe",
        "pharmacy",
        "meal_takeaway"
    )
    val mainType = types.firstOrNull { it in typePriority }
    val displayType = mainType?.replace("_", " ")?.replaceFirstChar { it.uppercase() }

    Column(
        modifier = modifier
            .background(Color.White, RoundedCornerShape(8.dp))
            .padding(8.dp)
            .width(250.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp) // compacter
    ) {
        // Titel
        Text(
            text = title,
            fontSize = 16.sp,
            color = Color.Black,
            maxLines = 2,
            fontWeight = FontWeight.SemiBold,
            softWrap = true
        )

        // Rij met rating/type/route knop
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                rating?.let {
                    val fullStars = it.toInt()
                    val halfStar = if (it - fullStars >= 0.5) 1 else 0
                    val emptyStars = 5 - fullStars - halfStar

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        repeat(fullStars) {
                            Image(
                                painter = painterResource(id = R.drawable.icon_star_full),
                                contentDescription = "Full Star",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        repeat(halfStar) {
                            Image(
                                painter = painterResource(id = R.drawable.icon_star_half),
                                contentDescription = "Half Star",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        repeat(emptyStars) {
                            Image(
                                painter = painterResource(id = R.drawable.icon_star_empty),
                                contentDescription = "Empty Star",
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        userRatingsTotal?.let { total ->
                            Text(
                                text = " ($total)",
                                fontSize = 14.sp,
                                color = Color.DarkGray
                            )
                        }
                    }
                }

                displayType?.let {
                    Text(
                        text = it,
                        fontSize = 14.sp,
                        color = Color.DarkGray,
                        maxLines = 1,
                        softWrap = true
                    )
                }
            }

            // Route-knop rechts
            Button(
                onClick = {
                    val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${place.latLng.latitude},${place.latLng.longitude}")
                    val mapIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                        setPackage("com.google.android.apps.maps")
                    }
                    context.startActivity(mapIntent)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4285F4)),
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text("Route", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}