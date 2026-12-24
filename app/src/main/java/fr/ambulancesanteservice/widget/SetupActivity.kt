package fr.ambulancesanteservice.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Installation guidée, sans bibliothèque externe : une seule étape à l'écran.
 *  1. Pas connecté : retourner sur le Portail et toucher « Connecter ».
 *  2. Connecté (lien portailass-widget://connect) : Android propose tout de
 *     suite d'ajouter le widget ; un gros bouton permet de redemander.
 *  3. Widget posé et données reçues : « C'est bon, ton widget fonctionne ».
 * Ouvert depuis le réglage d'un widget : choix facultatif d'un véhicule.
 */
class SetupActivity : Activity() {

    enum class Step { CONNECT, ADD, CHECKING, PROBLEM, DONE, VEHICLE }

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var shown: Step? = null
    private var shownMessage = ""
    /** Connexion à l'instant : proposer le widget dès que l'écran est au premier plan. */
    private var offerWidget = false
    private var manualHelp = false
    private val handler = Handler(Looper.getMainLooper())
    private val watch = object : Runnable {
        override fun run() {
            show()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readWidgetId(intent)
        // Une rotation recrée l'écran : le lien a déjà été traité.
        if (savedInstanceState == null) handleLink(intent)
        show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readWidgetId(intent)
        handleLink(intent)
        shown = null
        show()
    }

    override fun onResume() {
        super.onResume()
        handler.post(watch)
    }

    override fun onPause() {
        handler.removeCallbacks(watch)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android n'accepte la demande que d'une app au premier plan.
        if (hasFocus && offerWidget) {
            offerWidget = false
            if (currentStep() == Step.ADD) requestWidget()
        }
    }

    private fun readWidgetId(intent: Intent?) {
        widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Pose d'un widget abandonnée : Android le retire.
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) setResult(RESULT_CANCELED, resultIntent())
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    private fun handleLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val connection = WidgetConfig.parseLink(intent.data)
        if (connection == null) {
            Toast.makeText(this, "Lien de connexion invalide. Recommence depuis le Portail.", Toast.LENGTH_LONG).show()
            return
        }
        connect(connection)
    }

    private fun connect(connection: WidgetConfig.Connection) {
        WidgetConfig.save(this, connection)
        offerWidget = true
        ControlsWidgetProvider.refreshAll(this)
    }

    private fun placedWidgets(): IntArray = AppWidgetManager.getInstance(this)
        .getAppWidgetIds(ComponentName(this, ControlsWidgetProvider::class.java))

    private fun currentStep(): Step = when {
        WidgetConfig.connection(this) == null -> Step.CONNECT
        widgetId != AppWidgetManager.INVALID_APPWIDGET_ID -> Step.VEHICLE
        placedWidgets().isEmpty() -> Step.ADD
        else -> when (WidgetConfig.state(this)) {
            "" -> Step.CHECKING
            WidgetConfig.STATE_OK -> Step.DONE
            else -> Step.PROBLEM
        }
    }

    /** Fenêtre « Ajouter le widget » d'Android ; sinon, explication à la main. */
    private fun requestWidget() {
        val manager = AppWidgetManager.getInstance(this)
        val asked = try {
            manager.isRequestPinAppWidgetSupported &&
                manager.requestPinAppWidget(ComponentName(this, ControlsWidgetProvider::class.java), null, null)
        } catch (exception: IllegalStateException) {
            false
        }
        if (!asked) {
            manualHelp = true
            shown = null
            show()
        }
    }

    // ------------------------------------------------------------ Affichage

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: String = "#475569", bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(Color.parseColor(color))
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun bigButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        textSize = 19f
        isAllCaps = false
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.parseColor("#07152B"))
        background = GradientDrawable().apply { setColor(Color.parseColor("#E6FF00")); cornerRadius = dp(16).toFloat() }
        minHeight = dp(64)
        setOnClickListener { action() }
    }

    private fun smallButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        textSize = 14f
        isAllCaps = false
        setTextColor(Color.parseColor("#1D4ED8"))
        setBackgroundColor(Color.TRANSPARENT)
        minHeight = dp(48)
        setOnClickListener { action() }
    }

    private fun show() {
        val step = currentStep()
        val message = if (step == Step.PROBLEM) WidgetConfig.state(this) else ""
        // Rien de neuf : ne pas effacer un texte en cours de saisie.
        if (step == shown && message == shownMessage) return
        shown = step
        shownMessage = message

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }
        fun add(view: View, top: Int = 0) = column.addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(top) })
        fun picture(resource: Int) = column.addView(ImageView(this).apply {
            setImageResource(resource)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(150), dp(150)))
        fun title(value: String) = add(text(value, 26f, "#0F172A", true), 16)

        when (step) {
            Step.CONNECT -> {
                picture(R.drawable.ic_widget)
                title("Retourne sur le Portail")
                add(text("Touche le bouton « Connecter » : le widget se règle tout seul.", 17f))
                add(smallButton("J'ai copié une clé de connexion") { askForCode() }, 24)
            }
            Step.ADD -> {
                picture(R.drawable.ic_add_widget)
                title("Ajoute le widget")
                if (manualHelp) {
                    add(text("Cet appareil ne sait pas l'ajouter tout seul :", 17f))
                    add(text("1. Appuie longtemps sur l'écran d'accueil\n2. Touche « Widgets »\n3. Choisis « Widget Contrôles ASS »", 18f, "#0F172A", true))
                    add(bigButton("Aller à l'écran d'accueil") { goHome() }, 24)
                } else {
                    add(text("Touche le bouton, puis « Ajouter » dans la fenêtre qui s'ouvre.", 17f))
                    add(bigButton("Ajouter le widget") { requestWidget() }, 24)
                    add(smallButton("Rien ne s'ouvre ?") { manualHelp = true; shown = null; show() }, 8)
                }
            }
            Step.CHECKING -> {
                picture(R.drawable.ic_widget)
                title("Vérification…")
                add(text("Le widget est posé. Il va chercher les contrôles du véhicule.", 17f))
            }
            Step.PROBLEM -> {
                picture(R.drawable.ic_widget)
                title("Le widget n'a pas pu se mettre à jour")
                add(text(message, 17f, "#BE123C", true))
                add(bigButton("Réessayer") {
                    WidgetConfig.setState(this, "")
                    ControlsWidgetProvider.refreshAll(this)
                    show()
                }, 24)
                add(text("Toujours pareil ? Vérifie le réseau, ou reconnecte le widget depuis le Portail › Contrôles › Widget.", 14f), 8)
            }
            Step.DONE -> {
                picture(R.drawable.ic_done)
                title("C'est bon, ton widget fonctionne")
                add(text("Il se met à jour tout seul. Sur une tablette, agrandis-le pour voir toutes les procédures.", 17f))
                add(bigButton("Voir l'écran d'accueil") { goHome() }, 24)
                add(smallButton("Le Portail s'ouvre dans le navigateur ?") { chooseOpening() }, 16)
                add(smallButton("Déconnecter ce widget") {
                    WidgetConfig.disconnect(this)
                    ControlsWidgetProvider.refreshAll(this)
                    show()
                }, 24)
            }
            Step.VEHICLE -> {
                picture(R.drawable.ic_widget)
                title("Quel véhicule afficher ?")
                add(text("Laisse vide sur une tablette ou un PDA : son véhicule est déjà choisi.", 17f))
                val vehicle = EditText(this).apply {
                    hint = "ex. A3 (facultatif)"
                    textSize = 20f
                    gravity = Gravity.CENTER
                    setText(WidgetConfig.vehicle(this@SetupActivity, widgetId))
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                }
                add(vehicle, 12)
                add(bigButton("Terminer") {
                    // Nouveau véhicule : l'ancien cache ne vaut plus.
                    WidgetConfig.forget(this, widgetId)
                    WidgetConfig.setVehicle(this, widgetId, vehicle.text.toString())
                    ControlsWidgetProvider.refresh(this, intArrayOf(widgetId))
                    setResult(RESULT_OK, resultIntent())
                    finish()
                }, 24)
            }
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.WHITE)
            isFillViewport = true
            addView(LinearLayout(this@SetupActivity).apply {
                gravity = Gravity.CENTER
                // Sur une tablette, la colonne reste étroite et centrée.
                val width = minOf(resources.displayMetrics.widthPixels, dp(520))
                addView(column, LinearLayout.LayoutParams(width, WRAP_CONTENT))
            })
        })
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Essai sur place des façons d'ouvrir le Portail ; la dernière essayée est gardée. */
    private fun chooseOpening() {
        val endpoint = WidgetConfig.connection(this)?.endpoint ?: return
        val url = Uri.parse(endpoint.removeSuffix("/api/widget/controls") + "/controls")
        val found = PortalApp.icon(this, url) ?: PortalApp.link(this, url)
        if (found == null) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Application du Portail introuvable")
                .setMessage("Ouvre le Portail dans le navigateur, puis menu › Installer l'application.")
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val names = mapOf(
            PortalApp.Mode.PAGE to "Essai 1 : l'application, sur la bonne page",
            PortalApp.Mode.LINK to "Essai 2 : l'application, par son lien",
            PortalApp.Mode.ICON to "Essai 3 : l'application, sur l'accueil",
        )
        val modes = PortalApp.Mode.entries.filter { PortalApp.intentFor(this, url, it) != null }
        val current = WidgetConfig.openMode(this)
        android.app.AlertDialog.Builder(this)
            .setTitle("Garde l'essai qui s'ouvre sans barre d'adresse")
            .setItems(modes.map { names.getValue(it) + if (it == current) "  ✓" else "" }.toTypedArray()) { _, index ->
                WidgetConfig.setOpenMode(this, modes[index])
                PortalApp.open(this, url, modes[index])
            }
            .setNegativeButton("Fermer", null)
            .show()
    }

    private fun askForCode() {
        val code = EditText(this).apply {
            hint = "Clé de connexion"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Colle la clé de connexion")
            .setView(code)
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Connecter") { _, _ ->
                val connection = WidgetConfig.parseCode(code.text.toString())
                if (connection == null) Toast.makeText(this, "Clé invalide : copie-la à nouveau depuis le Portail.", Toast.LENGTH_LONG).show()
                else {
                    connect(connection)
                    show()
                }
            }
            .show()
    }
}
