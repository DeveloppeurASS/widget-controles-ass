package fr.ambulancesanteservice.widget

import android.app.Activity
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
            PortalApp.open(this, url)
        }
        finish()
    }
}
