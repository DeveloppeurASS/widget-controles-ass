package fr.ambulancesanteservice.widget

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle

/**
 * Passage invisible entre le widget et le Portail : ouvre la page, puis prévoit
 * une mise à jour du widget pour montrer vite ce qui vient d'être fait.
 */
class OpenPortalActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.data?.let { url ->
            WidgetRefresh.soon(this, WidgetRefresh.AFTER_OPEN)
            try {
                startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (exception: ActivityNotFoundException) {
                // Aucun navigateur sur l'appareil : rien à ouvrir.
            }
        }
        finish()
    }
}
