package fr.ambulancesanteservice.widget

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/** Appel en lecture seule à /api/widget/controls du Portail. */
object ControlsApi {
    sealed class Result {
        data class Success(val json: String) : Result()
        /** Jeton révoqué ou compte sans accès : il faut reconnecter le widget. */
        data class Disconnected(val message: String) : Result()
        data class Failure(val message: String) : Result()
    }

    fun fetch(connection: WidgetConfig.Connection, vehicle: String): Result {
        val address = if (vehicle.isBlank()) connection.endpoint
        else "${connection.endpoint}?vehicle=${URLEncoder.encode(vehicle, "UTF-8")}"
        var http: HttpURLConnection? = null
        return try {
            http = (URL(address).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Authorization", "Bearer ${connection.token}")
                setRequestProperty("Accept", "application/json")
            }
            val status = http.responseCode
            val stream = if (status in 200..299) http.inputStream else http.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val message = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
            when {
                status == 200 -> Result.Success(body)
                status == 401 -> Result.Disconnected(message.ifBlank { "Widget déconnecté." })
                else -> Result.Failure(message.ifBlank { "Portail indisponible ($status)." })
            }
        } catch (error: Exception) {
            Result.Failure("Hors ligne")
        } finally {
            http?.disconnect()
        }
    }
}
