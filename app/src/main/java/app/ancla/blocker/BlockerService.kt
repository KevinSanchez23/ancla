package app.ancla.blocker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import app.ancla.data.isLaunchable
import app.ancla.data.protectedPackages
import app.ancla.domain.Rules
import app.ancla.repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BlockerService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collecting: Job? = null
    private var rules: Rules? = null
    private var currentApp: String? = null

    override fun onServiceConnected() {
        // Android puede reconectar el mismo servicio sin destruirlo.
        collecting?.cancel()
        collecting = scope.launch {
            launch { repository.rules.collect { rules = it } }
            // Si un horario empieza con la app ya abierta, no llega ningún evento.
            while (true) {
                delay(5_000)
                if (isInUse()) enforce()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val opened = event.packageName?.toString() ?: return
        if (!isScreen(opened, event.className?.toString() ?: return)) return
        currentApp = opened
        enforce()
    }

    private fun enforce() {
        val app = currentApp ?: return
        val blocks = rules?.activeBlocks(System.currentTimeMillis()) ?: return
        if (blocks.none { it.blocks(app) } || app in protectedPackages() || !isLaunchable(app)) return
        startActivity(BlockActivity.intent(this, app))
    }

    /**
     * Distingue abrir una app de sus otras ventanas: al salir, algunas avisan de una ventana interna
     * (YouTube, por su reproductor flotante) y parecería que siguen abiertas.
     */
    private fun isScreen(packageName: String, className: String): Boolean {
        val isActivity = try {
            packageManager.getActivityInfo(ComponentName(packageName, className), 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
        // Las pantallas del sistema, como una llamada entrante, no son visibles para packageManager.
        return isActivity || (!isLaunchable(packageName) && !className.startsWith("android."))
    }

    private fun isInUse(): Boolean =
        getSystemService(PowerManager::class.java).isInteractive &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun isEnabled(context: Context): Boolean =
            context.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
    }
}
