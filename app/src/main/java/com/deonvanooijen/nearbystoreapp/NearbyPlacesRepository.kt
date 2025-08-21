package com.deonvanooijen.nearbystoreapp

import com.google.android.gms.maps.model.LatLng
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Log

data class PlaceMarker(
    val name: String,
    val latLng: LatLng
)

suspend fun fetchNearbyPlacesHttp(
    apiKey: String,
    location: LatLng,
    radiusMeters: Int = 1500,
    type: String? = null,
    keyword: String? = null
): List<PlaceMarker> = withContext(Dispatchers.IO) {
    val client = OkHttpClient()

    val urlBuilder = HttpUrl.Builder()
        .scheme("https")
        .host("maps.googleapis.com")
        .addPathSegments("maps/api/place/nearbysearch/json")
        .addQueryParameter("key", apiKey)
        .addQueryParameter("location", "${location.latitude},${location.longitude}")
        .addQueryParameter("radius", radiusMeters.toString())

    if (!type.isNullOrEmpty()) {
        urlBuilder.addQueryParameter("type", type)
    }
    if (!keyword.isNullOrEmpty()) {
        urlBuilder.addQueryParameter("keyword", keyword)
    }

    val url = urlBuilder.build().toString()
    Log.d("fetchNearbyPlacesHttp", "Request URL: $url")

    val request = Request.Builder().url(url).build()

    try {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.e("fetchNearbyPlacesHttp", "HTTP error code: ${response.code}")
                throw Exception("HTTP error: ${response.code}")
            }
            val body = response.body?.string() ?: return@withContext emptyList()

            Log.d("fetchNearbyPlacesHttp", "Response body: $body")

            val json = JSONObject(body)
            val results = json.getJSONArray("results")
            val places = mutableListOf<PlaceMarker>()

            for (i in 0 until results.length()) {
                val place = results.getJSONObject(i)
                val name = place.optString("name", "Onbekende plaats")
                val geometry = place.getJSONObject("geometry")
                val locationObj = geometry.getJSONObject("location")
                val lat = locationObj.getDouble("lat")
                val lng = locationObj.getDouble("lng")
                places.add(
                    PlaceMarker(
                        name = name,
                        latLng = LatLng(lat, lng)
                    )
                )
            }

            places
        }
    } catch (e: Exception) {
        Log.e("fetchNearbyPlacesHttp", "Exception tijdens API call", e)
        emptyList()
    }
}