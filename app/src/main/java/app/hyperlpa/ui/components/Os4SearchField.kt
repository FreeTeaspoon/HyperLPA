// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
package app.hyperlpa.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.hyperlpa.R
import dev.hyperkit.motion.MutationVisibility
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Inline form of the pinned demo's GlassSearchOverlay input, retaining live list filtering. */
@Composable
fun Os4SearchField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    BasicTextField(value = value, onValueChange = onValueChange, singleLine = true,
        textStyle = MiuixTheme.textStyles.body1.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = modifier.semantics { contentDescription = label },
        decorationBox = { field ->
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)
                .background(colors.surfaceContainerHigh, CircleShape).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.Search), null, Modifier.size(28.dp), tint = colors.onSurfaceContainerHigh)
                Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (value.isEmpty()) Text(label, color = colors.onSurfaceContainerHigh, style = MiuixTheme.textStyles.body1)
                    field()
                }
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    MutationVisibility(value.isNotEmpty(), resize = false) {
                        val hasQuery = value.isNotEmpty()
                        IconButton(
                            onClick = { if (hasQuery) onValueChange("") },
                            enabled = hasQuery,
                            modifier = Modifier
                                .size(40.dp)
                                .then(if (hasQuery) Modifier else Modifier.clearAndSetSemantics {}),
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                                contentDescription = if (hasQuery) stringResource(R.string.common_clear) else null,
                                modifier = Modifier.size(20.dp).scale(1.07f),
                                tint = colors.onSurfaceContainerHigh,
                            )
                        }
                    }
                }
            }
        })
}
