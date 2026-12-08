package fr.ambulancesanteservice.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Réglages du widget, sans bibliothèque externe.
 *  - Ouvert par le bouton du Portail (lien portailass-widget://connect) : connexion directe.
 *  - Ouvert à la pose d'un widget : choix facultatif d'un véhicule.
 *  - Ouvert depuis l'icône : état de la connexion, code à coller, déconnexion.
 */
class SetupActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Pose d'un widget abandonnée : Android le retire.
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) setResult(RESULT_CANCELED, resultIntent())
        build()
        handleLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    private fun handleLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val connection = WidgetConfig.parseLink(intent.data)
        if (connection == null) {
            Toast.makeText(this, "Lien de connexion invalide.", Toast.LENGTH_LONG).show()
            return
        }
        connect(connection)
    }

    private fun connect(connection: WidgetConfig.Connection) {
        WidgetConfig.save(this, connection)
        ControlsWidgetProvider.refreshAll(this)
        refreshStatus()
        Toast.makeText(this, "Widget connecté ✅", Toast.LENGTH_LONG).show()
    }

    private fun refreshStatus() {
        val connection = WidgetConfig.connection(this)
        status.text = if (connection == null) "❌ Pas encore connecté au Portail."
        else "✅ Connecté à ${connection.endpoint.substringAfter("https://").substringBefore('/')}"
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun label(text: String, size: Float = 15f, bold: Boolean = false, color: Int = Color.parseColor("#0F172A")) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(4))
        }

    private fun build() {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }
        column.addView(label("Widget Contrôles", 24f, true))
        column.addView(label("Portail Ambulance Santé & Service", 14f, color = Color.parseColor("#64748B")))
        status = label("", 15f, true)
        column.addView(status)
        refreshStatus()

        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            column.addView(label("Véhicule à afficher (facultatif)", 16f, true))
            column.addView(label("Laisse vide pour voir tous les véhicules du compte. Un compte tablette ne voit que son véhicule.", 13f, color = Color.parseColor("#64748B")))
            val vehicle = EditText(this).apply {
                hint = "ex. A3"
                setText(WidgetConfig.vehicle(this@SetupActivity, widgetId))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            }
            column.addView(vehicle, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            column.addView(Button(this).apply {
                text = "Terminer"
                setOnClickListener {
                    // Nouveau véhicule : l'ancien cache ne vaut plus.
                    WidgetConfig.forget(this@SetupActivity, widgetId)
                    WidgetConfig.setVehicle(this@SetupActivity, widgetId, vehicle.text.toString())
                    sendBroadcast(
                        Intent(this@SetupActivity, ControlsWidgetProvider::class.java)
                            .setAction(ControlsWidgetProvider.ACTION_REFRESH)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId)),
                    )
                    setResult(RESULT_OK, resultIntent())
                    finish()
                }
            })
        }

        column.addView(label("Connexion", 16f, true))
        column.addView(label(
            "1. Sur cet appareil, ouvre le Portail › Contrôles › Widget.\n" +
                "2. Touche « Connecter ce téléphone / cette tablette », puis « Connecter le widget Android ».\n" +
                "Ou copie le code de connexion et colle-le ci-dessous.",
            14f,
        ))
        val code = EditText(this).apply {
            hint = "Code de connexion"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        column.addView(code, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column.addView(Button(this).apply {
            text = "Connecter"
            setOnClickListener {
                val connection = WidgetConfig.parseCode(code.text.toString())
                if (connection == null) Toast.makeText(this@SetupActivity, "Code invalide : recopie-le en entier.", Toast.LENGTH_LONG).show()
                else {
                    code.setText("")
                    connect(connection)
                }
            }
        })

        column.addView(label("Ajouter le widget", 16f, true))
        column.addView(label("Appui long sur l'écran d'accueil › Widgets › « Widget Contrôles ASS ». Sur une tablette, agrandis-le pour voir toutes les procédures.", 14f))

        column.addView(Button(this).apply {
            text = "Déconnecter ce widget du Portail"
            setOnClickListener {
                WidgetConfig.disconnect(this@SetupActivity)
                ControlsWidgetProvider.refreshAll(this@SetupActivity)
                refreshStatus()
            }
        })
        column.addView(label("Pour couper l'accès à distance (appareil perdu), déconnecte-le aussi dans Contrôles › Widget.", 12f, color = Color.parseColor("#64748B")).apply { gravity = Gravity.START })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.WHITE)
            addView(column)
        })
    }
}
