package ru.yandex.buggyweatherapp.repository

import android.util.Log
import com.google.gson.JsonObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import ru.yandex.buggyweatherapp.api.RetrofitInstance
import ru.yandex.buggyweatherapp.model.Location
import ru.yandex.buggyweatherapp.model.WeatherData

class WeatherRepository {
    
    
    private val weatherApi = RetrofitInstance.weatherApi
    
    
    private var cachedWeatherData: WeatherData? = null
    
    
    fun getWeatherData(location: Location, callback: (WeatherData?, Exception?) -> Unit) {
        val call = weatherApi.getCurrentWeather(location.latitude, location.longitude)
        call.enqueue(object : Callback<JsonObject> {
            override fun onResponse(call: retrofit2.Call<JsonObject>, response: Response<JsonObject>) {
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body != null) {
                        try {
                            val weatherData = parseWeatherData(body, location)
                            cachedWeatherData = weatherData
                            callback(weatherData, null)
                        } catch (e: Exception) {
                            Log.e("WeatherRepository", "Error parsing weather", e)
                            callback(null, e)
                        }
                    } else {
                        callback(null, Exception("Empty response body"))
                    }
                } else {
                    callback(null, Exception("API Error: ${response.code()}"))
                }
            }
            override fun onFailure(call: retrofit2.Call<JsonObject>, t: Throwable) {
                Log.e("WeatherRepository", "Error fetching weather", t)
                callback(null, Exception(t))
            }
        })
    }
    
    fun getWeatherByCity(cityName: String, callback: (WeatherData?, Exception?) -> Unit) {
        weatherApi.getWeatherByCity(cityName).enqueue(object : Callback<JsonObject> {
            override fun onResponse(call: Call<JsonObject>, response: Response<JsonObject>) {
                if (response.isSuccessful && response.body() != null) {
                    try {
                        val json = response.body()!!
                        val location = extractLocationFromResponse(json)
                        val weatherData = parseWeatherData(json, location)
                        callback(weatherData, null)
                    } catch (e: Exception) {
                        
                        callback(null, e)
                    }
                } else {
                    callback(null, Exception("Error fetching weather data"))
                }
            }
            
            override fun onFailure(call: Call<JsonObject>, t: Throwable) {
                callback(null, Exception(t))
            }
        })
    }
    
    
    private fun parseWeatherData(json: JsonObject, location: Location): WeatherData {
        
        val main = json.getAsJsonObject("main")
        val wind = json.getAsJsonObject("wind")
        val sys = json.getAsJsonObject("sys")
        val weatherArray = json.getAsJsonArray("weather")
        val weather = weatherArray?.takeIf { it.size() > 0 }?.get(0)?.asJsonObject
            ?: throw IllegalArgumentException("Missing or empty 'weather' array in API response")
        val clouds = json.getAsJsonObject("clouds")
        
        return WeatherData(
            cityName = json.get("name").asString,
            country = sys.get("country").asString,
            temperature = main.get("temp").asDouble,
            feelsLike = main.get("feels_like").asDouble,
            minTemp = main.get("temp_min").asDouble,
            maxTemp = main.get("temp_max").asDouble,
            humidity = main.get("humidity").asInt,
            pressure = main.get("pressure").asInt,
            windSpeed = wind.get("speed").asDouble,
            windDirection = if (wind.has("deg")) wind.get("deg").asInt else 0,
            description = weather.get("description").asString,
            icon = weather.get("icon").asString,
            cloudiness = clouds.get("all").asInt,
            sunriseTime = sys.get("sunrise").asLong,
            sunsetTime = sys.get("sunset").asLong,
            timezone = json.get("timezone").asInt,
            timestamp = json.get("dt").asLong,
            rawApiData = json.toString(),
            rain = if (json.has("rain") && json.getAsJsonObject("rain").has("1h")) 
                    json.getAsJsonObject("rain").get("1h").asDouble else null,
            snow = if (json.has("snow") && json.getAsJsonObject("snow").has("1h"))
                    json.getAsJsonObject("snow").get("1h").asDouble else null
        )
    }
    
    private fun extractLocationFromResponse(json: JsonObject): Location {
        val coord = json.getAsJsonObject("coord")
        val lat = coord.get("lat").asDouble
        val lon = coord.get("lon").asDouble
        val name = json.get("name").asString
        
        return Location(lat, lon, name)
    }
}