/*
 * Mis Podcast - Gestor y reproductor libre de podcasts para Android
 * Copyright (C) 2026 ferlagod
 *
 * Este programa es software libre: puedes redistribuirlo y/o modificarlo
 * bajo los términos de la Licencia Pública General de GNU tal como fue
 * publicada por la Free Software Foundation, ya sea la versión 3 de la
 * Licencia, o (a tu elección) cualquier versión posterior.
 *
 * Este programa se distribuye con la esperanza de que sea útil,
 * pero SIN NINGUNA GARANTÍA; ni siquiera la garantía implícita de
 * COMERCIABILIDAD o IDONEIDAD PARA UN PROPÓSITO PARTICULAR.
 * Consulta la Licencia Pública General de GNU para más detalles.
 *
 * Deberías haber recibido una copia de la Licencia Pública General de GNU
 * junto con este programa. Si no es así, consulta <https://www.gnu.org/licenses/>.
 */

package com.ferlagod.mispodcast.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ferlagod.mispodcast.R
import com.ferlagod.mispodcast.sync.ConnectionDiagnostics
import com.ferlagod.mispodcast.sync.ConnectionDiagnostics.Issue
import com.ferlagod.mispodcast.sync.ConnectionDiagnostics.Status
import com.ferlagod.mispodcast.sync.ConnectionDiagnostics.Step
import com.ferlagod.mispodcast.sync.ServerKind
import com.ferlagod.mispodcast.sync.ServerUrl
import com.ferlagod.mispodcast.sync.TrustedCertificates
import com.ferlagod.mispodcast.ui.theme.AccentGreen
import com.ferlagod.mispodcast.ui.viewmodel.DiagnosticsState
import com.ferlagod.mispodcast.ui.viewmodel.LoginFlowState
import com.ferlagod.mispodcast.util.UiText
import java.security.cert.X509Certificate

/** Acciones del formulario de cuenta (las implementa [com.ferlagod.mispodcast.ui.viewmodel.SettingsViewModel]). */
class NextcloudAccountActions(
    val startLogin: (serverUrl: String, openBrowser: (String) -> Unit) -> Unit,
    val cancelLogin: () -> Unit,
    val test: (kind: ServerKind, serverUrl: String, user: String, password: String) -> Unit,
    val dismissDiagnostics: () -> Unit,
    val trustCertificate: (X509Certificate) -> Unit,
    val importCertificate: (Uri) -> Unit,
    val removeCertificate: (sha256: String) -> Unit,
    val connect: (kind: ServerKind, serverUrl: String, user: String, password: String) -> Unit,
    /** null si no hay ninguna cuenta guardada que olvidar. */
    val disconnect: (() -> Unit)?
)

/**
 * Formulario para conectar la cuenta de sincronización, con las mismas opciones que Mis Notas:
 * Nextcloud/ownCloud (inicio de sesión en el navegador o contraseña de aplicación) o cualquier
 * servidor WebDAV, HTTP solo en la red local, prueba de conexión paso a paso y certificados propios.
 */
@Composable
fun NextcloudAccountForm(
    initialKind: ServerKind,
    initialServerUrl: String,
    initialUsername: String,
    initialPassword: String,
    loginFlow: LoginFlowState,
    diagnostics: DiagnosticsState,
    trustedCerts: List<TrustedCertificates.Info>,
    certMessage: UiText?,
    isConnecting: Boolean,
    actions: NextcloudAccountActions
) {
    val focusManager = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current
    val hasAccount = initialUsername.isNotBlank()

    var kind by rememberSaveable(initialKind) { mutableStateOf(initialKind) }
    var serverUrl by rememberSaveable(initialServerUrl) { mutableStateOf(initialServerUrl.ifBlank { "https://" }) }
    var username by rememberSaveable(initialUsername) { mutableStateOf(initialUsername) }
    var password by rememberSaveable(initialPassword) { mutableStateOf(initialPassword) }
    // Nextcloud: usuario y contraseña de aplicación solo se muestran si el usuario prefiere
    // escribirlos (o ya los tenía).
    var manual by rememberSaveable { mutableStateOf(hasAccount) }
    var passwordVisible by remember { mutableStateOf(false) }
    var showCerts by rememberSaveable { mutableStateOf(false) }

    fun clearMessages() {
        if (diagnostics !is DiagnosticsState.Idle) actions.dismissDiagnostics()
    }

    // Credenciales recibidas del navegador.
    LaunchedEffect(loginFlow) {
        if (loginFlow is LoginFlowState.Done) {
            serverUrl = loginFlow.serverUrl
            username = loginFlow.username
            password = loginFlow.appPassword
        }
    }

    val certLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) actions.importCertificate(uri)
    }

    Column {
        // --- Tipo de servidor ---
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ServerKind.entries.forEachIndexed { index, k ->
                SegmentedButton(
                    selected = kind == k,
                    onClick = {
                        if (kind != k) {
                            kind = k
                            clearMessages()
                            actions.cancelLogin()
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, ServerKind.entries.size)
                ) {
                    Text(
                        stringResource(if (k == ServerKind.NEXTCLOUD) R.string.nc_kind_nextcloud else R.string.nc_kind_webdav),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // --- Dirección ---
        AccountField(
            value = serverUrl,
            onValueChange = { serverUrl = it; clearMessages() },
            label = stringResource(if (kind == ServerKind.NEXTCLOUD) R.string.settings_server_url else R.string.nc_webdav_folder_label),
            placeholder = stringResource(if (kind == ServerKind.NEXTCLOUD) R.string.placeholder_nextcloud_url else R.string.nc_webdav_folder_hint),
            icon = Icons.Filled.Dns,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
        )
        Hint(stringResource(if (kind == ServerKind.NEXTCLOUD) R.string.nc_server_help_nextcloud else R.string.nc_server_help_webdav))
        if (serverUrl.trim().startsWith("http://", ignoreCase = true)) {
            val local = ServerUrl.isLocalHost(ServerUrl.host(serverUrl))
            Hint(
                stringResource(if (local) R.string.nc_http_local_warning else R.string.nc_error_https),
                color = if (local) WarningColor else MaterialTheme.colorScheme.error
            )
        }

        // --- Inicio de sesión en el navegador (solo Nextcloud) ---
        val loggedIn = kind == ServerKind.NEXTCLOUD && loginFlow is LoginFlowState.Done
        if (kind == ServerKind.NEXTCLOUD && !manual) {
            Spacer(Modifier.height(12.dp))
            when (loginFlow) {
                is LoginFlowState.Done -> StatusLine(
                    Icons.Filled.CheckCircle, AccentGreen,
                    stringResource(R.string.login_flow_done, loginFlow.username)
                )
                is LoginFlowState.Waiting, LoginFlowState.Starting -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.login_flow_waiting), style = MaterialTheme.typography.bodySmall)
                    }
                    Row {
                        if (loginFlow is LoginFlowState.Waiting) {
                            TextButton(onClick = { runCatching { uriHandler.openUri(loginFlow.loginUrl) } }) {
                                Text(stringResource(R.string.login_flow_reopen))
                            }
                        }
                        TextButton(onClick = actions.cancelLogin) { Text(stringResource(R.string.cancel)) }
                    }
                }
                else -> {
                    FilledTonalButton(
                        onClick = {
                            focusManager.clearFocus()
                            actions.startLogin(serverUrl) { url -> runCatching { uriHandler.openUri(url) } }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.login_flow_button))
                    }
                    if (loginFlow is LoginFlowState.Error) Hint(loginFlow.message.asString(), color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(onClick = { manual = true; actions.cancelLogin() }) {
                Text(stringResource(R.string.login_flow_manual), style = MaterialTheme.typography.bodySmall)
            }
        }

        // --- Usuario y contraseña ---
        AnimatedVisibility(visible = kind == ServerKind.WEBDAV || manual) {
            Column {
                Spacer(Modifier.height(10.dp))
                AccountField(
                    value = username,
                    onValueChange = { username = it; clearMessages() },
                    label = stringResource(R.string.settings_username),
                    placeholder = stringResource(R.string.placeholder_username),
                    icon = Icons.Filled.Person,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next)
                )
                Spacer(Modifier.height(10.dp))
                AccountField(
                    value = password,
                    onValueChange = { password = it; clearMessages() },
                    label = stringResource(if (kind == ServerKind.NEXTCLOUD) R.string.settings_app_password else R.string.nc_password_label),
                    placeholder = if (kind == ServerKind.NEXTCLOUD) stringResource(R.string.app_password_placeholder) else "",
                    icon = Icons.Filled.Key,
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onTogglePassword = { passwordVisible = !passwordVisible },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                )
                if (kind == ServerKind.NEXTCLOUD) {
                    Hint(stringResource(R.string.nc_app_password_help))
                    TextButton(onClick = { manual = false }) {
                        Text(stringResource(R.string.login_flow_use_browser), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // --- Prueba de conexión ---
        Spacer(Modifier.height(14.dp))
        val canTest = serverUrl.isNotBlank() && serverUrl.trim() != "https://" && username.isNotBlank() && password.isNotBlank()
        OutlinedButton(
            onClick = { focusManager.clearFocus(); actions.test(kind, serverUrl, username, password) },
            enabled = canTest && diagnostics !is DiagnosticsState.Running,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (diagnostics is DiagnosticsState.Running) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.settings_test_connection))
        }
        if (diagnostics is DiagnosticsState.Done) {
            DiagnosticsReport(diagnostics.report, onTrust = {
                actions.trustCertificate(it)
                actions.test(kind, serverUrl, username, password)
            })
        }

        // --- Certificados ---
        TextButton(onClick = { showCerts = !showCerts }) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (trustedCerts.isEmpty()) stringResource(R.string.nc_trusted_certs)
                else stringResource(R.string.nc_trusted_certs_count, trustedCerts.size),
                style = MaterialTheme.typography.bodySmall
            )
        }
        AnimatedVisibility(visible = showCerts) {
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Hint(stringResource(R.string.nc_trusted_certs_desc))
                trustedCerts.forEach { cert ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cnOf(cert.subject), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                TrustedCertificates.formatFingerprint(cert.sha256).take(29) + "…",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { actions.removeCertificate(cert.sha256) }) {
                            Icon(
                                Icons.Filled.RemoveCircleOutline,
                                contentDescription = stringResource(R.string.nc_remove_certificate),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                TextButton(onClick = {
                    certLauncher.launch(arrayOf("application/x-x509-ca-cert", "application/x-pem-file", "application/pkix-cert", "application/octet-stream", "*/*"))
                }) {
                    Text(stringResource(R.string.nc_import_certificate))
                }
                certMessage?.let { Hint(it.asString()) }
            }
        }

        // --- Conectar ---
        Spacer(Modifier.height(12.dp))
        val ready = canTest && (kind == ServerKind.WEBDAV || manual || loggedIn)
        Button(
            onClick = {
                focusManager.clearFocus()
                passwordVisible = false
                actions.connect(kind, serverUrl.trim(), username.trim(), password.trim())
            },
            enabled = ready && !isConnecting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (isConnecting) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.nc_connect), fontWeight = FontWeight.SemiBold)
            }
        }

        actions.disconnect?.let { disconnect ->
            TextButton(onClick = disconnect, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.nc_disconnect), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private val WarningColor = Color(0xFFB7791F)

@Composable
private fun DiagnosticsReport(report: ConnectionDiagnostics.Report, onTrust: (X509Certificate) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            when {
                !report.ok -> stringResource(R.string.diag_summary_failed)
                report.warnings > 0 -> stringResource(R.string.diag_summary_warnings)
                else -> stringResource(R.string.diag_summary_ok)
            },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        report.steps.filter { it.status != Status.SKIPPED || it.step == Step.REACH }.forEach { r ->
            val (icon, tint) = when (r.status) {
                Status.OK -> Icons.Filled.CheckCircle to AccentGreen
                Status.WARNING -> Icons.Filled.Warning to WarningColor
                Status.FAILED -> Icons.Filled.Error to MaterialTheme.colorScheme.error
                Status.SKIPPED -> Icons.Filled.RemoveCircleOutline to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(stringResource(stepTitle(r.step)), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                    r.issue?.let { issue ->
                        Text(
                            stringResource(issueText(issue), r.detail ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        report.untrustedChain?.firstOrNull()?.let { cert ->
            val info = TrustedCertificates.info(cert)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Text(stringResource(R.string.cert_untrusted_title), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(stringResource(R.string.cert_subject, cnOf(info.subject)), style = MaterialTheme.typography.bodySmall)
                if (!info.selfSigned) Text(stringResource(R.string.cert_issuer, cnOf(info.issuer)), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.cert_fingerprint), style = MaterialTheme.typography.bodySmall)
                Text(
                    TrustedCertificates.formatFingerprint(info.sha256),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                )
                Hint(stringResource(R.string.cert_trust_explain))
                // Se confía en el último de la cadena que presenta el servidor: si es autofirmado
                // es el propio certificado; si viene con su CA, la CA (sobrevive a renovaciones).
                val anchor = report.untrustedChain.last()
                TextButton(onClick = { onTrust(anchor) }) { Text(stringResource(R.string.cert_trust_button)) }
            }
        }
    }
}

private fun cnOf(dn: String): String =
    Regex("CN=([^,]+)").find(dn)?.groupValues?.get(1) ?: dn

private fun stepTitle(step: Step): Int = when (step) {
    Step.ADDRESS -> R.string.diag_step_address
    Step.REACH -> R.string.diag_step_reach
    Step.AUTH -> R.string.diag_step_auth
    Step.FOLDER -> R.string.diag_step_folder
    Step.WRITE -> R.string.diag_step_write
    Step.CONDITIONAL -> R.string.diag_step_conditional
}

private fun issueText(issue: Issue): Int = when (issue) {
    Issue.INVALID_URL -> R.string.diag_invalid_url
    Issue.HTTP_NOT_LOCAL -> R.string.nc_error_https
    Issue.HTTP_LOCAL -> R.string.nc_http_local_warning
    Issue.DNS -> R.string.diag_dns
    Issue.UNREACHABLE -> R.string.diag_unreachable
    Issue.TIMEOUT -> R.string.diag_timeout
    Issue.CERT_UNTRUSTED -> R.string.diag_cert_untrusted
    Issue.CERT_HOSTNAME -> R.string.diag_cert_hostname
    Issue.TLS_OTHER -> R.string.diag_tls_other
    Issue.AUTH -> R.string.diag_auth
    Issue.NOT_WEBDAV -> R.string.diag_not_webdav
    Issue.PARENT_MISSING -> R.string.diag_parent_missing
    Issue.HTTP_ERROR -> R.string.diag_http_error
    Issue.NO_ETAG -> R.string.diag_no_etag
    Issue.IF_MATCH_IGNORED -> R.string.diag_if_match_ignored
    Issue.IF_NONE_MATCH_IGNORED -> R.string.diag_if_none_match_ignored
}

@Composable
private fun Hint(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
}

@Composable
private fun StatusLine(icon: ImageVector, tint: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun AccountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: () -> Unit = {},
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder) }) else null,
        leadingIcon = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = onTogglePassword) {
                    Icon(
                        if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(if (passwordVisible) R.string.hide_password else R.string.show_password)
                    )
                }
            }
        } else null,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )
}
