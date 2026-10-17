package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.CalculatorDatabase
import com.example.data.HistoryEntity
import com.example.math.ExpressionEvaluator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class StandardCalculatorWidgetReceiver : AppWidgetProvider() {

    companion object {
        const val ACTION_CALC_KEY = "com.example.widget.ACTION_STANDARD_CALCULATOR_KEY"
        const val EXTRA_KEY = "calc_key"
        private const val PREFS_NAME = "xancalc_standard_widget_prefs"

        fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val expression = prefs.getString("expr_$appWidgetId", "") ?: ""
            val result = prefs.getString("result_$appWidgetId", "") ?: ""

            val views = RemoteViews(context.packageName, R.layout.widget_standard_calculator)

            // Setup display text
            val displayExpr = if (expression.isEmpty()) "0" else expression
            views.setTextViewText(R.id.tv_widget_expression, displayExpr)

            if (result.isNotEmpty()) {
                views.setTextViewText(R.id.tv_widget_result, "= $result")
                views.setViewVisibility(R.id.tv_widget_result, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.tv_widget_result, View.GONE)
            }

            // Launch full app when clicking display area or brand
            val appIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (expression.isNotEmpty()) {
                    putExtra("load_expression", expression)
                }
            }
            val appPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                appIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_widget_display, appPendingIntent)

            // Wire all calculator keys
            val keyMap = mapOf(
                R.id.btn_widget_ac to "AC",
                R.id.btn_widget_del to "DEL",
                R.id.btn_widget_percent to "%",
                R.id.btn_widget_div to "÷",
                R.id.btn_widget_mul to "×",
                R.id.btn_widget_sub to "-",
                R.id.btn_widget_add to "+",
                R.id.btn_widget_equal to "=",
                R.id.btn_widget_dot to ".",
                R.id.btn_widget_sign to "+/-",
                R.id.btn_widget_0 to "0",
                R.id.btn_widget_1 to "1",
                R.id.btn_widget_2 to "2",
                R.id.btn_widget_3 to "3",
                R.id.btn_widget_4 to "4",
                R.id.btn_widget_5 to "5",
                R.id.btn_widget_6 to "6",
                R.id.btn_widget_7 to "7",
                R.id.btn_widget_8 to "8",
                R.id.btn_widget_9 to "9"
            )

            for ((viewId, keyChar) in keyMap) {
                val intent = Intent(context, StandardCalculatorWidgetReceiver::class.java).apply {
                    action = ACTION_CALC_KEY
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
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (id in appWidgetIds) {
            editor.remove("expr_$id")
            editor.remove("result_$id")
        }
        editor.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CALC_KEY) {
            val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val key = intent.getStringExtra(EXTRA_KEY)
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && key != null) {
                handleKeyPress(context, appWidgetId, key)
            }
        }
    }

    private fun handleKeyPress(context: Context, appWidgetId: Int, key: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var expr = prefs.getString("expr_$appWidgetId", "") ?: ""
        var result = prefs.getString("result_$appWidgetId", "") ?: ""

        when (key) {
            "AC" -> {
                expr = ""
                result = ""
            }
            "DEL" -> {
                if (expr.isNotEmpty()) {
                    expr = expr.dropLast(1)
                    result = calculatePreview(expr)
                } else {
                    result = ""
                }
            }
            "=" -> {
                if (expr.isNotEmpty()) {
                    val evaluated = calculateFinal(expr)
                    if (evaluated != null && evaluated != "Error") {
                        val historyExpr = expr
                        val historyResult = evaluated
                        CoroutineScope(Dispatchers.IO).launch {
                            try {
                                val db = CalculatorDatabase.getDatabase(context)
                                db.historyDao().insertHistory(
                                    HistoryEntity(
                                        expression = historyExpr,
                                        result = historyResult,
                                        type = "STANDARD"
                                    )
                                )
                                db.historyDao().pruneExcessHistory()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }

                        expr = evaluated
                        result = ""
                    } else if (evaluated == "Error") {
                        result = "Error"
                    }
                }
            }
            "+/-" -> {
                expr = toggleSign(expr)
                result = calculatePreview(expr)
            }
            "%" -> {
                if (expr.isNotEmpty() && (expr.last().isDigit() || expr.last() == ')')) {
                    expr += "%"
                    result = calculatePreview(expr)
                }
            }
            "+", "-", "×", "÷" -> {
                val operators = setOf('+', '-', '×', '÷')
                if (expr.isEmpty()) {
                    if (key == "-") {
                        expr = "-"
                    } else {
                        expr = "0$key"
                    }
                } else if (expr.last() in operators) {
                    expr = expr.dropLast(1) + key
                } else {
                    expr += key
                }
                result = calculatePreview(expr)
            }
            "." -> {
                val lastToken = expr.split("+", "-", "×", "÷", "(", ")").lastOrNull() ?: ""
                if (!lastToken.contains(".")) {
                    expr = if (expr.isEmpty() || expr.last() in setOf('+', '-', '×', '÷', '(')) {
                        expr + "0."
                    } else {
                        expr + "."
                    }
                }
            }
            else -> {
                // Digit 0..9
                if (expr == "0") {
                    expr = key
                } else {
                    expr += key
                }
                result = calculatePreview(expr)
            }
        }

        prefs.edit()
            .putString("expr_$appWidgetId", expr)
            .putString("result_$appWidgetId", result)
            .apply()

        val appWidgetManager = AppWidgetManager.getInstance(context)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    private fun calculatePreview(expression: String): String {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return ""
        val lastChar = trimmed.last()
        if (lastChar in setOf('+', '-', '×', '÷', '.')) return ""

        val hasOp = setOf('+', '-', '×', '÷', '%').any { trimmed.contains(it) }
        if (!hasOp) return ""

        return try {
            val eval = ExpressionEvaluator.evaluate(trimmed, isRadians = true)
            formatNumber(eval)
        } catch (e: Throwable) {
            ""
        }
    }

    private fun calculateFinal(expression: String): String? {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val eval = ExpressionEvaluator.evaluate(trimmed, isRadians = true)
            formatNumber(eval)
        } catch (e: Throwable) {
            "Error"
        }
    }

    private fun toggleSign(expr: String): String {
        if (expr.isEmpty()) return "-"
        return if (expr.startsWith("-") && !expr.drop(1).any { it in setOf('+', '-', '×', '÷') }) {
            expr.drop(1)
        } else if (!expr.any { it in setOf('+', '-', '×', '÷') }) {
            "-$expr"
        } else {
            expr
        }
    }

    private fun formatNumber(value: Double): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return if (value > 0) "Infinity" else "-Infinity"
        val rawStr = if (value % 1.0 == 0.0) {
            if (value >= Long.MAX_VALUE.toDouble() || value <= Long.MIN_VALUE.toDouble()) {
                value.toString()
            } else {
                value.toLong().toString()
            }
        } else {
            String.format(Locale.US, "%.6f", value)
                .replace(Regex("0+$"), "")
                .replace(Regex("\\.$"), "")
        }
        return if (rawStr == "-0") "0" else rawStr
    }
}
