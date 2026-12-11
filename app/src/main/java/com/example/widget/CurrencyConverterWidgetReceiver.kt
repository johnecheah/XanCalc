package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class CurrencyConverterWidgetReceiver : AppWidgetProvider() {

    companion object {
        const val ACTION_CURRENCY_KEY = "com.example.widget.ACTION_CURRENCY_KEY"
        const val ACTION_CURRENCY_SWAP = "com.example.widget.ACTION_CURRENCY_SWAP"
        const val ACTION_CYCLE_FROM = "com.example.widget.ACTION_CYCLE_FROM"
        const val ACTION_CYCLE_TO = "com.example.widget.ACTION_CYCLE_TO"
        const val ACTION_REFRESH_RATES = "com.example.widget.ACTION_REFRESH_RATES"
        const val EXTRA_KEY = "currency_key"

        private const val PREFS_NAME = "xancalc_currency_widget_prefs"
        val POPULAR_CURRENCIES = listOf("SGD", "MYR", "USD", "EUR", "GBP", "JPY", "AUD", "CAD", "CNY", "INR")

        // Modern fallback rates to USD
        val FALLBACK_RATES = mapOf(
            "USD" to 1.0,
            "EUR" to 0.89,
            "GBP" to 0.75,
            "JPY" to 155.0,
            "CAD" to 1.36,
            "AUD" to 1.50,
            "SGD" to 1.3470,
            "MYR" to 4.2954483,
            "CNY" to 7.25,
            "INR" to 83.5
        )

        fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val defaultFrom = prefs.getString("last_from_currency", "SGD") ?: "SGD"
            val defaultTo = prefs.getString("last_to_currency", "MYR") ?: "MYR"
            val input = prefs.getString("input_$appWidgetId", "1") ?: "1"
            val fromCode = prefs.getString("from_$appWidgetId", defaultFrom) ?: defaultFrom
            val toCode = prefs.getString("to_$appWidgetId", defaultTo) ?: defaultTo

            val views = RemoteViews(context.packageName, R.layout.widget_currency_converter)

            // Calculate converted amount
            val fromRate = prefs.getFloat("rate_$fromCode", FALLBACK_RATES[fromCode]?.toFloat() ?: 1.0f).toDouble()
            val toRate = prefs.getFloat("rate_$toCode", FALLBACK_RATES[toCode]?.toFloat() ?: 1.0f).toDouble()

            val inputVal = input.toDoubleOrNull() ?: 0.0
            val valueInUsd = if (fromRate > 0) inputVal / fromRate else inputVal
            val convertedVal = valueInUsd * toRate

            val formattedOutput = formatAmount(convertedVal)
            val exchangeRate = if (fromRate > 0) toRate / fromRate else 1.0
            val rateSummary = "1 $fromCode ≈ ${String.format(Locale.US, "%.4f", exchangeRate)} $toCode"

            views.setTextViewText(R.id.tv_currency_input, input)
            views.setTextViewText(R.id.tv_currency_output, formattedOutput)
            views.setTextViewText(R.id.btn_currency_from, "$fromCode ▼")
            views.setTextViewText(R.id.btn_currency_to, "$toCode ▼")
            views.setTextViewText(R.id.tv_currency_rate, rateSummary)

            // Open full app on header click
            val appIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "CURRENCY")
            }
            val appPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 2000,
                appIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_currency_header, appPendingIntent)

            // Setup action buttons: Swap, Cycle From, Cycle To, Refresh
            views.setOnClickPendingIntent(
                R.id.btn_currency_swap,
                createBroadcastPendingIntent(context, appWidgetId, ACTION_CURRENCY_SWAP, R.id.btn_currency_swap)
            )
            views.setOnClickPendingIntent(
                R.id.btn_currency_from,
                createBroadcastPendingIntent(context, appWidgetId, ACTION_CYCLE_FROM, R.id.btn_currency_from)
            )
            views.setOnClickPendingIntent(
                R.id.btn_currency_to,
                createBroadcastPendingIntent(context, appWidgetId, ACTION_CYCLE_TO, R.id.btn_currency_to)
            )
            views.setOnClickPendingIntent(
                R.id.btn_currency_refresh,
                createBroadcastPendingIntent(context, appWidgetId, ACTION_REFRESH_RATES, R.id.btn_currency_refresh)
            )

            // Setup Keypad clicks
            val keyMap = mapOf(
                R.id.btn_cur_7 to "7",
                R.id.btn_cur_8 to "8",
                R.id.btn_cur_9 to "9",
                R.id.btn_cur_ac to "AC",
                R.id.btn_cur_4 to "4",
                R.id.btn_cur_5 to "5",
                R.id.btn_cur_6 to "6",
                R.id.btn_cur_del to "DEL",
                R.id.btn_cur_1 to "1",
                R.id.btn_cur_2 to "2",
                R.id.btn_cur_3 to "3",
                R.id.btn_cur_00 to "00",
                R.id.btn_cur_0 to "0",
                R.id.btn_cur_dot to ".",
                R.id.btn_cur_plus10 to "+10",
                R.id.btn_cur_plus100 to "+100"
            )

            for ((viewId, keyChar) in keyMap) {
                val intent = Intent(context, CurrencyConverterWidgetReceiver::class.java).apply {
                    action = ACTION_CURRENCY_KEY
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    putExtra(EXTRA_KEY, keyChar)
                }
                val requestCode = (appWidgetId * 1000) + (viewId and 0xFFFF)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(viewId, pendingIntent)
            }

            try {
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (t: Throwable) {
                t.printStackTrace()
            }
        }

        private fun createBroadcastPendingIntent(context: Context, appWidgetId: Int, action: String, viewId: Int): PendingIntent {
            val intent = Intent(context, CurrencyConverterWidgetReceiver::class.java).apply {
                this.action = action
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val requestCode = (appWidgetId * 1000) + (viewId and 0xFFFF)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun formatAmount(value: Double): String {
            if (value.isNaN() || value.isInfinite()) return "0"
            return if (value % 1.0 == 0.0) {
                String.format(Locale.US, "%.0f", value)
            } else {
                String.format(Locale.US, "%.4f", value)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // Redraw immediately with current cached values
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }

        // Ensure hourly background refresh job is scheduled
        MarketDataSync.scheduleHourlyRefresh(context)

        // Hourly background refresh of live exchange rates
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                MarketDataSync.refreshCurrencyData(context, force = false)
            } catch (t: Throwable) {
                t.printStackTrace()
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        MarketDataSync.scheduleHourlyRefresh(context)
        // Immediate initial refresh on widget addition
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                MarketDataSync.refreshCurrencyData(context, force = true)
            } catch (t: Throwable) {
                t.printStackTrace()
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        MarketDataSync.cancelHourlyRefreshIfNoWidgets(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        when (intent.action) {
            ACTION_CURRENCY_KEY -> {
                val key = intent.getStringExtra(EXTRA_KEY) ?: return
                var input = prefs.getString("input_$appWidgetId", "1") ?: "1"
                when (key) {
                    "AC" -> input = "0"
                    "DEL" -> input = if (input.length > 1) input.dropLast(1) else "0"
                    "00" -> if (input != "0" && input.length < 8) input += "00"
                    "." -> if (!input.contains(".")) input += "."
                    "+10" -> {
                        val v = (input.toDoubleOrNull() ?: 0.0) + 10.0
                        input = formatAmount(v)
                    }
                    "+100" -> {
                        val v = (input.toDoubleOrNull() ?: 0.0) + 100.0
                        input = formatAmount(v)
                    }
                    else -> {
                        // 0..9
                        input = if (input == "0") key else if (input.length < 9) input + key else input
                    }
                }
                prefs.edit().putString("input_$appWidgetId", input).apply()
            }
            ACTION_CURRENCY_SWAP -> {
                val defaultFrom = prefs.getString("last_from_currency", "SGD") ?: "SGD"
                val defaultTo = prefs.getString("last_to_currency", "MYR") ?: "MYR"
                val from = prefs.getString("from_$appWidgetId", defaultFrom) ?: defaultFrom
                val to = prefs.getString("to_$appWidgetId", defaultTo) ?: defaultTo
                prefs.edit()
                    .putString("from_$appWidgetId", to)
                    .putString("to_$appWidgetId", from)
                    .putString("last_from_currency", to)
                    .putString("last_to_currency", from)
                    .apply()
                try {
                    context.getSharedPreferences("currency_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putString("last_from_currency", to)
                        .putString("last_to_currency", from)
                        .apply()
                } catch (e: Throwable) {}
            }
            ACTION_CYCLE_FROM -> {
                val defaultFrom = prefs.getString("last_from_currency", "SGD") ?: "SGD"
                val current = prefs.getString("from_$appWidgetId", defaultFrom) ?: defaultFrom
                val idx = POPULAR_CURRENCIES.indexOf(current)
                val next = POPULAR_CURRENCIES[if (idx >= 0) (idx + 1) % POPULAR_CURRENCIES.size else 0]
                prefs.edit()
                    .putString("from_$appWidgetId", next)
                    .putString("last_from_currency", next)
                    .apply()
                try {
                    context.getSharedPreferences("currency_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putString("last_from_currency", next)
                        .apply()
                } catch (e: Throwable) {}
            }
            ACTION_CYCLE_TO -> {
                val defaultTo = prefs.getString("last_to_currency", "MYR") ?: "MYR"
                val current = prefs.getString("to_$appWidgetId", defaultTo) ?: defaultTo
                val idx = POPULAR_CURRENCIES.indexOf(current)
                val next = POPULAR_CURRENCIES[if (idx >= 0) (idx + 1) % POPULAR_CURRENCIES.size else 0]
                prefs.edit()
                    .putString("to_$appWidgetId", next)
                    .putString("last_to_currency", next)
                    .apply()
                try {
                    context.getSharedPreferences("currency_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putString("last_to_currency", next)
                        .apply()
                } catch (e: Throwable) {}
            }
            ACTION_REFRESH_RATES -> {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                try {
                    val quickViews = RemoteViews(context.packageName, R.layout.widget_currency_converter)
                    quickViews.setTextViewText(R.id.btn_currency_refresh, "⟳")
                    appWidgetManager.partiallyUpdateAppWidget(appWidgetId, quickViews)
                } catch (_: Throwable) {}

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val refreshed = MarketDataSync.refreshCurrencyData(context, force = true)
                        withContext(Dispatchers.Main) {
                            try {
                                val msg = if (refreshed) "Currency rates updated" else "Updated with latest rates"
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            } catch (_: Throwable) {}
                        }
                    } catch (t: Throwable) {
                        t.printStackTrace()
                        MarketDataSync.refreshAllWidgetsUI(context)
                    } finally {
                        pendingResult?.finish()
                    }
                }
                return
            }
        }

        val appWidgetManager = AppWidgetManager.getInstance(context)
        updateWidget(context, appWidgetManager, appWidgetId)
    }
}
