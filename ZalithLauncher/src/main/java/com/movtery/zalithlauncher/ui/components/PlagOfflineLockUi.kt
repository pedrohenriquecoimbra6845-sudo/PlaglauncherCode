/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.tokito.PlagOfflineLock
import com.movtery.zalithlauncher.tokito.PlagTopOnline
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import kotlinx.coroutines.launch

/**
 * Plag Launcher: asks for the password of an offline nickname (to add it, to open it in the list or to launch the game).
 * [check] says if the typed password is right (it can ask the online server, so it is a suspend function).
 */
@Composable
fun OfflineUnlockDialog(
    userName: String,
    onUnlocked: (password: String) -> Unit,
    onCancel: () -> Unit,
    /** The password was set on another device (the server of the Plag checks it) */
    remote: Boolean = false,
    check: suspend (String) -> PlagOfflineLock.Check = { PlagOfflineLock.check(userName, it) }
) {
    var password by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<PlagOfflineLock.Check?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    SimpleAlertDialog(
        title = stringResource(R.string.plag_offline_lock_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        if (remote) R.string.plag_offline_lock_text_remote else R.string.plag_offline_lock_text,
                        userName
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                OfflinePasswordField(
                    value = password,
                    onValueChange = { password = it; result = null },
                    label = stringResource(R.string.tokiauth_password_label),
                    isError = result != null && result != PlagOfflineLock.Check.OK
                )
                when (result) {
                    PlagOfflineLock.Check.WRONG -> Text(
                        text = stringResource(R.string.plag_offline_lock_wrong),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    PlagOfflineLock.Check.WAIT -> Text(
                        text = stringResource(R.string.plag_offline_lock_wait),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Unit
                }
            }
        },
        confirmText = stringResource(R.string.tokiauth_unlock_button),
        onConfirm = {
            if (!busy && password.isNotEmpty()) {
                busy = true
                scope.launch {
                    val checked = runCatching { check(password) }.getOrDefault(PlagOfflineLock.Check.WRONG)
                    busy = false
                    if (checked == PlagOfflineLock.Check.OK) onUnlocked(password) else result = checked
                }
            }
        },
        onCancel = onCancel,
        onDismissRequest = onCancel
    )
}

/**
 * Plag Launcher: sets, changes or removes the password of the offline account that is in use
 * (also for the accounts that were created before the passwords existed).
 */
@Composable
fun OfflinePasswordDialog(
    userName: String,
    onDismiss: () -> Unit
) {
    val hasPassword = remember(userName) { PlagOfflineLock.has(userName) }
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    //the protection of the nickname on other devices: what the server says
    val link by produceState<PlagTopOnline.LockLink?>(null) { value = PlagTopOnline.lockLink() }
    var syncTick by remember { mutableIntStateOf(0) }
    val conflict = remember(syncTick) { PlagTopOnline.hasConflict(userName) }
    val registered = remember(syncTick) { PlagTopOnline.isRegistered(userName) }
    var fixing by remember { mutableStateOf(false) }

    fun currentOk(): Boolean = PlagOfflineLock.check(userName, current) == PlagOfflineLock.Check.OK

    SimpleAlertDialog(
        title = stringResource(R.string.plag_offline_set_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.plag_offline_set_text, userName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                //honest state of the protection between devices
                val statusRes = when {
                    link == null -> null
                    conflict -> R.string.plag_offline_status_conflict
                    link == PlagTopOnline.LockLink.OFF -> R.string.plag_offline_status_off
                    link == PlagTopOnline.LockLink.NO_SERVER -> R.string.plag_offline_status_no_server
                    hasPassword && registered -> R.string.plag_offline_status_ok
                    hasPassword -> R.string.plag_offline_status_waiting
                    else -> null
                }
                statusRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (it == R.string.plag_offline_status_ok) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }
                if (conflict) {
                    TextButton(shape = PlagCorners.buttonShape, onClick = { fixing = true }) {
                        Text(text = stringResource(R.string.plag_offline_status_use_original))
                    }
                }
                if (hasPassword) {
                    OfflinePasswordField(
                        value = current,
                        onValueChange = { current = it; error = null },
                        label = stringResource(R.string.tokiauth_password_current)
                    )
                }
                OfflinePasswordField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = stringResource(R.string.tokiauth_password_label)
                )
                OfflinePasswordField(
                    value = confirm,
                    onValueChange = { confirm = it; error = null },
                    label = stringResource(R.string.tokiauth_password_confirm)
                )
                error?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (hasPassword) {
                    TextButton(
                        shape = PlagCorners.buttonShape,
                        onClick = {
                            if (currentOk()) {
                                PlagOfflineLock.remove(userName)
                                onDismiss()
                            } else {
                                error = R.string.plag_offline_lock_wrong
                            }
                        }
                    ) {
                        Text(text = stringResource(R.string.tokiauth_password_remove))
                    }
                }
            }
        },
        confirmText = stringResource(R.string.generic_confirm),
        onConfirm = {
            when {
                hasPassword && !currentOk() -> error = R.string.plag_offline_lock_wrong
                !PlagOfflineLock.isValidPassword(password) -> error = R.string.tokiauth_password_short
                password != confirm -> error = R.string.tokiauth_password_mismatch
                PlagOfflineLock.set(userName, password) -> onDismiss()
                else -> error = R.string.tokiauth_password_save_failed
            }
        },
        onCancel = onDismiss,
        onDismissRequest = onDismiss
    )

    //the nickname has ANOTHER password on the server: typing the original one makes this device agree with it
    if (fixing) {
        OfflineUnlockDialog(
            userName = userName,
            remote = true,
            check = { PlagTopOnline.verify(userName, it) },
            onUnlocked = { original ->
                PlagOfflineLock.set(userName, original)
                fixing = false
                syncTick++
            },
            onCancel = { fixing = false }
        )
    }
}

/** The nickname is already an offline account of this device (and has no password): offers to use the one that exists */
@Composable
fun OfflineExistsDialog(
    userName: String,
    onUse: () -> Unit,
    onCancel: () -> Unit
) {
    SimpleAlertDialog(
        title = stringResource(R.string.plag_offline_exists_title),
        text = {
            Text(text = stringResource(R.string.plag_offline_exists_text, userName))
        },
        confirmText = stringResource(R.string.plag_offline_exists_use),
        onConfirm = onUse,
        onCancel = onCancel,
        onDismissRequest = onCancel
    )
}

@Composable
private fun OfflinePasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean = false
) {
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = value,
        onValueChange = { onValueChange(it.take(PlagOfflineLock.MAX_LENGTH)) },
        singleLine = true,
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        label = { Text(text = label) }
    )
}
