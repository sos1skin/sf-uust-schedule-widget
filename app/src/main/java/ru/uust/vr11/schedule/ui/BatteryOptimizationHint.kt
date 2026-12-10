package ru.uust.vr11.schedule.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ru.uust.vr11.schedule.R
import ru.uust.vr11.schedule.ui.glass.GlassButton
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.glass.GlassText

/**
 * Подсказка про энергосбережение.
 *
 * Виджет переключается по звонкам через локальный будильник, но жёсткое
 * ограничение фоновой работы (`PowerManager.isIgnoringBatteryOptimizations`)
 * может отложить срабатывание. Кнопка ведёт прямо в системный список, где
 * приложению выбирается режим «Без ограничений».
 *
 * Статус перечитывается на `ON_RESUME`: пользователь возвращается из системных
 * настроек, и подсказка сразу меняется на «Ограничений нет».
 */
@Composable
fun BatteryOptimizationHint(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var unrestricted by remember { mutableStateOf(context.isIgnoringBatteryOptimizations()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                unrestricted = context.isIgnoringBatteryOptimizations()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Карточка уровня CARD: в Material 3 это прежняя заливка, в Liquid Glass —
    // стеклянная поверхность с теми же параметрами, что и остальные карточки.
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = MaterialTheme.colorScheme.secondaryContainer,
        contentPadding = 0.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "⚡", fontSize = 14.sp)
                Spacer(modifier = Modifier.width(6.dp))
                GlassText(
                    text = stringResource(R.string.battery_hint_title),
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            GlassSubText(
                text = stringResource(R.string.battery_hint_text),
                style = MaterialTheme.typography.bodySmall,
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (unrestricted) {
                // Уже настроено — лишнюю кнопку не показываем.
                GlassText(
                    text = "✓ Ограничений нет",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                GlassButton(
                    onClick = {
                        haptics.click()
                        context.openBatterySettings()
                    },
                    horizontalPadding = 8.dp,
                    verticalPadding = 4.dp,
                ) {
                    Text(stringResource(R.string.battery_hint_action))
                }
            }
        }
    }
}

/** Стоит ли приложение в списке исключений энергосбережения. */
private fun Context.isIgnoringBatteryOptimizations(): Boolean {
    val manager = getSystemService(PowerManager::class.java) ?: return false
    return runCatching { manager.isIgnoringBatteryOptimizations(packageName) }.getOrDefault(false)
}

/**
 * Открывает настройки батареи.
 *
 * На разных прошивках нужный экран называется по-разному, поэтому пробуем
 * по очереди: общий список оптимизации, затем карточка приложения — второй
 * вариант есть всегда, даже если первый экран производитель переименовал.
 */
private fun Context.openBatterySettings() {
    val candidates = listOf(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ),
    )

    candidates.forEach { intent ->
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { startActivity(intent) }.isSuccess) return
    }
}
