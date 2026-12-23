package fr.ambulancesanteservice.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Widget « Contrôles ». Mis à jour toutes les 5 minutes environ (WidgetRefresh) ;
 * le bouton ↻ le rafraîchit tout de suite.
 */
class ControlsWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "fr.ambulancesanteservice.widget.REFRESH"
        const val ACTION_TICK = "fr.ambulancesanteservice.widget.TICK"
        const val ACTION_SOON = "fr.ambulancesanteservice.widget.SOON"

        /** Rafraîchit tous les widgets posés (après une connexion, par exemple). */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ControlsWidgetProvider::class.java))
            if (ids.isNotEmpty()) refresh(context, ids)
        }

        fun refresh(context: Context, ids: IntArray) {
            context.sendBroadcast(
                Intent(context, ControlsWidgetProvider::class.java)
                    .setAction(ACTION_REFRESH)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: return
            onUpdate(context, AppWidgetManager.getInstance(context), ids)
            return
        }
        if (intent.action == ACTION_TICK || intent.action == ACTION_SOON) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ControlsWidgetProvider::class.java))
            if (ids.isEmpty()) WidgetRefresh.stop(context) else updateAll(context, manager, ids)
            return
        }
        super.onReceive(context, intent)
    }

    /** Demande d'Android (pose, redémarrage, 30 min) ou bouton ↻ : relance aussi le minuteur. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        if (WidgetConfig.connection(context) != null) WidgetRefresh.start(context)
        updateAll(context, manager, appWidgetIds)
    }

    private fun updateAll(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val connection = WidgetConfig.connection(context)
        if (connection == null) {
            for (id in appWidgetIds) {
                WidgetRenderer.message(context, manager, id, "Widget non connecté", "Ouvre le Portail › Contrôles › Widget, puis suis les étapes.")
            }
            return
        }
        // Réseau hors du fil principal ; goAsync laisse jusqu'à ~10 s.
        val pending = goAsync()
        Thread {
            try {
                for (id in appWidgetIds) update(context, manager, id, connection)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun update(context: Context, manager: AppWidgetManager, widgetId: Int, connection: WidgetConfig.Connection) {
        when (val result = ControlsApi.fetch(connection, WidgetConfig.vehicle(context, widgetId))) {
            is ControlsApi.Result.Success -> {
                WidgetConfig.setCache(context, widgetId, result.json)
                WidgetConfig.setState(context, WidgetConfig.STATE_OK)
                WidgetRenderer.render(context, manager, widgetId, result.json, null)
            }
            is ControlsApi.Result.Disconnected -> {
                WidgetConfig.setState(context, result.message)
                WidgetRenderer.message(context, manager, widgetId, "Widget déconnecté", result.message)
            }
            is ControlsApi.Result.Failure -> {
                // Un seul nouvel essai rapide ; ensuite, le rythme normal.
                if (WidgetConfig.state(context) == WidgetConfig.STATE_OK) WidgetRefresh.soon(context, WidgetRefresh.AFTER_FAILURE)
                WidgetConfig.setState(context, result.message)
                val cached = WidgetConfig.cache(context, widgetId)
                if (cached != null) WidgetRenderer.render(context, manager, widgetId, cached, result.message)
                else WidgetRenderer.message(context, manager, widgetId, "Portail injoignable", result.message)
            }
        }
    }

    /** Widget agrandi ou réduit : redessine tout de suite avec les dernières données. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, widgetId: Int, newOptions: Bundle) {
        val cached = WidgetConfig.cache(context, widgetId)
        if (cached != null) WidgetRenderer.render(context, manager, widgetId, cached, null)
        else onUpdate(context, manager, intArrayOf(widgetId))
    }

    /** Dernier widget retiré : plus rien à mettre à jour. */
    override fun onDisabled(context: Context) = WidgetRefresh.stop(context)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) WidgetConfig.forget(context, id)
    }
}
