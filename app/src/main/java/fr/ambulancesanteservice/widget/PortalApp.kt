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
 * L'application installée depuis Chrome ou Samsung Internet déclare qu'elle ouvre les adresses
 * du Portail, mais Android donne quand même le lien au navigateur par défaut tant que ce choix
 * n'est pas activé dans les réglages : le widget la désigne donc lui-même.
 */
object PortalApp {
    fun open(context: Context, url: Uri): Boolean {
        val view = Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val app = installedApp(context, url)
        return (app != null && start(context, Intent(view).setComponent(app))) || start(context, view)
    }

    /** L'application qui ouvre cette adresse sans être un navigateur (un navigateur ouvre toutes les adresses). */
    fun installedApp(context: Context, url: Uri): ComponentName? {
        val browsers = handlers(context, Uri.parse("https://example.com/")).map { it.packageName }.toSet()
        val apps = handlers(context, url).filter { it.packageName !in browsers && it.packageName != context.packageName }
        return apps.firstOrNull { it.packageName.contains("webapk") } ?: apps.firstOrNull()
    }

    // MATCH_ALL : sans lui, Android ne montre que le navigateur par défaut.
    private fun handlers(context: Context, url: Uri): List<ComponentName> =
        context.packageManager
            .queryIntentActivities(Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE), PackageManager.MATCH_ALL)
            .mapNotNull { it.activityInfo }
            .filter { it.exported }
            .map { ComponentName(it.packageName, it.name) }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (exception: ActivityNotFoundException) {
        false
    } catch (exception: SecurityException) {
        false
    }
}
