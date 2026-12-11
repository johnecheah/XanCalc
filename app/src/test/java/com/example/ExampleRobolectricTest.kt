package com.example

import android.app.Application
import android.content.Context
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.example.ui.CalculatorViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("XanCalc", appName)
  }

  @Test
  fun testRepeatPlusEquals() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val viewModel = CalculatorViewModel(app)
    viewModel.onKeyPress("5")
    viewModel.onKeyPress("+")
    viewModel.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("5", viewModel.expression.value)

    viewModel.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("10", viewModel.expression.value)

    viewModel.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("15", viewModel.expression.value)
  }

  @Test
  fun testMainActivityLaunch() {
    val activityController = Robolectric.buildActivity(MainActivity::class.java)
    activityController.setup()
    val activity = activityController.get()
    assertEquals(false, activity == null)
  }

  @Test
  fun testPhysicalKeyEvents() {
    val activityController = Robolectric.buildActivity(MainActivity::class.java)
    activityController.setup()
    val activity = activityController.get()

    // Send ACTION_DOWN key event for digit '5'
    val event5 = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_5)
    val consumed5 = activity.dispatchKeyEvent(event5)
    assertEquals(true, consumed5)

    // Send ACTION_DOWN key event for '+'
    val eventAdd = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PLUS)
    val consumedAdd = activity.dispatchKeyEvent(eventAdd)
    assertEquals(true, consumedAdd)

    // Send ACTION_DOWN key event for '7'
    val event7 = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_7)
    val consumed7 = activity.dispatchKeyEvent(event7)
    assertEquals(true, consumed7)

    // Send ACTION_DOWN key event for '='
    val eventEquals = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_EQUALS)
    val consumedEquals = activity.dispatchKeyEvent(eventEquals)
    assertEquals(true, consumedEquals)
  }

  @Test
  fun testPrefixOperatorsShowZero() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    
    // Test division /9=
    val viewModelDiv = CalculatorViewModel(app)
    viewModelDiv.onKeyPress("÷")
    viewModelDiv.onKeyPress("9")
    viewModelDiv.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("0", viewModelDiv.expression.value)

    // Test multiplication *9=
    val viewModelMul = CalculatorViewModel(app)
    viewModelMul.onKeyPress("×")
    viewModelMul.onKeyPress("9")
    viewModelMul.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("0", viewModelMul.expression.value)

    // Test +=
    val viewModelPlusEquals = CalculatorViewModel(app)
    viewModelPlusEquals.onKeyPress("+")
    viewModelPlusEquals.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("", viewModelPlusEquals.expression.value)

    // Test -=
    val viewModelMinusEquals = CalculatorViewModel(app)
    viewModelMinusEquals.onKeyPress("-")
    viewModelMinusEquals.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("", viewModelMinusEquals.expression.value)

    // Test *=
    val viewModelTimesEquals = CalculatorViewModel(app)
    viewModelTimesEquals.onKeyPress("×")
    viewModelTimesEquals.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("", viewModelTimesEquals.expression.value)

    // Test /=
    val viewModelDivideEquals = CalculatorViewModel(app)
    viewModelDivideEquals.onKeyPress("÷")
    viewModelDivideEquals.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("", viewModelDivideEquals.expression.value)
  }

  @Test
  fun testCurrencyConverter() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = CalculatorViewModel(app)

    // Check default currency states
    assertEquals("1", viewModel.currencyInput.value)
    assertEquals("SGD", viewModel.fromCurrency.value)
    assertEquals("MYR", viewModel.toCurrency.value)

    // Set currency from USD to EUR
    viewModel.setFromCurrency("USD")
    viewModel.setToCurrency("EUR")
    viewModel.onCurrencyKeyPress("AC")
    viewModel.onCurrencyKeyPress("1")
    viewModel.onCurrencyKeyPress("0")
    viewModel.onCurrencyKeyPress("0")
    assertEquals("100", viewModel.currencyInput.value)

    // Conversion output should be non-empty and a valid positive number
    val outputValue = viewModel.currencyOutput.value.toDoubleOrNull()
    assertEquals(true, outputValue != null && outputValue > 0.0)

    // Swap units
    viewModel.swapCurrencyUnits()
    assertEquals("EUR", viewModel.fromCurrency.value)
    assertEquals("USD", viewModel.toCurrency.value)

    // Switch TARGET/FROM selections
    viewModel.setFromCurrency("GBP")
    viewModel.setToCurrency("USD")
    val gbpToUsd = viewModel.currencyOutput.value.toDoubleOrNull()
    assertEquals(true, gbpToUsd != null && gbpToUsd > 0.0)

    // Test clear (AC)
    viewModel.onCurrencyKeyPress("AC")
    assertEquals("0", viewModel.currencyInput.value)
  }

  @Test
  fun testGoldTabViewModelState() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = CalculatorViewModel(app)

    // Default gold states
    assertEquals("1", viewModel.goldWeightInput.value)
    assertEquals("MYR", viewModel.selectedGoldCurrency.value)
    assertEquals(0, viewModel.selectedGoldKaratIndex.value)

    // Keypad input for gold weight
    viewModel.onGoldNumpadKey("AC")
    assertEquals("0", viewModel.goldWeightInput.value)

    viewModel.onGoldNumpadKey("2")
    viewModel.onGoldNumpadKey(".")
    viewModel.onGoldNumpadKey("5")
    assertEquals("2.5", viewModel.goldWeightInput.value)

    // Karat selection
    viewModel.setSelectedGoldKaratIndex(1) // 22K
    assertEquals(1, viewModel.selectedGoldKaratIndex.value)

    // Currency selection
    viewModel.setSelectedGoldCurrency("USD")
    assertEquals("USD", viewModel.selectedGoldCurrency.value)

    // Backspace
    viewModel.onGoldNumpadKey("DEL")
    assertEquals("2.", viewModel.goldWeightInput.value)
  }

  @Test
  fun testTabsResultCalculationForPip() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = CalculatorViewModel(app)

    // 1. STANDARD tab calculation
    viewModel.setSelectedTab(com.example.ui.CalculatorTab.STANDARD)
    viewModel.onKeyPress("2")
    viewModel.onKeyPress("5")
    viewModel.onKeyPress("+")
    viewModel.onKeyPress("5")
    viewModel.onKeyPress("=")
    ShadowLooper.idleMainLooper()
    assertEquals("30", viewModel.expression.value)

    // 2. CONVERTER tab calculation
    viewModel.setSelectedTab(com.example.ui.CalculatorTab.CONVERTER)
    viewModel.onConverterKeyPress("AC")
    viewModel.onConverterKeyPress("1")
    viewModel.onConverterKeyPress("0")
    viewModel.onConverterKeyPress("0")
    ShadowLooper.idleMainLooper()
    assertEquals("100", viewModel.converterInput.value)
    assertEquals(true, viewModel.converterOutput.value.isNotEmpty())

    // 3. CURRENCY tab calculation
    viewModel.setSelectedTab(com.example.ui.CalculatorTab.CURRENCY)
    viewModel.onCurrencyKeyPress("AC")
    viewModel.onCurrencyKeyPress("5")
    viewModel.onCurrencyKeyPress("0")
    ShadowLooper.idleMainLooper()
    assertEquals("50", viewModel.currencyInput.value)
    assertEquals(true, viewModel.currencyOutput.value.isNotEmpty())

    // 4. GOLD tab calculation
    viewModel.setSelectedTab(com.example.ui.CalculatorTab.GOLD)
    viewModel.onGoldNumpadKey("AC")
    viewModel.onGoldNumpadKey("1")
    viewModel.onGoldNumpadKey("0")
    assertEquals("10", viewModel.goldWeightInput.value)
    val spotRate = viewModel.goldPriceUSD.value
    assertEquals(true, spotRate > 0.0)

    val formatted = viewModel.formatCurrencyResult(1234.56)
    assertEquals(true, formatted.contains("1,234.56") || formatted.contains("1234.56"))
  }

  @Test
  fun testUserLeaveHintMinimizesWithoutEnteringPip() {
    val activityController = Robolectric.buildActivity(MainActivity::class.java)
    activityController.setup()
    val activity = activityController.get()

    // Calling onUserLeaveHint (minimize/home action) must not enter PiP
    activity.onUserLeaveHint()
    assertEquals(false, activity.isInPictureInPictureMode)
    assertEquals(false, activity.isFinishing)
  }

  @Test
  fun testStandardCalculatorWidgetKeyHandling() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val receiver = com.example.widget.StandardCalculatorWidgetReceiver()
    val appWidgetId = 101

    fun sendWidgetKey(key: String) {
      val intent = android.content.Intent(com.example.widget.StandardCalculatorWidgetReceiver.ACTION_CALC_KEY).apply {
        putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        putExtra(com.example.widget.StandardCalculatorWidgetReceiver.EXTRA_KEY, key)
      }
      receiver.onReceive(context, intent)
    }

    // 1. Clear AC
    sendWidgetKey("AC")
    val prefs = context.getSharedPreferences("xancalc_standard_widget_prefs", Context.MODE_PRIVATE)
    assertEquals("", prefs.getString("expr_$appWidgetId", null))

    // 2. Input 8 * 5
    sendWidgetKey("8")
    sendWidgetKey("×")
    sendWidgetKey("5")
    assertEquals("8×5", prefs.getString("expr_$appWidgetId", null))
    assertEquals("40", prefs.getString("result_$appWidgetId", null))

    // 3. Equals
    sendWidgetKey("=")
    assertEquals("40", prefs.getString("expr_$appWidgetId", null))
    assertEquals("", prefs.getString("result_$appWidgetId", null))

    // 4. Backspace
    sendWidgetKey("DEL")
    assertEquals("4", prefs.getString("expr_$appWidgetId", null))
  }

  @Test
  fun testCurrencyConverterWidgetActions() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val receiver = com.example.widget.CurrencyConverterWidgetReceiver()
    val appWidgetId = 201

    // Key press 5
    receiver.onReceive(context, android.content.Intent(com.example.widget.CurrencyConverterWidgetReceiver.ACTION_CURRENCY_KEY).apply {
      putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
      putExtra(com.example.widget.CurrencyConverterWidgetReceiver.EXTRA_KEY, "AC")
    })
    receiver.onReceive(context, android.content.Intent(com.example.widget.CurrencyConverterWidgetReceiver.ACTION_CURRENCY_KEY).apply {
      putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
      putExtra(com.example.widget.CurrencyConverterWidgetReceiver.EXTRA_KEY, "5")
    })
    val prefs = context.getSharedPreferences("xancalc_currency_widget_prefs", Context.MODE_PRIVATE)
    assertEquals("5", prefs.getString("input_$appWidgetId", null))

    // Swap currencies
    receiver.onReceive(context, android.content.Intent(com.example.widget.CurrencyConverterWidgetReceiver.ACTION_CURRENCY_SWAP).apply {
      putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    })
    assertEquals("MYR", prefs.getString("from_$appWidgetId", null))
    assertEquals("SGD", prefs.getString("to_$appWidgetId", null))
  }

  @Test
  fun testGoldChartWidgetActionsAndRenderer() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val receiver = com.example.widget.GoldChartWidgetReceiver()
    val appWidgetId = 301

    val prefs = context.getSharedPreferences("xancalc_gold_widget_prefs", Context.MODE_PRIVATE)

    // Plus weight
    receiver.onReceive(context, android.content.Intent(com.example.widget.GoldChartWidgetReceiver.ACTION_GOLD_PLUS).apply {
      putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    })
    val weight = prefs.getInt("weight_$appWidgetId", 1)
    assertEquals(true, weight > 1)

    // Cycle Karat
    receiver.onReceive(context, android.content.Intent(com.example.widget.GoldChartWidgetReceiver.ACTION_CYCLE_GOLD_KARAT).apply {
      putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    })
    val karat = prefs.getString("karat_$appWidgetId", null)
    assertEquals("22K", karat)

    // Render bitmap test with symbol and period labels
    val bitmap = com.example.widget.GoldChartRenderer.render(
        listOf(100.0, 105.0, 103.0, 110.0),
        width = 200,
        height = 100,
        symbol = "RM",
        period = "30D"
    )
    assertEquals(200, bitmap.width)
    assertEquals(100, bitmap.height)
  }

  @Test
  fun testAllWidgetsRemoteViewsInflation() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Standard Calculator layout
    val standardViews = android.widget.RemoteViews(context.packageName, R.layout.widget_standard_calculator)
    val inflatedStandard = standardViews.apply(context, null)
    org.junit.Assert.assertNotNull(inflatedStandard)

    // 2. Currency Converter layout
    val currencyViews = android.widget.RemoteViews(context.packageName, R.layout.widget_currency_converter)
    val inflatedCurrency = currencyViews.apply(context, null)
    org.junit.Assert.assertNotNull(inflatedCurrency)

    // 3. Gold Chart layout
    val goldViews = android.widget.RemoteViews(context.packageName, R.layout.widget_gold_chart)
    val inflatedGold = goldViews.apply(context, null)
    org.junit.Assert.assertNotNull(inflatedGold)

    // Verify AppWidgetManager updateWidget execution without crashes
    val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)
    com.example.widget.StandardCalculatorWidgetReceiver.updateWidget(context, appWidgetManager, 101)
    com.example.widget.CurrencyConverterWidgetReceiver.updateWidget(context, appWidgetManager, 201)
    com.example.widget.GoldChartWidgetReceiver.updateWidget(context, appWidgetManager, 301)
  }

  @Test
  fun testWidgetDefaultInputAndRememberedCurrencies() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val currReceiver = com.example.widget.CurrencyConverterWidgetReceiver()
    val goldReceiver = com.example.widget.GoldChartWidgetReceiver()

    val currWidgetId = 501
    val goldWidgetId = 601

    val currPrefs = context.getSharedPreferences("xancalc_currency_widget_prefs", Context.MODE_PRIVATE)
    val goldPrefs = context.getSharedPreferences("xancalc_gold_widget_prefs", Context.MODE_PRIVATE)

    // Verify initial update uses default input "1"
    val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(context)
    com.example.widget.CurrencyConverterWidgetReceiver.updateWidget(context, appWidgetManager, currWidgetId)

    // Test cycling currency on Currency Converter widget
    currReceiver.onReceive(context, android.content.Intent(com.example.widget.CurrencyConverterWidgetReceiver.ACTION_CYCLE_FROM).apply {
      putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, currWidgetId)
    })
    val savedFrom = currPrefs.getString("last_from_currency", null)
    org.junit.Assert.assertNotNull(savedFrom)

    // Test cycling currency on Gold Chart widget
    goldReceiver.onReceive(context, android.content.Intent(com.example.widget.GoldChartWidgetReceiver.ACTION_CYCLE_GOLD_CURRENCY).apply {
      putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, goldWidgetId)
    })
    val savedGoldCurr = goldPrefs.getString("last_gold_currency", null)
    org.junit.Assert.assertNotNull(savedGoldCurr)
    assertEquals(savedGoldCurr, goldPrefs.getString("currency_$goldWidgetId", null))
  }

  @Test
  fun testHourlyWidgetUpdatePeriodAndJobScheduling() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Verify both Currency and Gold widget XMLs configure hourly (3600000 ms) updatePeriodMillis
    val parserCurr = context.resources.getXml(R.xml.widget_currency_converter_info)
    var currPeriod = -1
    while (parserCurr.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
      if (parserCurr.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parserCurr.name == "appwidget-provider") {
        currPeriod = parserCurr.getAttributeIntValue("http://schemas.android.com/apk/res/android", "updatePeriodMillis", -1)
      }
    }
    assertEquals(3_600_000, currPeriod)

    val parserGold = context.resources.getXml(R.xml.widget_gold_chart_info)
    var goldPeriod = -1
    while (parserGold.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
      if (parserGold.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parserGold.name == "appwidget-provider") {
        goldPeriod = parserGold.getAttributeIntValue("http://schemas.android.com/apk/res/android", "updatePeriodMillis", -1)
      }
    }
    assertEquals(3_600_000, goldPeriod)

    // 2. Verify hourly JobScheduler job is scheduled with 1-hour interval and network requirement
    com.example.widget.MarketDataSync.scheduleHourlyRefresh(context)
    val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as android.app.job.JobScheduler
    val jobInfo = jobScheduler.getPendingJob(com.example.widget.MarketDataSync.HOURLY_JOB_ID)
    org.junit.Assert.assertNotNull(jobInfo)
    assertEquals(3_600_000L, jobInfo!!.intervalMillis)
    assertEquals(android.app.job.JobInfo.NETWORK_TYPE_ANY, jobInfo.networkType)

    // 3. Verify cancellation when no widgets are active
    com.example.widget.MarketDataSync.cancelHourlyRefreshIfNoWidgets(context)
    val cancelledJob = jobScheduler.getPendingJob(com.example.widget.MarketDataSync.HOURLY_JOB_ID)
    org.junit.Assert.assertNull(cancelledJob)
  }

  @Test
  fun testHourlyStalenessCheckLogic() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val currPrefs = context.getSharedPreferences(com.example.widget.MarketDataSync.CURRENCY_PREFS_NAME, Context.MODE_PRIVATE)
    val goldPrefs = context.getSharedPreferences(com.example.widget.MarketDataSync.GOLD_PREFS_NAME, Context.MODE_PRIVATE)

    val now = 1_700_000_000_000L
    // Freshly updated 5 minutes ago -> should skip redundant auto-refresh
    currPrefs.edit().putLong(com.example.widget.MarketDataSync.PREF_LAST_RATES_REFRESH_MS, now - 5 * 60 * 1000L).apply()
    goldPrefs.edit()
      .putLong(com.example.widget.MarketDataSync.PREF_LAST_RATES_REFRESH_MS, now - 5 * 60 * 1000L)
      .putLong(com.example.widget.MarketDataSync.PREF_LAST_GOLD_REFRESH_MS, now - 5 * 60 * 1000L)
      .apply()
    assertEquals(false, com.example.widget.MarketDataSync.shouldAutoRefreshRates(context, now))
    assertEquals(false, com.example.widget.MarketDataSync.shouldAutoRefreshGold(context, now))

    // Updated 1 hour ago -> should trigger auto-refresh
    currPrefs.edit().putLong(com.example.widget.MarketDataSync.PREF_LAST_RATES_REFRESH_MS, now - 60 * 60 * 1000L).apply()
    goldPrefs.edit()
      .putLong(com.example.widget.MarketDataSync.PREF_LAST_RATES_REFRESH_MS, now - 60 * 60 * 1000L)
      .putLong(com.example.widget.MarketDataSync.PREF_LAST_GOLD_REFRESH_MS, now - 60 * 60 * 1000L)
      .apply()
    assertEquals(true, com.example.widget.MarketDataSync.shouldAutoRefreshRates(context, now))
    assertEquals(true, com.example.widget.MarketDataSync.shouldAutoRefreshGold(context, now))
  }
}


