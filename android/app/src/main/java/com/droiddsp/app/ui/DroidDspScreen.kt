package com.droiddsp.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droiddsp.app.engine.DroidDspConfig
import com.droiddsp.app.engine.DroidDspPreset
import com.droiddsp.app.engine.EngineState
import com.droiddsp.app.engine.toConfig
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DroidDspScreen(
    state: EngineState,
    preset: DroidDspPreset?,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onApplyPreset: () -> Unit,
    onUpdateOutput: (thresholdDb: Float, releaseMs: Float, postGainDb: Float) -> Unit,
) {
    val active = state.connected && state.enabled
    val available = state.effectAvailable

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DdColors.BgTop, DdColors.BgBottom)))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(active = active, available = available)

            HeroCard(
                state = state,
                active = active,
                available = available,
                onEnable = onEnable,
                onDisable = onDisable,
            )

            state.lastError?.let { message ->
                ErrorCard(message)
            }

            if (preset != null) {
                val cfg = state.config ?: preset.toConfig()
                PresetCard(
                    preset = preset,
                    config = cfg,
                    active = active,
                    available = available,
                    onApplyPreset = onApplyPreset,
                )
                OutputCard(
                    config = cfg,
                    enabled = active,
                    onUpdateOutput = onUpdateOutput,
                )
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = DdColors.Surface),
                    border = BorderStroke(1.dp, DdColors.Stroke),
                ) {
                    Text(
                        text = "Chargement du preset…",
                        modifier = Modifier.padding(20.dp),
                        color = DdColors.Muted,
                    )
                }
            }

            Footer()
        }
    }
}

@Composable
private fun Header(active: Boolean, available: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WaveformMark(modifier = Modifier.size(38.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "DroidDSP",
                color = DdColors.Text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
            )
            Text(
                text = "Moteur audio système",
                color = DdColors.Muted,
                fontSize = 13.sp,
            )
        }
        val (label, color) = when {
            active -> "Actif" to DdColors.Success
            !available -> "Module absent" to DdColors.Error
            else -> "Prêt" to DdColors.Secondary
        }
        Surface(
            shape = CircleShape,
            color = color.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(color, CircleShape),
                )
                Text(
                    text = label,
                    color = color,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun WaveformMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val bars = listOf(0.34f, 0.62f, 1f, 0.56f, 0.3f)
        val barWidth = size.width * 0.12f
        val gap = (size.width - barWidth * bars.size) / (bars.size - 1).coerceAtLeast(1)
        bars.forEachIndexed { index, fraction ->
            val height = size.height * fraction
            val x = index * (barWidth + gap)
            val y = (size.height - height) / 2f
            drawRoundRect(
                color = if (index < 3) DdColors.Primary else DdColors.Secondary,
                topLeft = Offset(x, y),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroCard(
    state: EngineState,
    active: Boolean,
    available: Boolean,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DdColors.Surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) DdColors.Primary.copy(alpha = 0.55f) else DdColors.Stroke,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (active) "Moteur actif" else "Moteur désactivé",
                        color = DdColors.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            active -> "Effet attaché à la sortie globale (session 0)."
                            !available -> "Module DroidDSP non chargé, ou audioserver pas encore redémarré."
                            else -> "Module détecté. Active DroidDSP pour traiter tout le son système."
                        },
                        color = DdColors.Muted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Switch(
                    checked = active,
                    onCheckedChange = { checked -> if (checked) onEnable() else onDisable() },
                    enabled = available || active,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = DdColors.OnPrimary,
                        checkedTrackColor = DdColors.Primary,
                        checkedBorderColor = DdColors.Primary,
                        uncheckedThumbColor = DdColors.Muted,
                        uncheckedTrackColor = DdColors.SurfaceVariant,
                        uncheckedBorderColor = DdColors.Stroke,
                        disabledCheckedTrackColor = DdColors.Primary.copy(alpha = 0.3f),
                        disabledUncheckedTrackColor = DdColors.SurfaceVariant.copy(alpha = 0.5f),
                        disabledUncheckedThumbColor = DdColors.Muted.copy(alpha = 0.4f),
                    ),
                )
            }

            if (active) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.sampleRate > 0) {
                        InfoChip(formatHz(state.sampleRate))
                    }
                    if (state.blockSize > 0) {
                        InfoChip("Bloc ${state.blockSize}")
                    }
                    if (state.pid > 0) {
                        InfoChip("PID ${state.pid}")
                    }
                    val cfg = state.config
                    if (cfg != null) {
                        if (cfg.graphicEqEnabled) InfoChip("EQ graphique")
                        if (cfg.liveprogEnabled) InfoChip("Stéréo")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoChip(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DdColors.SurfaceVariant,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = DdColors.Text,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun ErrorCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = DdColors.Error.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, DdColors.Error.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(7.dp)
                    .background(DdColors.Error, CircleShape),
            )
            Text(
                text = message,
                color = DdColors.ErrorSoft,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetCard(
    preset: DroidDspPreset,
    config: DroidDspConfig,
    active: Boolean,
    available: Boolean,
    onApplyPreset: () -> Unit,
) {
    val isApplied = active && config.matchesPreset(preset)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DdColors.Surface),
        border = BorderStroke(1.dp, DdColors.Stroke),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PRESET INTÉGRÉ",
                        color = DdColors.Primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = preset.name,
                        color = DdColors.Text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (isApplied) {
                    Surface(
                        shape = CircleShape,
                        color = DdColors.Success.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, DdColors.Success.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = "Appliqué",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            color = DdColors.Success,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Text(
                text = preset.description,
                color = DdColors.Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TagChip("EQ graphique")
                TagChip("Limiteur ${formatDb(preset.limiterThresholdDb, 2)}")
                TagChip("Post-gain ${formatSignedDb(preset.postGainDb)}")
                TagChip("Stéréo ×2")
            }

            Button(
                onClick = onApplyPreset,
                enabled = available || active,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DdColors.Primary,
                    contentColor = DdColors.OnPrimary,
                    disabledContainerColor = DdColors.SurfaceVariant,
                    disabledContentColor = DdColors.Muted,
                ),
            ) {
                Text(
                    text = when {
                        isApplied -> "Preset appliqué — réappliquer"
                        active -> "Appliquer le preset Thor"
                        else -> "Activer avec le preset Thor"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (preset.credit.isNotBlank()) {
                Text(
                    text = "Source : ${preset.credit}",
                    color = DdColors.Muted.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun TagChip(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = DdColors.SurfaceVariant,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = DdColors.Text,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun OutputCard(
    config: DroidDspConfig,
    enabled: Boolean,
    onUpdateOutput: (thresholdDb: Float, releaseMs: Float, postGainDb: Float) -> Unit,
) {
    var thresholdDb by remember { mutableFloatStateOf(config.limiterThresholdDb) }
    var releaseMs by remember { mutableFloatStateOf(config.limiterReleaseMs) }
    var postGainDb by remember { mutableFloatStateOf(config.postGainDb) }

    LaunchedEffect(config.limiterThresholdDb, config.limiterReleaseMs, config.postGainDb) {
        thresholdDb = config.limiterThresholdDb
        releaseMs = config.limiterReleaseMs
        postGainDb = config.postGainDb
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DdColors.Surface),
        border = BorderStroke(1.dp, DdColors.Stroke),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Réglages de sortie",
                color = DdColors.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Limiteur et gain appliqués en direct sur le moteur.",
                color = DdColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(8.dp))

            LabeledSlider(
                label = "Post-gain",
                valueText = formatSignedDb(postGainDb, 1),
                value = postGainDb,
                valueRange = 0f..15f,
                steps = 29,
                enabled = enabled,
                onValueChange = { postGainDb = it },
                onValueChangeFinished = { onUpdateOutput(thresholdDb, releaseMs, postGainDb) },
            )
            LabeledSlider(
                label = "Seuil du limiteur",
                valueText = formatDb(thresholdDb, 2),
                value = thresholdDb,
                valueRange = -3f..-0.1f,
                steps = 57,
                enabled = enabled,
                onValueChange = { thresholdDb = it },
                onValueChangeFinished = { onUpdateOutput(thresholdDb, releaseMs, postGainDb) },
            )
            LabeledSlider(
                label = "Release du limiteur",
                valueText = "${releaseMs.toInt()} ms",
                value = releaseMs,
                valueRange = 50f..1000f,
                steps = 18,
                enabled = enabled,
                onValueChange = { releaseMs = it },
                onValueChangeFinished = { onUpdateOutput(thresholdDb, releaseMs, postGainDb) },
            )

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Post-gain plafonné à +15 dB par le moteur. Le preset Thor vise les haut-parleurs internes : pour un casque, baisse le post-gain.",
                color = DdColors.Muted.copy(alpha = 0.85f),
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                color = if (enabled) DdColors.Text else DdColors.Muted,
                fontSize = 14.sp,
            )
            Text(
                text = valueText,
                color = if (enabled) DdColors.Primary else DdColors.Muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = DdColors.Primary,
                activeTrackColor = DdColors.Primary,
                inactiveTrackColor = DdColors.SurfaceVariant,
                activeTickColor = DdColors.Primary.copy(alpha = 0.4f),
                inactiveTickColor = DdColors.Stroke,
                disabledThumbColor = DdColors.Muted.copy(alpha = 0.5f),
                disabledActiveTrackColor = DdColors.Primary.copy(alpha = 0.3f),
                disabledInactiveTrackColor = DdColors.SurfaceVariant.copy(alpha = 0.6f),
            ),
        )
    }
}

@Composable
private fun Footer() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "DroidDSP 0.1.0 · Moteur JamesDSP (GPLv2) · Projet GPL-2.0",
            color = DdColors.Muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Conçu pour AYN Thor et handhelds Snapdragon 8 Gen 2 (kalama)",
            color = DdColors.Muted.copy(alpha = 0.75f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatHz(value: Int): String =
    "${NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)} Hz"

private fun formatDb(value: Float, decimals: Int): String =
    String.format(Locale.getDefault(), "%.${decimals}f dB", value)

private fun formatSignedDb(value: Float, decimals: Int = 1): String {
    val text = String.format(Locale.getDefault(), "%.${decimals}f", value)
    return if (value >= 0f) "+$text dB" else "$text dB"
}
