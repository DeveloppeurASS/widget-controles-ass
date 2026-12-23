package fr.ambulancesanteservice.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/**
 * Minuteur du widget : toutes les 5 minutes quand l'appareil est allumé.
 * L'alarme ne réveille jamais l'appareil (ELAPSED_REALTIME) : écran éteint,
 * la mise à jour en retard se fait au prochain réveil. Android garde en plus
 * sa propre mise à jour toutes les 30 minutes, qui relance ce minuteur après
 * un redémarrage.
 */
object WidgetRefresh {
    private const val EVERY = 5 * 60_000L
    /** Après l'ouverture du Portail depuis le widget : le temps d'une saisie. */
    const val AFTER_OPEN = 2 * 60_000L
    /** Après un échec : le Wi-Fi ou la 4G met souvent un instant à revenir au réveil. */
    const val AFTER_FAILURE = 60_000L

    private fun intent(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ControlsWidgetProvider::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

    /**
     * (Re)lance le minuteur. À ne pas refaire à chaque passage : Android peut
     * retarder le premier d'un intervalle presque entier.
     */
    fun start(context: Context) {
        alarms(context).setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + EVERY, EVERY,
            intent(context, ControlsWidgetProvider.ACTION_TICK),
        )
    }

    /** Une mise à jour en plus, dans `delay` ms. */
    fun soon(context: Context, delay: Long) {
        alarms(context).set(
            AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + delay,
            intent(context, ControlsWidgetProvider.ACTION_SOON),
        )
    }

    fun stop(context: Context) {
        alarms(context).cancel(intent(context, ControlsWidgetProvider.ACTION_TICK))
        alarms(context).cancel(intent(context, ControlsWidgetProvider.ACTION_SOON))
    }
}
