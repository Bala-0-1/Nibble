package com.nibble.app.feature.onboarding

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.design.AccountDimens
import com.nibble.app.core.design.AccountTypography
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.AccountColors
import com.nibble.app.core.design.ClayButton
import com.nibble.app.core.design.CookieIcon
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.QuietButton
import com.nibble.app.core.domain.AttentionTier
import com.nibble.app.core.design.resolve
import com.nibble.app.core.domain.Copy
import com.nibble.app.core.domain.Wit
import kotlin.random.Random
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** Onboarding: choose the initial reading pace. */
@Composable
fun DiagnosisScreen(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val prescriptionPrefix = stringResource(Res.string.onboarding_prescription)
    val prescriptionNibbles = stringResource(Res.string.onboarding_two_minute_nibbles)
    val prescriptionBody = stringResource(Copy.prescription)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = AccountDimens.pageInset, end = AccountDimens.pageInset, top = AccountDimens.pageInset, bottom = Dimens.gutter),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AccountDimens.brandGap)) {
            Box(
                Modifier.size(AccountDimens.brandBadgeSize).clip(RoundedCornerShape(AccountDimens.brandBadgeRadius)).background(c.clay),
                contentAlignment = Alignment.Center,
            ) { CookieIcon(c.onClay, Modifier.size(AccountDimens.brandIconSize)) }
            Text(stringResource(Res.string.onboarding_wordmark), color = c.ink, fontSize = AccountTypography.wordmark, fontWeight = FontWeight.Bold, letterSpacing = AccountTypography.wordmarkTracking)
        }
        Spacer(Modifier.size(AccountDimens.brandSectionGap))
        Text(stringResource(Copy.onboardingTitle), style = type.display.copy(fontSize = AccountTypography.diagnosisTitle, lineHeight = AccountTypography.diagnosisLineHeight), color = c.ink)
        Spacer(Modifier.size(AccountDimens.inlineGap))
        Text(Wit.onboardingSub.resolve(state.voice, remember { Random.nextInt(99) }), color = c.inkMuted, fontSize = AccountTypography.diagnosisSubtitle, style = type.body)
        Spacer(Modifier.size(Dimens.sectionGap))

        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(AccountDimens.inlineGap)) {
            AttentionTier.entries.forEach { tier ->
                TierOption(
                    tier = tier,
                    selected = state.tier == tier,
                    onClick = { onEvent(Event.SelectTier(tier)) },
                )
            }
        }

        Spacer(Modifier.size(Dimens.sectionGap))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(AccountDimens.controlRadius)).background(c.ink).padding(AccountDimens.prescriptionInset),
            horizontalArrangement = Arrangement.spacedBy(AccountDimens.prescriptionGap),
        ) {
            Icon(Icons.Filled.Timer, null, tint = c.gold, modifier = Modifier.size(AccountDimens.prescriptionIconSize))
            val presc = androidx.compose.ui.text.buildAnnotatedString {
                append(prescriptionPrefix)
                append(' ')
                pushStyle(androidx.compose.ui.text.SpanStyle(color = c.paper, fontWeight = FontWeight.Bold))
                append(prescriptionNibbles)
                append(' ')
                pop()
                append(prescriptionBody)
            }
            Text(presc, color = c.paper.copy(alpha = AccountColors.prescriptionTextAlpha), fontSize = AccountTypography.supporting, style = type.body, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.size(AccountDimens.blockGap))
        ClayButton(
            stringResource(Res.string.onboarding_diagnose), onClick = { onEvent(Event.Diagnose) },
            enabled = state.tier != null, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.size(AccountDimens.inlineGap))
        QuietButton(stringResource(Res.string.onboarding_skip), onClick = { onEvent(Event.SkipDiagnosis) })
    }
}

@Composable
private fun TierOption(tier: AttentionTier, selected: Boolean, onClick: () -> Unit) {
    val c = LocalNibbleColors.current
    val shape = RoundedCornerShape(AccountDimens.cardRadius)
    val bg = if (selected) c.clayWash else c.card
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = AccountDimens.tierMinHeight)
            .clip(shape).background(bg)
            .border(if (selected) AccountDimens.selectionBorder else AccountDimens.borderWidth, if (selected) c.clay else c.rule, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = AccountDimens.tierHorizontalInset, vertical = AccountDimens.tierVerticalInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AccountDimens.controlGap),
    ) {
        Box(
            Modifier.size(AccountDimens.radioSize).clip(CircleShape)
                .border(if (selected) AccountDimens.selectedRadioBorder else AccountDimens.radioBorder, if (selected) c.clay else c.inkFaint.copy(alpha = AccountColors.unselectedRadioAlpha), CircleShape),
        )
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(when (tier) {
                    AttentionTier.MILD -> Res.string.onboarding_tier_mild
                    AttentionTier.DEEP_FRIED -> Res.string.onboarding_tier_deep
                    AttentionTier.BEYOND -> Res.string.onboarding_tier_beyond
                }), color = c.ink, fontSize = AccountTypography.tierTitle,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
            Text(stringResource(when (tier) {
                AttentionTier.MILD -> Res.string.onboarding_tier_mild_description
                AttentionTier.DEEP_FRIED -> Res.string.onboarding_tier_deep_description
                AttentionTier.BEYOND -> Res.string.onboarding_tier_beyond_description
            }), color = if (selected) c.clayPress else c.inkFaint, fontSize = AccountTypography.tierDescription)
        }
    }
}
