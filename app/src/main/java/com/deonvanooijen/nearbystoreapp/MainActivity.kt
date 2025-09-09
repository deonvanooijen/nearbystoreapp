package com.deonvanooijen.nearbystoreapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.deonvanooijen.nearbystoreapp.ui.HomeScreen
import com.deonvanooijen.nearbystoreapp.ui.MapScreen
import com.deonvanooijen.nearbystoreapp.ui.theme.NearbyStoreAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            NearbyStoreAppTheme {
                val navController = rememberNavController()

                var hasLocationPermission by remember { mutableStateOf(false) }

                // Launcher voor runtime permissie
                val requestPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted: Boolean ->
                    hasLocationPermission = isGranted
                }

                // Check of we al permissie hebben, anders aanvragen
                LaunchedEffect(Unit) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        hasLocationPermission = true
                    } else {
                        requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                }

                if (hasLocationPermission) {
                    NavHost(
                        navController = navController,
                        startDestination = "home"
                    ) {
                        composable("home") {
                            HomeScreen { category ->
                                // Navigeer naar onze eigen kaartweergave met markers
                                navController.navigate("map/${category.name}")
                            }
                        }
                        composable(
                            "map/{categoryName}",
                            arguments = listOf(
                                navArgument("categoryName") {
                                    type = NavType.StringType
                                }
                            )
                        ) { backStackEntry ->
                            val categoryName =
                                backStackEntry.arguments?.getString("categoryName") ?: ""
                            MapScreen(
                                categoryName = categoryName,
                                onBackClick = {
                                    navController.popBackStack("home", false) // altijd terug naar home
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}