package app.ancla.data

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(val packageName: String, val label: String, val icon: ImageBitmap)

/** Apps que nunca se bloquean: Ancla, Teléfono, Ajustes, la pantalla de inicio y los teclados. */
fun Context.protectedPackages(): Set<String> {
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return setOfNotNull(
        packageName,
        getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
        packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName,
        packageManager.resolveActivity(home, 0)?.activityInfo?.packageName,
    ) + getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
}

/** Reloj y Contactos: se permiten de entrada para no tapar una alarma. */
fun Context.suggestedAllowedPackages(): Set<String> = listOf(
    Intent(AlarmClock.ACTION_SHOW_ALARMS),
    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS),
).flatMapTo(mutableSetOf()) { intent ->
    packageManager.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }
}

/** Distingue las apps de las ventanas del sistema (llamada entrante, permisos, volumen). */
fun Context.isLaunchable(packageName: String): Boolean {
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
    return packageManager.queryIntentActivities(launcher, 0).isNotEmpty()
}

suspend fun Context.loadBlockableApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
    val protected = protectedPackages()
    val iconSize = (40 * resources.displayMetrics.density).toInt()
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    packageManager.queryIntentActivities(launcher, 0)
        .distinctBy { it.activityInfo.packageName }
        .filter { it.activityInfo.packageName !in protected }
        .map {
            InstalledApp(
                packageName = it.activityInfo.packageName,
                label = it.activityInfo.applicationInfo.loadLabel(packageManager).toString(),
                icon = it.loadIcon(packageManager).toBitmap(iconSize, iconSize).asImageBitmap(),
            )
        }
        .sortedBy { it.label.lowercase() }
}
