package fr.ambulancesanteservice.widget

import android.content.Context
import android.net.Uri

/**
 * Réglages du widget, dans le stockage privé de l'app (aucune autre app n'y a accès).
 * Le jeton ne sert qu'à LIRE l'état des contrôles ; il se révoque depuis le Portail.
 */
object WidgetConfig {
    private const val PREFS = "controls_widget"
    private const val KEY_ENDPOINT = "endpoint"
    private const val KEY_TOKEN = "token"
    private const val KEY_STATE = "state"
    const val STATE_OK = "ok"

    private val ENDPOINT = Regex("^https://[^\\s#]+/api/widget/controls$")
    private val TOKEN = Regex("^pw_[A-Za-z0-9_-]{43}$")

    data class Connection(val endpoint: String, val token: String)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun connection(context: Context): Connection? {
        val prefs = prefs(context)
        val endpoint = prefs.getString(KEY_ENDPOINT, null) ?: return null
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        return Connection(endpoint, token)
    }

    fun save(context: Context, connection: Connection) {
        val prefs = prefs(context)
        val edit = prefs.edit().putString(KEY_ENDPOINT, connection.endpoint).putString(KEY_TOKEN, connection.token).remove(KEY_STATE)
        // Autre connexion : les données gardées de l'ancien compte ne valent plus.
        prefs.all.keys.filter { it.startsWith("cache_") }.forEach { edit.remove(it) }
        edit.apply()
    }

    /** Résultat de la dernière mise à jour d'un widget : vide (pas encore), STATE_OK ou un message d'erreur. */
    fun state(context: Context): String = prefs(context).getString(KEY_STATE, "").orEmpty()

    fun setState(context: Context, state: String) {
        prefs(context).edit().putString(KEY_STATE, state).apply()
    }

    fun disconnect(context: Context) {
        prefs(context).edit().clear().apply()
    }

    /** « https://…/api/widget/controls#pw_… » (code du Portail) → connexion, ou null. */
    fun parseCode(raw: String?): Connection? {
        val value = raw?.trim().orEmpty()
        val index = value.lastIndexOf('#')
        if (index <= 0) return null
        val endpoint = value.substring(0, index)
        val token = value.substring(index + 1)
        return if (ENDPOINT.matches(endpoint) && TOKEN.matches(token)) Connection(endpoint, token) else null
    }

    /** Lien portailass-widget://connect?code=… ouvert depuis le Portail. */
    fun parseLink(uri: Uri?): Connection? {
        if (uri == null || uri.scheme != "portailass-widget" || uri.host != "connect") return null
        return parseCode(uri.getQueryParameter("code"))
    }

    /** Façon d'ouvrir le Portail choisie sur cet appareil. */
    fun openMode(context: Context): PortalApp.Mode =
        PortalApp.Mode.entries.firstOrNull { it.name == prefs(context).getString("open_mode", null) } ?: PortalApp.Mode.PAGE

    fun setOpenMode(context: Context, mode: PortalApp.Mode) {
        prefs(context).edit().putString("open_mode", mode.name).apply()
    }

    /** Véhicule épinglé pour un widget (vide : tous les véhicules du compte). */
    fun vehicle(context: Context, widgetId: Int): String = prefs(context).getString("vehicle_$widgetId", "").orEmpty()

    fun setVehicle(context: Context, widgetId: Int, vehicle: String) {
        prefs(context).edit().putString("vehicle_$widgetId", vehicle.trim().take(60)).apply()
    }

    fun cache(context: Context, widgetId: Int): String? = prefs(context).getString("cache_$widgetId", null)

    fun setCache(context: Context, widgetId: Int, json: String) {
        prefs(context).edit().putString("cache_$widgetId", json).apply()
    }

    fun forget(context: Context, widgetId: Int) {
        prefs(context).edit().remove("vehicle_$widgetId").remove("cache_$widgetId").apply()
    }
}
