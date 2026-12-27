package cu.chavito.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cu.chavito.R
import cu.chavito.updates.AppUpdateViewModel
import cu.chavito.updates.UpdateState

@Composable
internal fun UpdateNotification(model: AppUpdateViewModel, state: UpdateState) {
    var show by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { show = true }) {
            Icon(painterResource(R.drawable.ic_notifications), contentDescription = stringResource(R.string.update_notifications))
        }
        if (state is UpdateState.Ready && state.newer == true) {
            Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text(stringResource(R.string.update_notifications)) },
        text = { Column { UpdateStatus(state); UpdateActions(model, state) } },
        confirmButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.recharge_review_close)) } }
    )
}

@Composable
internal fun UpdateStatus(state: UpdateState) {
    val message = when (state) {
        UpdateState.Loading -> stringResource(R.string.update_checking)
        UpdateState.Failed -> stringResource(R.string.update_error)
        is UpdateState.Ready -> when (state.newer) {
            true -> stringResource(R.string.update_available, state.release.tag)
            false -> stringResource(R.string.update_current)
            null -> stringResource(R.string.update_unknown_version, state.release.tag)
        }
    }
    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun UpdateActions(model: AppUpdateViewModel, state: UpdateState) {
    val context = LocalContext.current
    var openFailed by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { model.check() }, enabled = state != UpdateState.Loading) { Text(stringResource(R.string.update_check)) }
        if (state is UpdateState.Ready && state.newer != false) {
            Button(onClick = {
                openFailed = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(state.release.url))) }.isFailure
            }) { Text(stringResource(R.string.update_download)) }
        }
        if (openFailed) Text(stringResource(R.string.update_open_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}
