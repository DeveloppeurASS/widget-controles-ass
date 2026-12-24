package fr.ambulancesanteservice.widget

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * Ouvre le Portail dans l'application installée (« Portail ASS »), sinon dans le navigateur.
 *
 * Une application installée depuis Chrome ou Samsung Internet porte l'adresse du Portail dans
 * ses informations. Elle ne déclare pas toujours qu'elle ouvre les liens du Portail : on la lance
 * donc comme depuis son icône, en lui donnant la page à afficher.
 */
object PortalApp {
    /** Façons d'ouvrir, de la meilleure à la plus simple. Le choix se règle dans l'app du widget. */
    enum class Mode { PAGE, LINK, ICON }

    fun open(context: Context, url: Uri, preferred: Mode = WidgetConfig.openMode(context)): Boolean {
        val modes = listOf(preferred) + Mode.entries.filter { it != preferred }
        return modes.any { mode -> intentFor(context, url, mode)?.let { start(context, it) } == true } || start(context, view(url))
    }

    fun intentFor(context: Context, url: Uri, mode: Mode): Intent? = when (mode) {
        Mode.PAGE -> icon(context, url)?.let { view(url).setComponent(it) }
        Mode.LINK -> link(context, url)?.let { view(url).setComponent(it) }
        // L'accueil du Portail, exactement comme en touchant l'icône.
        Mode.ICON -> icon(context, url)?.let {
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(it)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
    }

    /** L'icône de l'application dont les informations contiennent l'adresse du Portail. */
    fun icon(context: Context, url: Uri): ComponentName? {
        val host = url.host ?: return null
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(launcher, 0)
            .mapNotNull { it.activityInfo }
            .firstOrNull { it.packageName != context.packageName && belongsTo(context, it.packageName, host) }
            ?.let { ComponentName(it.packageName, it.name) }
    }

    private fun belongsTo(context: Context, packageName: String, host: String): Boolean = try {
        val data = context.packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA).metaData
        data != null && data.keySet().any { key ->
            // Les identifiants numériques de ressources ne sont pas des textes : ignorés.
            @Suppress("DEPRECATION") val value = data.get(key) as? String
            value != null && value.startsWith("https://") && Uri.parse(value).host == host
        }
    } catch (exception: PackageManager.NameNotFoundException) {
        false
    }

    /** L'application qui déclare ouvrir cette adresse sans être un navigateur (qui les ouvre toutes). */
    fun link(context: Context, url: Uri): ComponentName? {
        val browsers = handlers(context, Uri.parse("https://example.com/")).map { it.packageName }.toSet()
        return handlers(context, url).firstOrNull { it.packageName !in browsers && it.packageName != context.packageName }
    }

    // MATCH_ALL : sans lui, Android ne montre que le navigateur par défaut.
    private fun handlers(context: Context, url: Uri): List<ComponentName> =
        context.packageManager
            .queryIntentActivities(Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE), PackageManager.MATCH_ALL)
            .mapNotNull { it.activityInfo }
            .filter { it.exported }
            .map { ComponentName(it.packageName, it.name) }

    private fun view(url: Uri) = Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (exception: ActivityNotFoundException) {
        false
    } catch (exception: SecurityException) {
        false
    }
}
