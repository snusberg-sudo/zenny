package com.faceentry.zenny.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.components.InkField
import com.faceentry.zenny.ui.components.MainButton
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.login_action_btn
import zenny.shared.generated.resources.login_action_btn_busy
import zenny.shared.generated.resources.login_again
import zenny.shared.generated.resources.login_desc
import zenny.shared.generated.resources.login_email
import zenny.shared.generated.resources.login_greetings
import zenny.shared.generated.resources.login_hide
import zenny.shared.generated.resources.login_password
import zenny.shared.generated.resources.login_show

/** The form under the logo. [busy] lasts until the app itself is ready; [expired] when the server ended the session. */
@Composable
fun SignInForm(
    email: TextFieldState,
    password: TextFieldState,
    state: SignInUiState,
    busy: Boolean,
    expired: Boolean,
    onToggle: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) = Column(modifier) {
    val colors = ZennyTheme.graphite
    Text(
        stringResource(Res.string.login_greetings), Modifier.padding(top = 26.dp, bottom = 4.dp).semantics { heading() },
        colors.ink, style = MaterialTheme.typography.headlineMedium
    )
    Text(
        stringResource(if (expired) Res.string.login_again else Res.string.login_desc).withJapaneseLineBreaks(),
        Modifier.padding(bottom = 26.dp), if (expired) colors.ink else colors.soft, style = MaterialTheme.typography.bodyLarge
    )
    val error = state.error
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        InkField(
            email, stringResource(Res.string.login_email),
            error = error?.takeIf { it.field == SignInField.Email }?.let { stringResource(it.message) },
            autofill = ContentType.Username + ContentType.EmailAddress,
            enabled = !busy,
            keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
        )
        InkField(
            password, stringResource(Res.string.login_password),
            error = error?.takeIf { it.field == SignInField.Password }?.let { stringResource(it.message) },
            password = if (state.passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            autofill = ContentType.Password,
            enabled = !busy,
            keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
            onDone = { onSubmit() }
        ) {
            Box(Modifier.height(52.dp).quietClick(onClick = onToggle).padding(horizontal = 16.dp), Alignment.Center) {
                Text(stringResource(if (state.passwordVisible) Res.string.login_hide else Res.string.login_show), color = colors.ink, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    if (error != null && error.field == null) {
        Text(
            stringResource(error.message).withJapaneseLineBreaks(), Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
            colors.ink, style = MaterialTheme.typography.titleMedium
        )
    }
    MainButton(stringResource(if (busy) Res.string.login_action_btn_busy else Res.string.login_action_btn), onSubmit, Modifier.fillMaxWidth().padding(top = 24.dp), busy = busy)
}
