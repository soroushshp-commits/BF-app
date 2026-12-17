package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.simulation.BlastFurnaceInputs
import com.example.simulation.BlastFurnacePhysicsEngine
import com.example.simulation.SimulationSnapshot
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.HearthCrimson
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TuyereTopDownView(
    inputs: BlastFurnaceInputs,
    snapshot: SimulationSnapshot,
    animPhase: Float,
    onToggleTuyere: (Int) -> Unit,
    onSetTuyereStates: (List<Boolean>) -> Unit,
    onUpdateTuyereDiameter: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val tuyereCount = BlastFurnacePhysicsEngine.TUYERE_COUNT
    val states = List(tuyereCount) { i -> inputs.tuyereStates.getOrElse(i) { true } }
    var lastSelectedTuyere by remember { mutableIntStateOf(0) }

    val textMeasurer = rememberTextMeasurer()
    val baseLabelStyle = TextStyle(
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold
    )
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    @Composable
    fun HeaderRow(compact: Boolean) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = if (compact) {
                        "Tuyere Ring (${snapshot.activeTuyereCount}/26 Active)"
                    } else {
                        "Top-Down Tuyere Ring (${snapshot.activeTuyereCount}/26 Active)"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        text = "Tap any tuyere #1–#26 to open/plug • Area ${String.format("%.3f", snapshot.totalTuyereAreaM2)} m²",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (snapshot.tuyereAsymmetryIndex >= 0.30f) {
                    HearthCrimson.copy(alpha = 0.16f)
                } else {
                    EmeraldOptimal.copy(alpha = 0.16f)
                },
                border = BorderStroke(
                    1.dp,
                    if (snapshot.tuyereAsymmetryIndex >= 0.30f) HearthCrimson.copy(alpha = 0.5f) else EmeraldOptimal.copy(alpha = 0.5f)
                )
            ) {
                Text(
                    text = "Asym ${(snapshot.tuyereAsymmetryIndex * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (snapshot.tuyereAsymmetryIndex >= 0.30f) HearthCrimson else EmeraldOptimal,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }

    @Composable
    fun TuyereRingCanvasBox(modifier: Modifier = Modifier) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tuyere_top_down_canvas")
                    .pointerInput(tuyereCount) {
                        detectTapGestures { offset ->
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val minDim = minOf(size.width, size.height).toFloat()
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val outerLimit = minDim * 0.495f
                            val innerLimit = minDim * 0.14f
                            if (dist in innerLimit..outerLimit) {
                                var angle = atan2(dy, dx) + (PI.toFloat() / 2f)
                                if (angle < 0f) angle += 2f * PI.toFloat()
                                val step = (2f * PI.toFloat()) / tuyereCount
                                val idx = (((angle + step * 0.5f) / step).toInt()) % tuyereCount
                                lastSelectedTuyere = idx
                                onToggleTuyere(idx)
                            }
                        }
                    }
            ) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val minDim = minOf(size.width, size.height)
                val minDimDp = (minDim / density).coerceAtLeast(120f)
                val scaledFontSp = (minDimDp * 0.028f).coerceIn(7.5f, 10.5f).sp
                val dynamicLabelStyle = baseLabelStyle.copy(fontSize = scaledFontSp)

                val bustleRadius = minDim * 0.425f
                val hearthWallRadius = minDim * 0.345f
                val deadmanRadius = hearthWallRadius * 0.52f
                val nozzleInnerRadius = hearthWallRadius * 0.89f
                val labelRingRadius = minDim * 0.464f

                // Bustle Main Air Ring
                drawCircle(
                    color = TelemetryCyan.copy(alpha = 0.28f),
                    radius = bustleRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = (minDim * 0.008f).coerceIn(3f, 6.5f))
                )

                // Hearth Wall (10.5 m ID)
                drawCircle(
                    color = surfaceVariant.copy(alpha = 0.45f),
                    radius = hearthWallRadius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = outlineColor.copy(alpha = 0.85f),
                    radius = hearthWallRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = (minDim * 0.005f).coerceIn(2f, 4f))
                )

                // Packed Deadman Core (colored by Deadman Voidage & Temperature)
                val deadmanAlpha = (0.35f + (0.50f - snapshot.deadmanVoidage).coerceIn(0.05f, 0.35f)).coerceIn(0.30f, 0.72f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF334155).copy(alpha = deadmanAlpha),
                            MoltenOrange.copy(alpha = 0.25f)
                        ),
                        center = Offset(cx, cy),
                        radius = deadmanRadius
                    ),
                    radius = deadmanRadius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = MoltenAmber.copy(alpha = 0.45f),
                    radius = deadmanRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5f)
                )

                // Raceway Penetration Ring & Combustion Plumes for each of the 26 Tuyeres
                val hearthRadiusM = BlastFurnacePhysicsEngine.furnaceRadiusAt(BlastFurnacePhysicsEngine.TUYERE_ELEVATION_M)
                val normPenetration = (snapshot.racewayPenetrationM / hearthRadiusM).coerceIn(0.08f, 0.52f)
                val flameReachPx = hearthWallRadius * normPenetration
                val pulse = 0.92f + 0.08f * sin(animPhase * 4.5f)
                val diaScale = (inputs.tuyereDiameterMm / 125f).coerceIn(0.55f, 1.7f)

                for (i in 0 until tuyereCount) {
                    val theta = (i.toFloat() / tuyereCount) * 2f * PI.toFloat() - (PI.toFloat() / 2f)
                    val ux = cos(theta)
                    val uy = sin(theta)
                    val px = -uy
                    val py = ux

                    val isWorking = states[i]
                    val pBustle = Offset(cx + ux * bustleRadius, cy + uy * bustleRadius)
                    val pWall = Offset(cx + ux * hearthWallRadius, cy + uy * hearthWallRadius)
                    val pNozzleTip = Offset(cx + ux * nozzleInnerRadius, cy + uy * nozzleInnerRadius)

                    if (isWorking) {
                        // Hot blast gooseneck / tuyere body
                        drawLine(
                            color = MoltenAmber,
                            start = pBustle,
                            end = pNozzleTip,
                            strokeWidth = (minDim * 0.0048f * diaScale).coerceIn(1.8f, 6.2f),
                            cap = StrokeCap.Round
                        )

                        // Raceway combustion cavity plume extending inward into the burden/deadman annulus
                        val plumeTip = Offset(
                            cx + ux * (nozzleInnerRadius - flameReachPx * pulse),
                            cy + uy * (nozzleInnerRadius - flameReachPx * pulse)
                        )
                        val plumeMid = Offset(
                            cx + ux * (nozzleInnerRadius - flameReachPx * 0.48f),
                            cy + uy * (nozzleInnerRadius - flameReachPx * 0.48f)
                        )
                        val halfFlare = (minDim * 0.024f * diaScale).coerceIn(4f, 16f)
                        val plumePath = Path().apply {
                            moveTo(pNozzleTip.x, pNozzleTip.y)
                            lineTo(plumeMid.x + px * halfFlare, plumeMid.y + py * halfFlare)
                            lineTo(plumeTip.x, plumeTip.y)
                            lineTo(plumeMid.x - px * halfFlare, plumeMid.y - py * halfFlare)
                            close()
                        }
                        drawPath(
                            path = plumePath,
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFFBEB).copy(alpha = 0.95f),
                                    MoltenOrange.copy(alpha = 0.72f),
                                    MoltenAmber.copy(alpha = 0.18f)
                                ),
                                center = pNozzleTip,
                                radius = (flameReachPx * 1.15f).coerceAtLeast(14f)
                            )
                        )
                    } else {
                        // Plugged / inactive tuyere
                        drawLine(
                            color = HearthCrimson.copy(alpha = 0.7f),
                            start = pBustle,
                            end = pWall,
                            strokeWidth = (minDim * 0.0034f).coerceIn(1.5f, 2.8f),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = HearthCrimson,
                            radius = (minDim * 0.006f).coerceIn(2.6f, 4.5f),
                            center = pWall
                        )
                    }

                    // Selectable Tuyere Port Marker on Bustle Ring
                    val markerColor = if (isWorking) MoltenOrange else HearthCrimson
                    val baseR = (minDim * 0.0085f).coerceIn(3.8f, 6.2f)
                    val ringRadius = if (i == lastSelectedTuyere) baseR * 1.28f else baseR
                    drawCircle(
                        color = if (isWorking) markerColor else Color(0xFF1F2937),
                        radius = ringRadius,
                        center = pBustle
                    )
                    drawCircle(
                        color = if (i == lastSelectedTuyere) TelemetryCyan else markerColor,
                        radius = ringRadius,
                        center = pBustle,
                        style = Stroke(width = if (i == lastSelectedTuyere) 2.2f else 1.4f)
                    )

                    // Number every tuyere (#1..#26)
                    val labelText = "${i + 1}"
                    val measured = textMeasurer.measure(labelText, dynamicLabelStyle)
                    val lx = cx + ux * labelRingRadius - measured.size.width * 0.5f
                    val ly = cy + uy * labelRingRadius - measured.size.height * 0.5f
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(lx, ly),
                        color = if (isWorking) dynamicLabelStyle.color else HearthCrimson
                    )
                }
            }

            // Center Deadman Overlay Readout
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Deadman",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "ε = ${String.format("%.1f", snapshot.deadmanVoidage * 100f)}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MoltenAmber
                )
                Text(
                    text = "Jet ${String.format("%.2f", snapshot.racewayPenetrationM)}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryCyan
                )
            }
        }
    }

    @Composable
    fun QuickPatternChips(wrapFlow: Boolean) {
        if (wrapFlow) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { true }) },
                    modifier = Modifier.testTag("tuyere_preset_all_on"),
                    label = { Text("All 26 Open", style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(labelColor = EmeraldOptimal)
                )
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { idx -> idx % 2 == 0 }) },
                    modifier = Modifier.testTag("tuyere_preset_alternate"),
                    label = { Text("Alternate (13)", style = MaterialTheme.typography.labelSmall) }
                )
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { idx -> idx != 0 && idx != 13 }) },
                    modifier = Modifier.testTag("tuyere_preset_opposite_pair"),
                    label = { Text("Plug #1 & #14", style = MaterialTheme.typography.labelSmall) }
                )
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { idx -> idx !in 0..5 }) },
                    modifier = Modifier.testTag("tuyere_preset_sector_plug"),
                    label = { Text("Plug Sector (6)", style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(labelColor = MoltenAmber)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { true }) },
                    modifier = Modifier.testTag("tuyere_preset_all_on"),
                    label = { Text("All 26 Open", style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(labelColor = EmeraldOptimal)
                )
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { idx -> idx % 2 == 0 }) },
                    modifier = Modifier.testTag("tuyere_preset_alternate"),
                    label = { Text("Alternate (13)", style = MaterialTheme.typography.labelSmall) }
                )
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { idx -> idx != 0 && idx != 13 }) },
                    modifier = Modifier.testTag("tuyere_preset_opposite_pair"),
                    label = { Text("Plug #1 & #14", style = MaterialTheme.typography.labelSmall) }
                )
                AssistChip(
                    onClick = { onSetTuyereStates(List(tuyereCount) { idx -> idx !in 0..5 }) },
                    modifier = Modifier.testTag("tuyere_preset_sector_plug"),
                    label = { Text("Plug Sector (6)", style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(labelColor = MoltenAmber)
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscapeCompact = maxHeight < 430.dp && maxWidth >= 340.dp

        if (isLandscapeCompact) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeaderRow(compact = true)
                    TuyereRingCanvasBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tap ring #1–#26 • Area ${String.format("%.3f", snapshot.totalTuyereAreaM2)} m² • Jet ${String.format("%.2f", snapshot.racewayPenetrationM)}m • DM ε ${String.format("%.1f", snapshot.deadmanVoidage * 100f)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }

                    QuickPatternChips(wrapFlow = true)

                    DualSliderNumberRow(
                        label = "Tuyere Nozzle Diameter",
                        unit = "mm",
                        value = inputs.tuyereDiameterMm,
                        valueRange = 60f..220f,
                        decimals = 0,
                        accent = MoltenOrange,
                        testTag = "slider_tuyere_diameter_topdown",
                        onValueChange = onUpdateTuyereDiameter
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeaderRow(compact = false)
                TuyereRingCanvasBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                QuickPatternChips(wrapFlow = false)
                DualSliderNumberRow(
                    label = "Tuyere Nozzle Diameter",
                    unit = "mm",
                    value = inputs.tuyereDiameterMm,
                    valueRange = 60f..220f,
                    decimals = 0,
                    accent = MoltenOrange,
                    testTag = "slider_tuyere_diameter_topdown",
                    onValueChange = onUpdateTuyereDiameter
                )
            }
        }
    }
}
