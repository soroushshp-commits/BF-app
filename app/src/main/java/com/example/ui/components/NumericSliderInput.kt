package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun DualSliderNumberRow(
    label: String,
    unit: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    decimals: Int,
    accent: Color,
    testTag: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    allowOver100Input: Boolean = (unit == "%"),
    externalError: String? = null
) {
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    var textValue by remember { mutableStateOf(formatNumericValue(value, decimals)) }

    LaunchedEffect(value, isFocused, decimals) {
        if (!isFocused) {
            textValue = formatNumericValue(value, decimals)
        }
    }

    val isSingleItemOver100 = allowOver100Input && value > 100.001f
    val resolvedError = externalError ?: if (isSingleItemOver100) {
        "Error: Cannot exceed 100% (${formatNumericValue(value, decimals)}%)"
    } else null

    fun commitText() {
        val normalized = textValue.trim().replace(',', '.')
        val parsed = normalized.toFloatOrNull()
        if (parsed != null && !parsed.isNaN() && !parsed.isInfinite()) {
            val upperLimit = if (allowOver100Input) 500f else valueRange.endInclusive
            val clamped = parsed.coerceIn(valueRange.start, upperLimit)
            onValueChange(clamped)
            textValue = formatNumericValue(clamped, decimals)
        } else {
            textValue = formatNumericValue(value, decimals)
        }
    }

    val activeAccent = if (resolvedError != null) MaterialTheme.colorScheme.error else accent

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${formatNumericValue(valueRange.start, decimals)}–${formatNumericValue(valueRange.endInclusive, decimals)} $unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = textValue,
                onValueChange = { raw ->
                    // Allow digits, single decimal separator (dot or comma), and optional minus
                    val filtered = buildString {
                        var hasDot = false
                        raw.forEachIndexed { idx, ch ->
                            when {
                                ch.isDigit() -> append(ch)
                                (ch == '.' || ch == ',') && !hasDot -> {
                                    append('.')
                                    hasDot = true
                                }
                                ch == '-' && idx == 0 && valueRange.start < 0f -> append(ch)
                            }
                        }
                    }
                    textValue = filtered
                    val parsed = filtered.toFloatOrNull()
                    val upperLimit = if (allowOver100Input) 500f else valueRange.endInclusive
                    if (parsed != null && parsed >= valueRange.start && parsed <= upperLimit) {
                        onValueChange(parsed)
                    }
                },
                singleLine = true,
                isError = resolvedError != null,
                textStyle = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    color = activeAccent
                ),
                suffix = if (unit.isNotBlank()) {
                    {
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (resolvedError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                } else null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        commitText()
                        focusManager.clearFocus()
                    }
                ),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeAccent,
                    unfocusedBorderColor = if (resolvedError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                    },
                    errorBorderColor = MaterialTheme.colorScheme.error,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                ),
                modifier = Modifier
                    .width(126.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .onFocusChanged { focusState ->
                        val wasFocused = isFocused
                        isFocused = focusState.isFocused
                        if (wasFocused && !focusState.isFocused) {
                            commitText()
                        }
                    }
                    .testTag("${testTag}_input")
            )
        }

        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { next ->
                isFocused = false
                onValueChange(next)
            },
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = activeAccent,
                activeTrackColor = activeAccent,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )

        if (resolvedError != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .testTag("${testTag}_error"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Percentage error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = resolvedError,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun formatNumericValue(value: Float, decimals: Int): String {
    return when {
        decimals <= 0 -> value.toInt().toString()
        else -> String.format(Locale.US, "%.${decimals}f", value)
    }
}
