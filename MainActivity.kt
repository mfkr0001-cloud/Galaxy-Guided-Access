package com.galaxy.guidedaccess

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var selectedAppText: TextView
    private lateinit var serviceStatusText: TextView
    private lateinit var sessionStatusText: TextView

    private val backgroundColor = Color.rgb(16, 19, 34)
    private val cardColor = Color.rgb(27, 32, 54)
    private val accentColor = Color.rgb(139, 124, 255)
    private val textColor = Color.rgb(245, 246, 255)
    private val mutedColor = Color.rgb(174, 180, 204)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.decorView.systemUiVisibility = 0
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        if (::serviceStatusText.isInitialized) refreshStatus()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(backgroundColor)
            isFillViewport = true
        }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(26), dp(22), dp(30))
        }

        val eyebrow = text("GALAXY PROJECT  •  VERSION 1.0", 11, accentColor, true)
        eyebrow.letterSpacing = 0.08f
        page.addView(eyebrow)
        page.addView(text("Guided Access", 30, textColor, true).apply {
            setPadding(0, dp(7), 0, dp(4))
        })
        page.addView(text(
            "Помощник для запуска выбранного приложения и быстрого завершения своего сеанса.",
            14, mutedColor, false
        ))

        val appCard = card()
        appCard.addView(sectionTitle("Выбранное приложение"))
        selectedAppText = text("Приложение не выбрано", 16, textColor, true).apply {
            setPadding(0, dp(8), 0, dp(12))
        }
        appCard.addView(selectedAppText)
        appCard.addView(actionButton("Выбрать приложение") { showAppPicker() })
        page.addView(appCard, matchWrap())

        val sessionCard = card()
        sessionCard.addView(sectionTitle("Сеанс"))
        sessionStatusText = text("Сеанс не запущен", 14, mutedColor, false)
        sessionCard.addView(sessionStatusText)
        val startButton = actionButton("ЗАПУСТИТЬ СЕАНС") { startGuidedSession() }
        startButton.setBackground(roundRect(accentColor, 16))
        startButton.setTextColor(Color.WHITE)
        sessionCard.addView(startButton)
        sessionCard.addView(actionButton("Завершить сеанс в Galaxy") { requestStopSession() })
        page.addView(sessionCard, matchWrap())

        val exitCard = card()
        exitCard.addView(sectionTitle("Быстрый выход"))
        exitCard.addView(text(
            "Во время активного сеанса удерживай одновременно «Громкость +» и «Громкость −» не менее 1,2 секунды. Это завершит сеанс Galaxy без ввода PIN и отправит команду на главный экран, если Android разрешит её выполнить.",
            14, textColor, false
        ))
        exitCard.addView(text(
            "Для этой функции включи службу специальных возможностей Galaxy. Она обрабатывает только две кнопки громкости и только пока сеанс активен; содержимое экрана не читается.",
            12, mutedColor, false
        ).apply { setPadding(0, dp(10), 0, dp(10)) })
        exitCard.addView(actionButton("Открыть специальные возможности") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        serviceStatusText = text("Проверка службы…", 12, mutedColor, false)
        exitCard.addView(serviceStatusText)
        page.addView(exitCard, matchWrap())

        val pinCard = card()
        pinCard.addView(sectionTitle("PIN-код"))
        pinCard.addView(text(
            "PIN защищает кнопку завершения сеанса внутри Galaxy. Он не заменяет системную защиту Android и не блокирует системный выход из закреплённого приложения.",
            13, mutedColor, false
        ))
        pinCard.addView(actionButton(if (SessionStore.hasPin(this)) "Изменить PIN" else "Установить PIN") {
            showSetPinDialog()
        })
        page.addView(pinCard, matchWrap())

        val helpCard = card()
        helpCard.addView(sectionTitle("Системное закрепление Android"))
        helpCard.addView(text(
            "Чтобы закрепить выбранное приложение средствами Android, сначала запусти его, затем открой список недавних приложений, нажми значок приложения и выбери «Закрепить» (название пункта зависит от версии Android и оболочки). Снятие системного закрепления контролирует сам Android; сочетание громкости в этой версии завершает только сеанс Galaxy.",
            13, mutedColor, false
        ))
        helpCard.addView(actionButton("Как закрепить приложение") { showPinningHelp() })
        page.addView(helpCard, matchWrap())

        page.addView(text("Galaxy Guided Access 1.0 • без root • без сбора данных", 11, mutedColor, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })

        scroll.addView(page)
        setContentView(scroll)
        refreshStatus()
    }

    private fun showAppPicker() {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { info ->
                val appPackage = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(packageManager)?.toString() ?: appPackage
                appPackage to label
            }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        if (apps.isEmpty()) {
            Toast.makeText(this, "Не удалось найти приложения", Toast.LENGTH_SHORT).show()
            return
        }

        val labels = apps.map { it.second }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Выбери приложение")
            .setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)) { _, which ->
                val selected = apps[which]
                SessionStore.setSelectedApp(this, selected.first, selected.second)
                refreshStatus()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun startGuidedSession() {
        val targetPackage = SessionStore.selectedPackage(this)
        if (targetPackage.isNullOrBlank()) {
            Toast.makeText(this, "Сначала выбери приложение", Toast.LENGTH_SHORT).show()
            return
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
        if (launchIntent == null) {
            Toast.makeText(this, "Это приложение больше недоступно", Toast.LENGTH_LONG).show()
            return
        }

        if (!isVolumeServiceEnabled()) {
            AlertDialog.Builder(this)
                .setTitle("Нужно включить быстрый выход")
                .setMessage("Включи Galaxy Guided Access в специальных возможностях Android. Без этого сочетание кнопок громкости работать не будет.")
                .setPositiveButton("Открыть настройки") { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNeutralButton("Запустить без сочетания") { _, _ -> launchSelectedApp(launchIntent) }
                .setNegativeButton("Отмена", null)
                .show()
        } else {
            launchSelectedApp(launchIntent)
        }
    }

    private fun launchSelectedApp(intent: Intent) {
        SessionStore.setActive(this, true)
        refreshStatus()
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: Exception) {
            SessionStore.setActive(this, false)
            refreshStatus()
            Toast.makeText(this, "Не удалось открыть приложение", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestStopSession() {
        if (!SessionStore.isActive(this)) {
            Toast.makeText(this, "Активного сеанса нет", Toast.LENGTH_SHORT).show()
            return
        }
        if (!SessionStore.hasPin(this)) {
            SessionStore.setActive(this, false)
            refreshStatus()
            Toast.makeText(this, "Сеанс Galaxy завершён", Toast.LENGTH_SHORT).show()
            return
        }

        val input = EditText(this).apply {
            hint = "PIN-код"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Завершить сеанс")
            .setMessage("Введи PIN-код или используй сочетание кнопок громкости.")
            .setView(input)
            .setPositiveButton("Подтвердить") { _, _ ->
                if (SessionStore.verifyPin(this, input.text.toString())) {
                    SessionStore.setActive(this, false)
                    refreshStatus()
                    Toast.makeText(this, "Сеанс Galaxy завершён", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Неверный PIN", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showSetPinDialog() {
        val input = EditText(this).apply {
            hint = "Новый PIN (4–8 цифр)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Установить PIN")
            .setMessage("PIN защищает кнопку завершения сеанса в приложении Galaxy.")
            .setView(input)
            .setPositiveButton("Сохранить") { _, _ ->
                val pin = input.text.toString()
                if (pin.length in 4..8 && pin.all(Char::isDigit)) {
                    SessionStore.savePin(this, pin)
                    Toast.makeText(this, "PIN сохранён", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Нужно от 4 до 8 цифр", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showPinningHelp() {
        AlertDialog.Builder(this)
            .setTitle("Закрепление приложения")
            .setMessage(
                "1. Проверь в настройках Android, что функция «Закрепление приложения» включена.\n\n" +
                "2. Выбери приложение в Galaxy и нажми «Запустить сеанс».\n\n" +
                "3. Открой экран недавних приложений.\n\n" +
                "4. Нажми значок нужного приложения и выбери «Закрепить», если такой пункт доступен.\n\n" +
                "Android может использовать другие названия меню. Для снятия закрепления следуй подсказке самого Android."
            )
            .setPositiveButton("Понятно", null)
            .show()
    }

    private fun isVolumeServiceEnabled(): Boolean {
        val expected = ComponentName(this, VolumeExitAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun refreshStatus() {
        if (!::selectedAppText.isInitialized) return
        selectedAppText.text = SessionStore.selectedLabel(this) ?: "Приложение не выбрано"
        serviceStatusText.text = if (isVolumeServiceEnabled()) {
            "Служба быстрого выхода включена"
        } else {
            "Служба быстрого выхода выключена"
        }
        sessionStatusText.text = if (SessionStore.isActive(this)) {
            "Сеанс Galaxy активен"
        } else {
            "Сеанс не запущен"
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = roundRect(cardColor, 20)
        val params = LinearLayout.LayoutParams(-1, -2)
        params.topMargin = dp(16)
        layoutParams = params
    }

    private fun sectionTitle(value: String) = text(value, 17, textColor, true).apply {
        setPadding(0, 0, 0, dp(10))
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setLineSpacing(dp(3).toFloat(), 1f)
    }

    private fun actionButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(textColor)
        background = roundRect(Color.rgb(48, 54, 83), 14)
        setPadding(dp(14), dp(7), dp(14), dp(7))
        setOnClickListener { onClick() }
        val params = LinearLayout.LayoutParams(-1, -2)
        params.topMargin = dp(10)
        layoutParams = params
    }

    private fun roundRect(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
