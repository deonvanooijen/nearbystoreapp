package com.deonvanooijen.nearbystoreapp

import android.util.Log
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class PlaceMarker(
    val name: String,
    val latLng: LatLng,
    val types: List<String> = emptyList(),
    val rating: Double? = null,
    val userRatingsTotal: Int? = null
)

object NearbyPlacesRepository {

    private val client = OkHttpClient()

    suspend fun fetchNearbyPlaces(
        apiKey: String,
        location: LatLng,
        radiusMeters: Int = 1500,
        type: String? = null,
        keyword: String? = null
    ): List<PlaceMarker> = withContext(Dispatchers.IO) {
        val urlBuilder = HttpUrl.Builder()
            .scheme("https")
            .host("maps.googleapis.com")
            .addPathSegments("maps/api/place/nearbysearch/json")
            .addQueryParameter("key", apiKey)
            .addQueryParameter("location", "${location.latitude},${location.longitude}")
            .addQueryParameter("radius", radiusMeters.toString())

        if (!type.isNullOrEmpty()) urlBuilder.addQueryParameter("type", type)
        if (!keyword.isNullOrEmpty()) urlBuilder.addQueryParameter("keyword", keyword)

        val url = urlBuilder.build().toString()
        Log.d("NearbyPlacesRepository", "Request URL: $url")

        val request = Request.Builder().url(url).build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("NearbyPlacesRepository", "HTTP error code: ${response.code}")
                    return@withContext emptyList()
                }

                val body = response.body?.string() ?: return@withContext emptyList()
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return@withContext emptyList()
                val places = mutableListOf<PlaceMarker>()

                for (i in 0 until results.length()) {
                    val place = results.getJSONObject(i)
                    val name = place.optString("name", "Onbekende plaats")
                    val geometry = place.getJSONObject("geometry")
                    val locationObj = geometry.getJSONObject("location")
                    val lat = locationObj.getDouble("lat")
                    val lng = locationObj.getDouble("lng")

                    val types = mutableListOf<String>()
                    place.optJSONArray("types")?.let { typesJson ->
                        for (j in 0 until typesJson.length()) {
                            types.add(typesJson.getString(j))
                        }
                    }

                    val rating = place.optDouble("rating", Double.NaN).takeIf { !it.isNaN() }
                    val userRatingsTotal = if (place.has("user_ratings_total")) place.getInt("user_ratings_total") else null

                    places.add(
                        PlaceMarker(
                            name = name,
                            latLng = LatLng(lat, lng),
                            types = types,
                            rating = rating,
                            userRatingsTotal = userRatingsTotal
                        )
                    )
                }

                places
            }
        } catch (e: Exception) {
            Log.e("NearbyPlacesRepository", "Exception tijdens API call", e)
            emptyList()
        }
    }
}