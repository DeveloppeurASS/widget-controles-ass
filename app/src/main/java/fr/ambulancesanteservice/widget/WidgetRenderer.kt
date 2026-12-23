package fr.ambulancesanteservice.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

/**
 * Dessine le widget à partir de la réponse du Portail.
 * Le nombre de lignes suit la taille du widget : quelques-unes sur un
 * téléphone, beaucoup plus sur une tablette. Un seul véhicule (compte
 * tablette ou widget épinglé) : ses procédures. Plusieurs : un véhicule par ligne.
 */
object WidgetRenderer {
    private val OVERDUE = Color.parseColor("#F43F5E")
    private val TODO = Color.parseColor("#F59E0B")
    private val ISSUE = Color.parseColor("#FBBF24")
    private val OK = Color.parseColor("#34D399")
    private val MUTED = Color.parseColor("#94A3B8")
    private val TEXT = Color.WHITE

    private val CATEGORIES = mapOf(
        "vehicle_control" to "Véhicule",
        "pharmacy" to "Pharmacie",
        "hygiene" to "Hygiène",
        "material" to "Matériel",
    )

    /** Taille actuelle du widget (dp) : hauteur en portrait, largeur en paysage minimale. */
    private data class Size(val width: Int, val height: Int)

    private fun size(manager: AppWidgetManager, widgetId: Int): Size {
        val options = manager.getAppWidgetOptions(widgetId)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
        return Size(width, height)
    }

    fun refreshIntent(context: Context, widgetId: Int): PendingIntent {
        val intent = Intent(context, ControlsWidgetProvider::class.java)
            .setAction(ControlsWidgetProvider.ACTION_REFRESH)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
        return PendingIntent.getBroadcast(context, widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun openIntent(context: Context, url: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, OpenPortalActivity::class.java).setData(Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun setupIntent(context: Context, widgetId: Int): PendingIntent {
        val intent = Intent(context, SetupActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 100_000 + widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun baseViews(context: Context, widgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_controls)
        views.removeAllViews(R.id.rows)
        views.setOnClickPendingIntent(R.id.refresh, refreshIntent(context, widgetId))
        for (id in intArrayOf(R.id.action, R.id.actions, R.id.replenish, R.id.replenish_small, R.id.replenish_state)) views.setViewVisibility(id, View.GONE)
        views.setViewVisibility(R.id.subtitle, View.GONE)
        return views
    }

    /** Écran « à connecter » ou « déconnecté » : un appui ouvre les réglages. */
    fun message(context: Context, manager: AppWidgetManager, widgetId: Int, title: String, detail: String) {
        val views = baseViews(context, widgetId)
        views.setTextViewText(R.id.account, "")
        views.setTextViewText(R.id.title, title)
        views.setTextViewText(R.id.subtitle, detail)
        views.setViewVisibility(R.id.subtitle, View.VISIBLE)
        views.setViewVisibility(R.id.counts, View.GONE)
        views.setTextViewText(R.id.footer, "Touchez pour régler le widget")
        views.setOnClickPendingIntent(R.id.root, setupIntent(context, widgetId))
        manager.updateAppWidget(widgetId, views)
    }

    private fun row(context: Context, dot: Int?, title: String, detail: String, detailColor: Int, bold: Boolean): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_row)
        if (dot == null) row.setViewVisibility(R.id.row_dot, View.GONE) else row.setTextColor(R.id.row_dot, dot)
        row.setTextViewText(R.id.row_title, if (bold) android.text.Html.fromHtml("<b>${android.text.TextUtils.htmlEncode(title)}</b>", 0) else title)
        row.setTextViewText(R.id.row_detail, detail)
        row.setTextColor(R.id.row_detail, detailColor)
        return row
    }

    private fun countText(value: Int) = value.toString()

    fun render(context: Context, manager: AppWidgetManager, widgetId: Int, json: String, error: String?) {
        val data = try { JSONObject(json) } catch (exception: Exception) {
            message(context, manager, widgetId, "Réponse illisible", "Mets à jour l'app widget.")
            return
        }
        val views = baseViews(context, widgetId)
        val size = size(manager, widgetId)
        val compact = size.height < 150
        val vehicles = data.optJSONArray("vehicles") ?: JSONArray()
        val totals = data.optJSONObject("totals") ?: JSONObject()
        val single = data.optString("mode") == "vehicle" && vehicles.length() == 1
        val vehicle = if (single) vehicles.getJSONObject(0) else null

        views.setTextViewText(R.id.account, data.optJSONObject("account")?.optString("label").orEmpty())
        views.setViewVisibility(R.id.counts, View.VISIBLE)
        views.setOnClickPendingIntent(R.id.root, openIntent(context, data.optString("url"), widgetId))

        val overdue = vehicle?.optInt("overdue") ?: totals.optInt("overdue")
        val toDo = vehicle?.optInt("toDo") ?: totals.optInt("toDo")
        val issues = vehicle?.optInt("openIssues") ?: totals.optInt("openIssues")
        views.setTextViewText(R.id.overdue_value, countText(overdue))
        views.setTextColor(R.id.overdue_value, if (overdue > 0) OVERDUE else MUTED)
        views.setTextViewText(R.id.todo_value, countText(toDo))
        views.setTextColor(R.id.todo_value, if (toDo > 0) TODO else MUTED)
        views.setTextViewText(R.id.issues_value, countText(issues))
        views.setTextColor(R.id.issues_value, if (issues > 0) ISSUE else MUTED)
        views.setViewVisibility(R.id.issues_pill, if (size.width < 180) View.GONE else View.VISIBLE)

        // Lignes disponibles : environ 26 dp par ligne sous l'en-tête et les compteurs.
        val reserved = if (single) 210 else 160
        // Réappro du jour : ambulances seulement (absent de la réponse pour les autres véhicules).
        val replenishment = vehicle?.optJSONObject("replenishment")
        val replenishmentState = replenishment?.optString("summary").orEmpty()
        val bigButtons = single && !compact && size.height >= 260
        val stateShown = bigButtons && replenishmentState.isNotBlank()
        val maxRows = if (compact) 0 else ((size.height - reserved - if (stateShown) 22 else 0) / 26).coerceIn(0, 16)

        if (vehicle != null) {
            views.setTextViewText(R.id.title, vehicle.optString("label"))
            if (vehicle.optBoolean("unavailable")) {
                views.setTextViewText(R.id.subtitle, "Véhicule indisponible")
                views.setViewVisibility(R.id.subtitle, View.VISIBLE)
            }
            val procedures = vehicle.optJSONArray("procedures") ?: JSONArray()
            if (!compact && procedures.length() == 0) {
                views.addView(R.id.rows, row(context, null, "✓ Tout est à jour", "", OK, true).also { it.setTextColor(R.id.row_title, OK) })
            }
            // Liste trop longue : la dernière ligne sert à « + N autre(s) ».
            val shown = if (procedures.length() > maxRows && maxRows > 1) maxRows - 1 else minOf(procedures.length(), maxRows)
            for (index in 0 until shown) {
                val procedure = procedures.getJSONObject(index)
                val late = procedure.optString("status") == "overdue"
                views.addView(R.id.rows, row(
                    context,
                    if (late) OVERDUE else TODO,
                    procedure.optString("title"),
                    if (late) "En retard" else CATEGORIES[procedure.optString("category")].orEmpty(),
                    if (late) OVERDUE else MUTED,
                    late,
                ))
            }
            if (procedures.length() > shown && maxRows > 1) {
                views.addView(R.id.rows, row(context, null, "+ ${procedures.length() - shown} autre(s)", "", MUTED, false).also { it.setTextColor(R.id.row_title, MUTED) })
            }
            // Gros bouton sur une tablette ou un widget assez haut.
            if (bigButtons) {
                views.setViewVisibility(R.id.actions, View.VISIBLE)
                views.setViewVisibility(R.id.action, View.VISIBLE)
                views.setTextViewText(R.id.action, if (replenishment != null && size.width < 330) "Contrôle ›" else "Faire le contrôle ›")
                views.setOnClickPendingIntent(R.id.action, openIntent(context, vehicle.optString("url"), 200_000 + widgetId))
            }
            if (replenishment != null) {
                // Widget bas : petit bouton à côté du nom du véhicule.
                val button = if (bigButtons) R.id.replenish else R.id.replenish_small
                if (bigButtons || size.width >= 150) views.setViewVisibility(button, View.VISIBLE)
                views.setOnClickPendingIntent(button, openIntent(context, replenishment.optString("url"), 400_000 + widgetId))
            }
            if (stateShown) {
                views.setViewVisibility(R.id.replenish_state, View.VISIBLE)
                views.setTextViewText(R.id.replenish_state, "Réappro : $replenishmentState")
                views.setTextColor(R.id.replenish_state, if (replenishment?.optString("state") == "ready") OK else TEXT)
            }
        } else {
            views.setTextViewText(R.id.title, if (vehicles.length() == 0) "Aucun véhicule" else "${vehicles.length()} véhicules")
            data.optString("notice").takeIf { it.isNotBlank() }?.let {
                views.setTextViewText(R.id.subtitle, it)
                views.setViewVisibility(R.id.subtitle, View.VISIBLE)
            }
            val shown = minOf(vehicles.length(), maxRows)
            for (index in 0 until shown) {
                val item = vehicles.getJSONObject(index)
                val late = item.optInt("overdue")
                val todo = item.optInt("toDo")
                val open = item.optInt("openIssues")
                val parts = mutableListOf<String>()
                if (late > 0) parts += "$late retard"
                if (todo > 0) parts += "$todo à faire"
                if (open > 0) parts += "⚠ $open"
                val label = item.optString("label") + if (item.optBoolean("unavailable")) " · indispo." else ""
                val line = row(
                    context,
                    if (late > 0) OVERDUE else if (todo > 0) TODO else OK,
                    label,
                    if (parts.isEmpty()) "✓" else parts.joinToString("  "),
                    if (late > 0) OVERDUE else if (todo > 0) TODO else OK,
                    late > 0,
                )
                line.setOnClickPendingIntent(R.id.row_root, openIntent(context, item.optString("url"), 300_000 + widgetId * 32 + index))
                views.addView(R.id.rows, line)
            }
        }

        views.setTextViewText(R.id.footer, footer(data.optString("generatedAt"), error))
        views.setTextColor(R.id.footer, if (error == null) MUTED else ISSUE)
        manager.updateAppWidget(widgetId, views)
    }

    private fun footer(generatedAt: String, error: String?): String {
        val time = try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val date = parser.parse(generatedAt.take(19))
            SimpleDateFormat("HH:mm", Locale.FRANCE).format(date!!)
        } catch (exception: Exception) {
            "—"
        }
        return if (error == null) "Mis à jour à $time" else "⚠ $error · données de $time"
    }
}
