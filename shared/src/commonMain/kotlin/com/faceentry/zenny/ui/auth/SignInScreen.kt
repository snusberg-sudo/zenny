package com.faceentry.zenny.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.components.AuthField
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.auth_create_account
import zenny.shared.generated.resources.auth_new_to_zenny
import zenny.shared.generated.resources.email_label
import zenny.shared.generated.resources.email_placeholder
import zenny.shared.generated.resources.forgot_password
import zenny.shared.generated.resources.ic_currency_yen
import zenny.shared.generated.resources.ic_error
import zenny.shared.generated.resources.ic_lock
import zenny.shared.generated.resources.ic_mail
import zenny.shared.generated.resources.ic_visibility
import zenny.shared.generated.resources.ic_visibility_off
import zenny.shared.generated.resources.login_action_btn
import zenny.shared.generated.resources.login_action_btn_busy
import zenny.shared.generated.resources.login_desc_message
import zenny.shared.generated.resources.login_greetings
import zenny.shared.generated.resources.password_label
import zenny.shared.generated.resources.password_placeholder

@Composable
fun SignInScreen(
    email: TextFieldState,
    password: TextFieldState,
    state: SignInUiState,
    onTogglePasswordVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding()
            .imePadding()
            .padding(start = 28.dp, end = 28.dp, bottom = 26.dp)
    ) {
        Spacer(Modifier.height(74.dp))

        Box(
            modifier = Modifier
                .size(58.dp)
                .shadow(8.dp, RoundedCornerShape(20.dp))
                .background(colors.primary, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_currency_yen),
                contentDescription = null,
                tint = colors.background,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(Modifier.height(26.dp))

        Text(
            text = stringResource(Res.string.login_greetings),
            style = ZennyTheme.typography.build().headlineLarge,
            color = colors.onSurface
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(Res.string.login_desc_message),
            style = ZennyTheme.typography.build().titleSmall,
            color = colors.onSurfaceVariant
        )

        Spacer(Modifier.height(30.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthField(
                caption = stringResource(Res.string.email_label),
                leadingIcon = Res.drawable.ic_mail,
                hasError = state.error?.field == SignInField.email,
                endPadding = 16.dp
            ) {
                BasicTextField(
                    state = email,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = InputTransformation.maxLength(254),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        capitalization = KeyboardCapitalization.None,
                        imeAction = ImeAction.Next
                    ),
                    textStyle = TextStyle(color = colors.onSurface).merge(ZennyTheme.typography.build().titleMedium),
                    cursorBrush = SolidColor(colors.primary),
                    decorator = { innerField ->
                        Box {
                            if (email.text.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.email_placeholder),
                                    style = TextStyle(color = colors.onSurfaceMuted).merge(
                                        ZennyTheme.typography.build().titleMedium
                                    )
                                )
                            }
                            innerField()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AuthField(
                caption = stringResource(Res.string.password_label),
                leadingIcon = Res.drawable.ic_lock,
                hasError = state.error?.field == SignInField.password,
                endPadding = 8.dp,
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePasswordVisibility),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(
                               if(state.passwordVisible) Res.drawable.ic_visibility_off
                                else Res.drawable.ic_visibility
                            ),
                            contentDescription = null,
                            tint = colors.onSurfaceMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            ) {
                BasicSecureTextField(
                    state = password,
                    textObfuscationMode =
                        if (state.passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done
                    ),
                    onKeyboardAction = { onSubmit() },
                    textStyle = TextStyle(color = colors.onSurface).merge(ZennyTheme.typography.build().titleMedium),
                    cursorBrush = SolidColor(colors.primary),
                    decorator = { innerField ->
                        Box {
                            if (password.text.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.password_placeholder),
                                    style = TextStyle(color = colors.onSurfaceMuted).merge(
                                        ZennyTheme.typography.build().titleMedium
                                    )
                                )
                            }
                            innerField()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            state.error?.let { error ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.padding(top = 11.dp, start = 4.dp, end = 4.dp)
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_error),
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = stringResource(error.message),
                        style = ZennyTheme.typography.build().bodySmall,
                        color = colors.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = stringResource(Res.string.forgot_password),
                    style = ZennyTheme.typography.build().labelMedium,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onForgotPassword)
                        .padding(4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
                    .height(ZennyTheme.spacing.buttonHeight)
                    .shadow(6.dp, CircleShape)
                    .background(colors.primary, CircleShape)
                    .clip(CircleShape)
                    .clickable(enabled = !state.submitting, onClick = onSubmit),
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.submitting) {
                    CircularProgressIndicator(
                        color = colors.onPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = stringResource(
                        if (state.submitting) Res.string.login_action_btn_busy
                        else Res.string.login_action_btn
                    ),
                    style = ZennyTheme.typography.build().labelLarge,
                    color = colors.onPrimary
                )
            }

            Spacer(Modifier.weight(1f).heightIn(min = 28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.auth_new_to_zenny),
                    style = ZennyTheme.typography.build().bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = stringResource(Res.string.auth_create_account),
                    style = ZennyTheme.typography.build().labelMedium,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCreateAccount)
                )
            }
        }
    }
}

@Preview
@Composable
fun SignInPreview() {
    val viewModel = SignInViewModel()

    ZennyTheme {
        SignInScreen(
            email = viewModel.email,
            password = viewModel.password,
            state = SignInUiState(),
            onTogglePasswordVisibility = {},
            onSubmit = {},
            onCreateAccount = {},
            onForgotPassword = {}
        )
    }
}