package app.ancla.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ancla.R
import app.ancla.data.InstalledApp
import app.ancla.data.loadBlockableApps
import app.ancla.repository
import app.ancla.ui.StatusBarIcons
import kotlinx.coroutines.launch

@Composable
fun AppsScreen(onBack: () -> Unit) {
    val repository = LocalContext.current.repository
    val scope = rememberCoroutineScope()
    val blocked by repository.blockedPackages.collectAsStateWithLifecycle(emptySet())
    AppPicker(
        title = stringResource(R.string.apps_title),
        selected = blocked,
        onToggle = { app, checked -> scope.launch { repository.setBlocked(app, checked) } },
        onBack = onBack,
    )
}

@Composable
fun AppPicker(
    title: String,
    selected: Set<String>,
    onToggle: (packageName: String, checked: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    StatusBarIcons(dark = false)
    val apps by produceState<List<InstalledApp>?>(null) { value = context.loadBlockableApps() }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            TextButton(onClick = onBack, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.back)) }
            Text(
                title,
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(stringResource(R.string.apps_always_available), Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            val loaded = apps
            if (loaded == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(loaded, key = { it.packageName }) { app ->
                        val checked = app.packageName in selected
                        ListItem(
                            headlineContent = { Text(app.label) },
                            leadingContent = { Image(app.icon, contentDescription = null, Modifier.size(40.dp)) },
                            trailingContent = { Checkbox(checked, onCheckedChange = null) },
                            modifier = Modifier.toggleable(checked, role = Role.Checkbox) {
                                onToggle(app.packageName, it)
                            },
                        )
                    }
                }
            }
        }
    }
}
