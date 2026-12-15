package com.nibble.app.core.design

import androidx.compose.runtime.Composable
import com.nibble.app.core.domain.Line
import com.nibble.app.core.domain.Voice
import com.nibble.app.core.domain.WittyLine
import org.jetbrains.compose.resources.stringResource

/** Resolve authored copy in the current resource locale, keeping selection pure and deterministic. */
@Composable
fun Line.resolve(voice: Voice, vararg args: Any): String =
    stringResource(resource(voice), *args)

@Composable
fun WittyLine.resolve(voice: Voice, index: Int, vararg args: Any): String =
    stringResource(resource(voice, index), *(formatArgs + args).toTypedArray())
