package com.example.widget

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object MarketDataSync {

    const val HOURLY_INTERVAL_MS = 60L * 60L * 1000L
    const val AUTO_REFRESH_MIN_AGE_MS = 30L * 60L * 1000L

    const val CURRENCY_PREFS_NAME = "xancalc_currency_widget_prefs"
    const val GOLD_PREFS_NAME = "xancalc_gold_widget_prefs"

    const val PREF_LAST_RATES_REFRESH_MS = "last_rates_refresh_ms"
    const val PREF_LAST_GOLD_REFRESH_MS = "last_gold_refresh_ms"

    const val HOURLY_JOB_ID = 41001

    private val refreshLock = Any()

    fun scheduleHourlyRefresh(context: Context) {
        try {
            val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val existing = jobScheduler.getPendingJob(HOURLY_JOB_ID)
            if (existing != null && existing.intervalMillis == HOURLY_INTERVAL_MS) {
                return
            }
            val component = ComponentName(context, MarketDataRefreshJobService::class.java)
            val jobInfo = JobInfo.Builder(HOURLY_JOB_ID, component)
                .setPeriodic(HOURLY_INTERVAL_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(false)
                .build()
            jobScheduler.schedule(jobInfo)
        } catch (t: Throwable) {
            t.printStackTrace()
        }
    }

    fun scheduleHourlyRefreshIfWidgetsExist(context: Context) {
        if (hasActiveMarketWidgets(context)) {
            scheduleHourlyRefresh(context)
        }
    }

    fun cancelHourlyRefreshIfNoWidgets(context: Context) {
        try {
            if (!hasActiveMarketWidgets(context)) {
                val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                jobScheduler.cancel(HOURLY_JOB_ID)
            }
        } catch (t: Throwable) {
            t.printStackTrace()
        }
    }

    fun hasActiveMarketWidgets(context: Context): Boolean {
        return try {
            val mgr = AppWidgetManager.getInstance(context)
            val currencyIds = mgr.getAppWidgetIds(ComponentName(context, CurrencyConverterWidgetReceiver::class.java))
            val goldIds = mgr.getAppWidgetIds(ComponentName(context, GoldChartWidgetReceiver::class.java))
            currencyIds.isNotEmpty() || goldIds.isNotEmpty()
        } catch (t: Throwable) {
            false
        }
    }

    fun shouldAutoRefreshRates(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val currPrefs = context.getSharedPreferences(CURRENCY_PREFS_NAME, Context.MODE_PRIVATE)
        val goldPrefs = context.getSharedPreferences(GOLD_PREFS_NAME, Context.MODE_PRIVATE)
        val lastMs = maxOf(
            currPrefs.getLong(PREF_LAST_RATES_REFRESH_MS, 0L),
            goldPrefs.getLong(PREF_LAST_RATES_REFRESH_MS, 0L)
        )
        return lastMs <= 0L || (nowMs - lastMs) >= AUTO_REFRESH_MIN_AGE_MS
    }

    fun shouldAutoRefreshGold(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val goldPrefs = context.getSharedPreferences(GOLD_PREFS_NAME, Context.MODE_PRIVATE)
        val lastMs = goldPrefs.getLong(PREF_LAST_GOLD_REFRESH_MS, 0L)
        return lastMs <= 0L || (nowMs - lastMs) >= AUTO_REFRESH_MIN_AGE_MS
    }

    fun refreshCurrencyData(context: Context, force: Boolean): Boolean {
        synchronized(refreshLock) {
            if (!force && !shouldAutoRefreshRates(context)) {
                refreshAllWidgetsUI(context)
                return false
            }
            val updated = fetchAndSaveCurrencyRates(context)
            refreshAllWidgetsUI(context)
            return updated
        }
    }

    fun refreshGoldAndCurrencyData(context: Context, force: Boolean): Boolean {
        synchronized(refreshLock) {
            if (!force && !shouldAutoRefreshGold(context) && !shouldAutoRefreshRates(context)) {
                refreshAllWidgetsUI(context)
                return false
            }
            val updated = GoldChartWidgetReceiver.fetchLiveGoldData(context)
            refreshAllWidgetsUI(context)
            return updated
        }
    }

    fun fetchAndSaveCurrencyRates(context: Context): Boolean {
        val currPrefs = context.getSharedPreferences(CURRENCY_PREFS_NAME, Context.MODE_PRIVATE)
        val goldPrefs = context.getSharedPreferences(GOLD_PREFS_NAME, Context.MODE_PRIVATE)

        // Primary: open.er-api.com
        try {
            val url = URL("https://open.er-api.com/v6/latest/USD")
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            if (connection.responseCode == 200) {
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                val rateRegex = """"([A-Z]{3})"\s*:\s*([0-9.]+)""".toRegex()
                val matches = rateRegex.findAll(text)
                val currEditor = currPrefs.edit()
                val goldEditor = goldPrefs.edit()
                var count = 0

                for (match in matches) {
                    val code = match.groupValues[1]
                    val rate = match.groupValues[2].toFloatOrNull()
                    if (rate != null && rate > 0f) {
                        currEditor.putFloat("rate_$code", rate)
                        goldEditor.putFloat("rate_$code", rate)
                        count++
                    }
                }
                if (count > 0) {
                    val nowMs = System.currentTimeMillis()
                    currEditor.putLong(PREF_LAST_RATES_REFRESH_MS, nowMs)
                    goldEditor.putLong(PREF_LAST_RATES_REFRESH_MS, nowMs)
                    currEditor.apply()
                    goldEditor.apply()
                    return true
                }
            }
        } catch (t: Throwable) {
            t.printStackTrace()
        }

        // Fallback: api.frankfurter.dev
        try {
            val url = URL("https://api.frankfurter.dev/v1/latest?base=USD")
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            if (connection.responseCode == 200) {
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(text)
                val ratesObj = json.optJSONObject("rates")
                if (ratesObj != null) {
                    val currEditor = currPrefs.edit()
                    val goldEditor = goldPrefs.edit()
                    currEditor.putFloat("rate_USD", 1.0f)
                    goldEditor.putFloat("rate_USD", 1.0f)
                    var count = 1
                    for (code in ratesObj.keys()) {
                        val r = ratesObj.optDouble(code, -1.0).toFloat()
                        if (r > 0f) {
                            currEditor.putFloat("rate_$code", r)
                            goldEditor.putFloat("rate_$code", r)
                            count++
                        }
                    }
                    if (count > 1) {
                        val nowMs = System.currentTimeMillis()
                        currEditor.putLong(PREF_LAST_RATES_REFRESH_MS, nowMs)
                        goldEditor.putLong(PREF_LAST_RATES_REFRESH_MS, nowMs)
                        currEditor.apply()
                        goldEditor.apply()
                        return true
                    }
                }
            }
        } catch (t: Throwable) {
            t.printStackTrace()
        }

        return false
    }

    fun refreshAllWidgetsUI(context: Context) {
        try {
            val mgr = AppWidgetManager.getInstance(context)
            val currencyIds = mgr.getAppWidgetIds(ComponentName(context, CurrencyConverterWidgetReceiver::class.java))
            for (id in currencyIds) {
                CurrencyConverterWidgetReceiver.updateWidget(context, mgr, id)
            }
            val goldIds = mgr.getAppWidgetIds(ComponentName(context, GoldChartWidgetReceiver::class.java))
            for (id in goldIds) {
                GoldChartWidgetReceiver.updateWidget(context, mgr, id)
            }
        } catch (t: Throwable) {
            t.printStackTrace()
        }
    }
}
