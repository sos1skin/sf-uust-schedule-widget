package ru.uust.vr11.schedule.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ru.uust.vr11.schedule.R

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

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "⚡", fontSize = 14.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.battery_hint_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.battery_hint_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (unrestricted) {
                // Уже настроено — лишнюю кнопку не показываем.
                Text(
                    text = "✓ Ограничений нет",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                TextButton(
                    onClick = {
                        haptics.click()
                        context.openBatterySettings()
                    },
                    contentPadding = PaddingValues(
                        horizontal = 4.dp,
                        vertical = 2.dp,
                    ),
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
