package app.ancla.blocker

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ancla.R
import app.ancla.domain.formatRemaining
import app.ancla.repository
import app.ancla.ui.AnclaTheme
import app.ancla.ui.Sea
import app.ancla.ui.SeabedScene
import app.ancla.ui.StatusBarIcons
import app.ancla.ui.rememberNow

class BlockActivity : ComponentActivity() {
    private var blockedPackage by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        blockedPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        setContent {
            AnclaTheme {
                // Atrás volvería a la app bloqueada, así que también lleva al inicio.
                BackHandler { goHome() }
                BlockScreen(blockedPackage, appLabel(blockedPackage), onGoHome = ::goHome, onUnblocked = ::finish)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        blockedPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    private fun appLabel(packageName: String): String = try {
        packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    companion object {
        private const val EXTRA_PACKAGE = "package"

        fun intent(context: Context, packageName: String): Intent =
            Intent(context, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_PACKAGE, packageName)
    }
}

@Composable
private fun BlockActivity.BlockScreen(
    packageName: String,
    appName: String,
    onGoHome: () -> Unit,
    onUnblocked: () -> Unit,
) {
    val rules by repository.rules.collectAsStateWithLifecycle(null)
    val now by rememberNow()
    // El que termina más tarde es el que decide cuándo se libera la app.
    val block = rules?.activeBlocks(now)?.filter { it.blocks(packageName) }?.maxByOrNull { it.endsAt }
    val unblocked = rules != null && block == null

    LaunchedEffect(unblocked) {
        if (unblocked) onUnblocked()
    }

    StatusBarIcons(dark = false)
    Box(Modifier.fillMaxSize()) {
        SeabedScene(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(start = 32.dp, end = 32.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.block_title),
                color = Sea.Sand,
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
            )
            if (block != null) {
                Text(
                    stringResource(R.string.block_message, appName),
                    Modifier.padding(top = 32.dp),
                    color = Sea.Foam,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    formatRemaining(block.endsAt - now),
                    color = Color.White,
                    style = MaterialTheme.typography.displayLarge,
                )
                block.name?.let { Text(it, color = Sea.Foam, textAlign = TextAlign.Center) }
            }
            Button(
                onClick = onGoHome,
                modifier = Modifier.padding(top = 32.dp).heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sea.Water, contentColor = Color.White),
            ) { Text(stringResource(R.string.block_go_home), style = MaterialTheme.typography.titleMedium) }
        }
    }
}
