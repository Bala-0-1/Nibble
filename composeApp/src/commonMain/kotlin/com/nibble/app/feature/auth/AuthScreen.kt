package com.nibble.app.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.design.resolve
import com.nibble.app.core.design.AccountDimens
import com.nibble.app.core.design.AccountTypography
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.ClayButton
import com.nibble.app.core.design.Kicker
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.SegmentedControl
import com.nibble.app.core.design.tap
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** Account entry with local validation and keyboard/password-manager support. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun AuthScreen(state: AppState, onEvent: (Event) -> Unit, mandatory: Boolean = false) {
    val haptics = LocalAppHaptics.current
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    var mode by rememberSaveable { mutableStateOf(0) }
    var email by rememberSaveable { mutableStateOf("") }
    // Keep the password in memory only.
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val emailRequired = stringResource(Res.string.auth_email_required)
    val emailInvalid = stringResource(Res.string.auth_email_invalid)
    val passwordMinimum = stringResource(Res.string.auth_password_minimum)
    val passwordRequired = stringResource(Res.string.auth_password_required)

    fun clearMessages() {
        validationError = null
        if (state.authError != null || state.authNotice != null) onEvent(Event.ClearAuthMessages)
    }

    fun submit() {
        if (state.authBusy) return
        val emailError = emailValidationError(email, emailRequired, emailInvalid)
        when {
            emailError != null -> {
                validationError = emailError
                emailFocus.requestFocus()
                haptics(HapticCue.REJECT)
            }
            password.isEmpty() || (mode == 1 && password.length < 6) -> {
                validationError = if (mode == 1) passwordMinimum else passwordRequired
                passwordFocus.requestFocus()
                haptics(HapticCue.REJECT)
            }
            else -> {
                validationError = null
                focusManager.clearFocus()
                keyboardController?.hide()
                onEvent(if (mode == 0) Event.SignIn(email.trim(), password) else Event.SignUp(email.trim(), password))
            }
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(AccountDimens.pageInset),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AccountDimens.inlineGap)) {
            if (!mandatory) {
                IconButton(onClick = { onEvent(Event.Back) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.auth_back), tint = c.inkFaint, modifier = Modifier.size(AccountDimens.iconSize))
                }
            }
            Text(
                if (mandatory) stringResource(Res.string.auth_welcome) else stringResource(Res.string.auth_account),
                style = type.display.copy(fontSize = AccountTypography.accountTitle), color = c.ink,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            if (mandatory) stringResource(Res.string.auth_welcome_description)
            else stringResource(Res.string.auth_account_description),
            color = c.inkFaint, fontSize = AccountTypography.supporting, modifier = Modifier.padding(top = AccountDimens.headingInset, bottom = Dimens.sectionGap),
        )

        if (!state.authConfigured) {
            Text(stringResource(Res.string.auth_unavailable), color = c.inkMuted, fontSize = AccountTypography.secondaryBody)
            return@Column
        }

        if (state.driveConfigured) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AccountDimens.controlRadius))
                    .background(c.card).border(AccountDimens.borderWidth, c.rule, RoundedCornerShape(AccountDimens.controlRadius))
                    .tap(enabled = !state.authBusy) {
                        clearMessages()
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onEvent(Event.SignInWithGoogle)
                    }
                    .padding(vertical = AccountDimens.providerVerticalInset),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AccountDimens.inlineGap)) {
                    Box(Modifier.size(AccountDimens.providerMarkSize).clip(RoundedCornerShape(AccountDimens.providerMarkRadius)).background(c.clay), contentAlignment = Alignment.Center) {
                        Text(stringResource(Res.string.auth_google_mark), color = c.onClay, fontSize = AccountTypography.providerMark, fontWeight = FontWeight.Bold)
                    }
                    Text(if (state.authBusy) stringResource(Res.string.auth_busy) else stringResource(Res.string.auth_google_continue), color = c.ink, fontSize = AccountTypography.providerAction, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.size(AccountDimens.controlGap))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AccountDimens.inlineGap)) {
                Box(Modifier.weight(1f).height(AccountDimens.dividerWidth).background(c.rule))
                Text(stringResource(Res.string.auth_email_alternative), color = c.inkFaint, fontSize = AccountTypography.finePrint)
                Box(Modifier.weight(1f).height(AccountDimens.dividerWidth).background(c.rule))
            }
            Spacer(Modifier.size(AccountDimens.controlGap))
        }

        SegmentedControl(
            options = listOf(stringResource(Res.string.auth_sign_in), stringResource(Res.string.auth_create_account)),
            selectedIndex = mode,
            onSelect = {
                if (!state.authBusy && mode != it) {
                    mode = it
                    haptics(HapticCue.SELECTION)
                    clearMessages()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.size(Dimens.sectionGap))

        Kicker(stringResource(Res.string.auth_email))
        Spacer(Modifier.size(AccountDimens.labelGap))
        AuthField(
            value = email, onChange = { email = it; clearMessages() },
            label = stringResource(Res.string.auth_email_label), hint = stringResource(Res.string.auth_email_hint),
            keyboard = KeyboardType.Email, imeAction = ImeAction.Next,
            onImeAction = { passwordFocus.requestFocus() }, focusRequester = emailFocus,
            autofillType = ContentType.EmailAddress, enabled = !state.authBusy,
        )
        Spacer(Modifier.size(AccountDimens.controlGap))

        Kicker(stringResource(Res.string.auth_password))
        Spacer(Modifier.size(AccountDimens.labelGap))
        AuthField(
            value = password, onChange = { password = it; clearMessages() },
            label = stringResource(Res.string.auth_password), hint = if (mode == 1) stringResource(Res.string.auth_password_create_hint) else stringResource(Res.string.auth_password_hint),
            keyboard = KeyboardType.Password, imeAction = ImeAction.Done,
            onImeAction = { submit() }, focusRequester = passwordFocus,
            autofillType = if (mode == 1) ContentType.NewPassword else ContentType.Password,
            enabled = !state.authBusy,
            transformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                IconButton(onClick = {
                    if (!state.authBusy) {
                        passwordVisible = !passwordVisible
                        haptics(if (passwordVisible) HapticCue.TOGGLE_ON else HapticCue.TOGGLE_OFF)
                    }
                }, enabled = !state.authBusy) {
                    Icon(
                        if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        if (passwordVisible) stringResource(Res.string.auth_password_hide) else stringResource(Res.string.auth_password_show),
                        tint = c.inkFaint, modifier = Modifier.size(AccountDimens.iconSize),
                    )
                }
            },
        )

        (validationError ?: state.authError?.resolve())?.let {
            Spacer(Modifier.size(AccountDimens.supportingGap))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = AccountTypography.notice, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        state.authNotice?.let {
            Spacer(Modifier.size(AccountDimens.supportingGap))
            Text(it.resolve(), color = if (c.isDark) c.mossLeaf else c.moss, fontSize = AccountTypography.notice, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }

        Spacer(Modifier.size(AccountDimens.iconSize))
        ClayButton(
            text = when {
                state.authBusy -> stringResource(Res.string.auth_busy)
                mode == 0 -> stringResource(Res.string.auth_sign_in)
                else -> stringResource(Res.string.auth_create_account)
            },
            enabled = !state.authBusy,
            onClick = { submit() },
            modifier = Modifier.fillMaxWidth(),
        )
        if (mode == 0) {
            Spacer(Modifier.size(AccountDimens.labelGap))
            Box(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = Dimens.touchMin)
                    .tap(enabled = !state.authBusy) {
                        val error = emailValidationError(email, emailRequired, emailInvalid)
                        if (error != null) {
                            validationError = error
                            emailFocus.requestFocus()
                            haptics(HapticCue.REJECT)
                        } else {
                            clearMessages()
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onEvent(Event.SendPasswordReset(email.trim()))
                        }
                    }
                    .padding(vertical = AccountDimens.resetVerticalInset),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(Res.string.auth_reset_password), color = c.inkFaint, fontSize = AccountTypography.secondaryBody, style = type.body)
            }
        }
        Spacer(Modifier.size(AccountDimens.blockGap))
        Text(
            if (state.driveConfigured)
                stringResource(Res.string.auth_drive_description)
            else stringResource(Res.string.auth_local_description),
            color = c.inkFaint, fontSize = AccountTypography.finePrint,
        )
    }
}

private fun emailValidationError(email: String, missingEmail: String, invalidEmail: String): String? = when {
    email.isBlank() -> missingEmail
    !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim()) -> invalidEmail
    else -> null
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun AuthField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    hint: String,
    keyboard: KeyboardType,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    focusRequester: FocusRequester,
    autofillType: ContentType,
    enabled: Boolean,
    transformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = AccountDimens.fieldMinHeight)
            .clip(RoundedCornerShape(AccountDimens.controlRadius)).background(c.card)
            .border(AccountDimens.borderWidth, c.rule, RoundedCornerShape(AccountDimens.controlRadius))
            .padding(start = AccountDimens.fieldHorizontalInset, end = if (trailing == null) AccountDimens.fieldHorizontalInset else AccountDimens.fieldTrailingInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            textStyle = type.body.copy(fontSize = AccountTypography.input, color = c.ink),
            cursorBrush = SolidColor(c.clay),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboard, imeAction = imeAction, autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onNext = { onImeAction() }, onDone = { onImeAction() }),
            visualTransformation = transformation,
            modifier = Modifier.weight(1f).padding(vertical = AccountDimens.fieldVerticalInset)
                .focusRequester(focusRequester)
                .semantics { contentDescription = label; contentType = autofillType },
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) Text(hint, color = c.inkFaint, fontSize = AccountTypography.input)
                    innerTextField()
                }
            },
        )
        trailing?.invoke()
    }
}
