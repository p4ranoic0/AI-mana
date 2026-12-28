package com.henrrygarcia.aimana

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.navigation.NavHostController
import com.henrrygarcia.aimana.core.*
import com.henrrygarcia.aimana.core.DisplayMode as UsageDisplayMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

@Composable internal fun SettingsScreen(state: AppState, choose: () -> Unit, disconnect: () -> Unit, changeMode: (UsageDisplayMode) -> Unit,
                                        changeTheme: (String) -> Unit, model: AppModel) {
    val context=LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = CardPadding, vertical = Space.l),
        verticalArrangement = Arrangement.spacedBy(Space.l)) {
        Text(stringResource(R.string.settings),style=MaterialTheme.typography.headlineMedium)
        SectionTitle(stringResource(R.string.your_computer))
        SoftCard(Modifier.fillMaxWidth()) {
            Text(state.fileName?.let { stringResource(R.string.connected_file, it) }
                ?: stringResource(if (state.demo) R.string.demo_label else R.string.no_file_connected), fontWeight = FontWeight.SemiBold)
            Caption(stringResource(R.string.settings_hint))
            Button(onClick=choose){Text(stringResource(if(state.uri==null)R.string.choose_file else R.string.pick_again))}
            if(state.uri!=null) TextButton(onClick=disconnect){Text(stringResource(R.string.disconnect),color=statusInk(QuotaStatus.CRITICAL))}
            if(state.fileError) Text(stringResource(R.string.file_access),color=statusInk(QuotaStatus.CRITICAL))
        }
        DirectSection(state, DirectProvider.CLAUDE, model)
        DirectSection(state, DirectProvider.CODEX, model)
        MoreProvidersSection(state, model)
        SectionTitle(stringResource(R.string.display_title))
        SoftCard(Modifier.fillMaxWidth()) {
            ModeToggle(state,changeMode)
            Caption(stringResource(R.string.warning_description))
        }
        SectionTitle(stringResource(R.string.appearance))
        SoftCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.theme),fontWeight=FontWeight.SemiBold)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("system" to R.string.system,"light" to R.string.light,"dark" to R.string.dark).forEach { (value,label)->
                    FilterChip(selected=state.theme==value,onClick={changeTheme(value)},label={Text(stringResource(label))})
                }
            }
        }
        SectionTitle(stringResource(R.string.about))
        SoftCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.version, model.appVersion))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.update_checks), fontWeight = FontWeight.SemiBold)
                    Caption(stringResource(R.string.update_checks_hint))
                }
                Switch(checked = state.updateChecks, onCheckedChange = model::updateChecks)
            }
            TextButton(onClick = {
                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/p4ranoic0/AI-mana")))
            }) { Text(stringResource(R.string.open_source)) }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/// A newer release is out: an install that fell behind says so instead of breaking silently.
@Composable internal fun UpdateCard(update: AppUpdate) {
    val context = LocalContext.current
    SoftCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.update_available, update.version), fontWeight = FontWeight.SemiBold)
        TextButton(onClick = { openInBrowser(context, update.pageUrl) }) { Text(stringResource(R.string.update_download)) }
    }
}

internal fun openInBrowser(context: android.content.Context, url: String) =
    androidx.browser.customtabs.CustomTabsIntent.Builder().build().launchUrl(context, android.net.Uri.parse(url))

/// Direct access for one provider: notice → own sign-in on this phone → readings without the relay.
@Composable internal fun DirectSection(state: AppState, provider: DirectProvider, model: AppModel) {
    val context = LocalContext.current
    val claude = provider == DirectProvider.CLAUDE
    var notice by remember { mutableStateOf(false) }
    // The notice leads to ChatGPT's browser fallback instead of the device code.
    var viaBrowser by remember { mutableStateOf(false) }
    var pasted by remember { mutableStateOf("") }
    val signedIn = provider in state.signedIn
    val consented = provider in state.consented
    fun begin() {
        when {
            claude -> openInBrowser(context, model.claudeBegin())
            viaBrowser -> openInBrowser(context, model.codexBrowserBegin())
            else -> model.codexStart()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(if (claude) R.string.direct_claude else R.string.direct_codex), style = MaterialTheme.typography.titleLarge,
             modifier = Modifier.weight(1f, fill = false).padding(top = 2.dp))
        Text(stringResource(R.string.unofficial), style = MaterialTheme.typography.labelMedium, color = statusInk(QuotaStatus.LOW),
             maxLines = 1, softWrap = false,
             modifier = Modifier.clip(InnerShape).background(statusInk(QuotaStatus.LOW).copy(alpha = .14f)).padding(horizontal = 6.dp, vertical = 2.dp))
    }
    SoftCard(Modifier.fillMaxWidth()) {
        when {
            signedIn && consented -> Text(stringResource(R.string.signed_in_phone), fontWeight = FontWeight.SemiBold)
            signedIn -> Button(onClick = { notice = true }) {
                Text(stringResource(R.string.turn_on_direct)) }
            claude && state.claudeLogin != null -> {
                OutlinedTextField(pasted, { pasted = it }, label = { Text(stringResource(R.string.paste_code)) }, singleLine = true,
                                  modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { model.claudeConnect(pasted.trim()); pasted = "" }, enabled = pasted.isNotBlank()) {
                        Text(stringResource(R.string.connect_code))
                    }
                    TextButton(onClick = { openInBrowser(context, state.claudeLogin.url) }) { Text(stringResource(R.string.sign_in_claude)) }
                }
            }
            !claude && state.codexDevice != null -> {
                Text(stringResource(R.string.device_code_hint))
                Text(state.codexDevice.userCode, style = MaterialTheme.typography.headlineMedium, letterSpacing = 2.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { openInBrowser(context, state.codexDevice.verificationURL) }) { Text(stringResource(R.string.open_chatgpt)) }
                    TextButton(onClick = model::codexCancel) { Text(stringResource(R.string.cancel_action)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Caption(stringResource(R.string.waiting_approval))
                }
            }
            !claude && state.codexBrowser != null -> {
                Text(stringResource(R.string.browser_redirect_hint))
                OutlinedTextField(pasted, { pasted = it }, label = { Text(stringResource(R.string.paste_browser_address)) },
                                  modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { model.codexBrowserConnect(pasted.trim()); pasted = "" }, enabled = pasted.isNotBlank()) {
                        Text(stringResource(R.string.connect_code))
                    }
                    TextButton(onClick = model::codexCancel) { Text(stringResource(R.string.cancel_action)) }
                }
            }
            else -> {
                Button(onClick = { viaBrowser = false; if (consented) begin() else notice = true }) {
                    Text(stringResource(if (claude) R.string.sign_in_claude else R.string.sign_in_chatgpt)) }
                if (!claude) TextButton(onClick = { viaBrowser = true; if (consented) begin() else notice = true }) {
                    Text(stringResource(R.string.use_browser_signin)) }
            }
        }
        state.loginError?.takeIf { it.first == provider }?.let { Text(stringResource(it.second), color = statusInk(QuotaStatus.CRITICAL)) }
        Caption(stringResource(R.string.direct_session_note))
        if (signedIn) TextButton(onClick = { model.signOut(provider) }) { Text(stringResource(R.string.sign_out), color = statusInk(QuotaStatus.CRITICAL)) }
    }
    if (notice) AlertDialog(
        onDismissRequest = { notice = false },
        title = { Text(stringResource(if (claude) R.string.notice_claude_title else R.string.notice_codex_title)) },
        // Scrolls: the whole notice must be readable before accepting, at any font size.
        text = { Text(stringResource(if (claude) R.string.notice_claude else R.string.notice_codex),
                      modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = {
            notice = false
            model.grantConsent(provider)
            if (!signedIn) begin()
        }) { Text(stringResource(R.string.accept_continue)) } },
        dismissButton = { TextButton(onClick = { notice = false }) { Text(stringResource(R.string.cancel_action)) } })
}

/// Any currency the provider reports (CNY, USD…), never converted.
/// API keys for the official balance APIs: pasted, checked once, stored encrypted on this phone.
@Composable internal fun MoreProvidersSection(state: AppState, model: AppModel) {
    SectionTitle(stringResource(R.string.more_providers))
    SoftCard(Modifier.fillMaxWidth()) {
        Caption(stringResource(R.string.api_keys_note))
        model.apiProviders.forEachIndexed { index, api ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
            var key by remember(api.id) { mutableStateOf("") }
            val saved = api.id in state.apiKeys
            Text(api.name, fontWeight = FontWeight.SemiBold)
            if (saved) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.key_saved), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { model.removeKey(api.id) }) { Text(stringResource(R.string.remove_key), color = statusInk(QuotaStatus.CRITICAL)) }
                }
            } else {
                OutlinedTextField(key, { key = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(when (api.id) {
                        "xai" -> R.string.xai_key_hint; "copilot" -> R.string.copilot_key_hint; else -> R.string.api_key_hint
                    })) },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, autoCorrectEnabled = false))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { model.saveKey(api.id, key); key = "" }, enabled = key.isNotBlank() && state.savingKey == null) {
                        Text(stringResource(R.string.save_key))
                    }
                    if (state.savingKey == api.id) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                }
            }
            state.keyMessage?.takeIf { it.first == api.id && it.second != R.string.key_saved }?.let {
                Text(stringResource(it.second), color = statusInk(QuotaStatus.CRITICAL), style = MaterialTheme.typography.bodyMedium)
            }
            if (api.id == "copilot") CopilotPlanPicker(state.copilot, model::copilotAllowance)
        }
    }
}

@Composable internal fun CopilotPlanPicker(allowance: com.henrrygarcia.aimana.core.providers.CopilotAllowance,
                                          change: (com.henrrygarcia.aimana.core.providers.CopilotAllowance) -> Unit) {
    Caption(stringResource(R.string.copilot_plan))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        com.henrrygarcia.aimana.core.providers.CopilotPlan.entries.forEach { plan ->
            FilterChip(selected = allowance.plan == plan, onClick = { change(allowance.copy(plan = plan)) },
                       label = { Text(plan.badge ?: stringResource(R.string.custom_amount)) })
        }
    }
    if (allowance.plan == com.henrrygarcia.aimana.core.providers.CopilotPlan.CUSTOM) {
        var amount by remember { mutableStateOf(allowance.customUSD?.toString().orEmpty()) }
        // Typing only edits the field; the amount is saved (and refreshed) once, on Done or when the field loses focus.
        fun confirm() { copilotAmountToSave(amount, allowance.customUSD)?.let { change(allowance.copy(customUSD = it)) } }
        val focus = LocalFocusManager.current
        OutlinedTextField(amount, { amount = it },
            singleLine = true, label = { Text(stringResource(R.string.custom_amount)) },
            modifier = Modifier.onFocusChanged { if (!it.isFocused) confirm() },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { confirm(); focus.clearFocus() }))
    }
}
