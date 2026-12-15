package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.simulation.BlastFurnaceInputs
import com.example.simulation.SimulationSnapshot
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.VioletBurden
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BurdenDistributionView(
    inputs: BlastFurnaceInputs,
    snapshot: SimulationSnapshot,
    modifier: Modifier = Modifier
) {
    val radial = snapshot.radialBurdenProfile
    if (radial.isEmpty()) return

    // Build symmetric -1.0 .. 0.0 .. +1.0 radial curves so shape (V, M, Flat, W) is crystal clear
    val symmetric = radial.reversed().dropLast(1) + radial
    val symmetricLabels = "-R Wall  •  Center (0)  •  +R Wall"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("burden_distribution_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CalculatedVoidagesSummaryCard(snapshot = snapshot)
        }

        item {
            BrinkmanFlowSummaryCard(snapshot = snapshot)
        }

        item {
            BurdenCrossSectionCard(
                inputs = inputs,
                snapshot = snapshot
            )
        }

        item {
            MultiLineChartCard(
                title = "Radial Ore/Coke Ratio & Brinkman Gas Velocity",
                subtitle = "Darcy–Brinkman–Forchheimer radial velocity with viscous wall boundary (δB) & series ore/coke layers",
                xLeftLabel = "-R Wall",
                xRightLabel = "+R Wall  ($symmetricLabels)",
                seriesList = listOf(
                    ChartSeries(
                        label = "Local O/C Ratio",
                        latestText = "${String.format("%.2f", inputs.oreToCokeRatio)} avg",
                        color = VioletBurden,
                        values = symmetric.map { it.localOreToCoke },
                        fillArea = true
                    ),
                    ChartSeries(
                        label = "Gas Velocity Ratio",
                        latestText = "${String.format("%.2f", snapshot.centralGasFlowIndex)}× C/W",
                        color = TelemetryCyan,
                        values = symmetric.map { it.gasVelocityRatio }
                    )
                ),
                normalizedDualScale = true
            )
        }

        item {
            MultiLineChartCard(
                title = "Radial Top Gas Temp & Bed Voidage",
                subtitle = "Higher central coke concentration opens voidage and peaks center gas temperature",
                xLeftLabel = "-R Wall",
                xRightLabel = "+R Wall",
                seriesList = listOf(
                    ChartSeries(
                        label = "Top Gas T (°C)",
                        latestText = "${radial.first().topGasTempRadialC.toInt()}°C ctr",
                        color = MoltenOrange,
                        values = symmetric.map { it.topGasTempRadialC },
                        fillArea = true
                    ),
                    ChartSeries(
                        label = "Voidage ε (%)",
                        latestText = "${(radial.first().voidage * 100).toInt()}% ctr",
                        color = EmeraldOptimal,
                        values = symmetric.map { it.voidage * 100f }
                    )
                ),
                normalizedDualScale = true
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun BurdenCrossSectionCard(
    inputs: BlastFurnaceInputs,
    snapshot: SimulationSnapshot
) {
    val radial = snapshot.radialBurdenProfile
    val outlineColor = MaterialTheme.colorScheme.outline
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Burden Shape & Layer Cross-Section",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = snapshot.burdenShapeMode.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LegendPill("Iron Ore Layer", VioletBurden)
                LegendPill("Coke Layer", Color(0xFF94A3B8))
                LegendPill("Center Coke", MoltenAmber)
                LegendPill("Gas Flow", TelemetryCyan)
            }

            // Cross-section diagram Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceVariantColor.copy(alpha = 0.35f))
                    .testTag("burden_cross_section_canvas")
            ) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val throatHalfW = w * 0.34f
                val stackBottomHalfW = w * 0.45f
                val topY = 26f
                val stockBaseY = 74f
                val bottomY = h - 14f

                // Furnace throat & upper stack silhouette walls
                val leftWallTop = Offset(cx - throatHalfW, topY)
                val leftWallThroatKnee = Offset(cx - throatHalfW, stockBaseY + 12f)
                val leftWallBottom = Offset(cx - stackBottomHalfW, bottomY)
                val rightWallTop = Offset(cx + throatHalfW, topY)
                val rightWallThroatKnee = Offset(cx + throatHalfW, stockBaseY + 12f)
                val rightWallBottom = Offset(cx + stackBottomHalfW, bottomY)

                drawLine(outlineColor, leftWallTop, leftWallThroatKnee, strokeWidth = 3f)
                drawLine(outlineColor, leftWallThroatKnee, leftWallBottom, strokeWidth = 3f)
                drawLine(outlineColor, rightWallTop, rightWallThroatKnee, strokeWidth = 3f)
                drawLine(outlineColor, rightWallThroatKnee, rightWallBottom, strokeWidth = 3f)

                // Draw rotating bell-less chute at top center
                val tiltRad = (inputs.chuteTiltAngleDeg * PI.toFloat() / 180f)
                val chuteLen = 38f
                val pivot = Offset(cx, 8f)
                val chuteEnd = Offset(cx + sin(tiltRad) * chuteLen, 8f + cos(tiltRad) * chuteLen)
                drawLine(
                    color = TelemetryCyan,
                    start = pivot,
                    end = chuteEnd,
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
                // Dashed falling stream
                val streamTargetX = cx + sin(tiltRad) * (throatHalfW * 1.15f)
                drawLine(
                    color = VioletBurden.copy(alpha = 0.75f),
                    start = chuteEnd,
                    end = Offset(streamTargetX.coerceIn(cx - throatHalfW + 8f, cx + throatHalfW - 8f), stockBaseY),
                    strokeWidth = 2.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                )

                // Symmetric radial points (-1..0..+1)
                val bins = radial.size
                val totalSym = bins * 2 - 1

                fun xForSym(idx: Int, halfWidth: Float): Float {
                    val normSigned = (idx.toFloat() / (totalSym - 1)) * 2f - 1f
                    return cx + normSigned * halfWidth
                }

                fun stockOffsetForSym(idx: Int): Float {
                    val distFromCenter = kotlin.math.abs(idx - (bins - 1))
                    return radial[distFromCenter.coerceIn(0, bins - 1)].stocklineOffsetM
                }

                fun oreRatioForSym(idx: Int): Float {
                    val distFromCenter = kotlin.math.abs(idx - (bins - 1))
                    val node = radial[distFromCenter.coerceIn(0, bins - 1)]
                    return (node.oreLayerThicknessMm / (node.oreLayerThicknessMm + node.cokeLayerThicknessMm).coerceAtLeast(1f))
                }

                // Draw 5 alternating Ore & Coke layers following exact stockline contour
                val layerCount = 5
                val depthStep = (bottomY - stockBaseY) / layerCount
                val batchFactor = (inputs.batchWeightTons / 75f).coerceIn(0.75f, 1.25f)

                for (l in 0 until layerCount) {
                    val fracY = (l.toFloat() / layerCount)
                    val halfW = throatHalfW + (stackBottomHalfW - throatHalfW) * fracY
                    val yTopLayer = stockBaseY + l * depthStep
                    val yNextLayer = (yTopLayer + depthStep * 0.94f).coerceAtMost(bottomY)

                    // Split into Ore sub-band and Coke sub-band with thickness modulated radially
                    val orePath = Path()
                    val cokePath = Path()

                    // Top edge of ore layer (follows stocklineOffsetM)
                    for (i in 0 until totalSym) {
                        val x = xForSym(i, halfW)
                        val y = yTopLayer + stockOffsetForSym(i) * 14f
                        if (i == 0) orePath.moveTo(x, y) else orePath.lineTo(x, y)
                    }
                    // Bottom edge of ore / top edge of coke
                    for (i in totalSym - 1 downTo 0) {
                        val x = xForSym(i, halfW)
                        val oreFrac = oreRatioForSym(i)
                        val yMid = yTopLayer + (yNextLayer - yTopLayer) * oreFrac * batchFactor.coerceAtMost(1.05f) + stockOffsetForSym(i) * 14f
                        orePath.lineTo(x, yMid.coerceAtMost(bottomY))
                    }
                    orePath.close()
                    drawPath(orePath, color = VioletBurden.copy(alpha = 0.62f))
                    drawPath(orePath, color = VioletBurden, style = Stroke(width = 1.3f))

                    // Coke band directly beneath ore band
                    for (i in 0 until totalSym) {
                        val x = xForSym(i, halfW)
                        val oreFrac = oreRatioForSym(i)
                        val yMid = yTopLayer + (yNextLayer - yTopLayer) * oreFrac * batchFactor.coerceAtMost(1.05f) + stockOffsetForSym(i) * 14f
                        if (i == 0) cokePath.moveTo(x, yMid.coerceAtMost(bottomY)) else cokePath.lineTo(x, yMid.coerceAtMost(bottomY))
                    }
                    for (i in totalSym - 1 downTo 0) {
                        val x = xForSym(i, halfW)
                        val yBot = yNextLayer + stockOffsetForSym(i) * 14f
                        cokePath.lineTo(x, yBot.coerceAtMost(bottomY))
                    }
                    cokePath.close()
                    drawPath(cokePath, color = Color(0xFF64748B).copy(alpha = 0.55f))
                }

                // Center Coke Chimney Highlight
                if (inputs.centerCokeRatioPct > 8f) {
                    val chimneyHalfW = 8f + (inputs.centerCokeRatioPct / 35f) * 26f
                    drawRect(
                        color = MoltenAmber.copy(alpha = 0.34f),
                        topLeft = Offset(cx - chimneyHalfW, stockBaseY + 2f),
                        size = androidx.compose.ui.geometry.Size(chimneyHalfW * 2f, bottomY - stockBaseY - 4f)
                    )
                }

                // Upward Gas Velocity Arrows across radial profile
                val sampleCols = listOf(1, 4, 8, 12, 16, 20, 23)
                for (col in sampleCols) {
                    val idx = col.coerceIn(0, totalSym - 1)
                    val dist = kotlin.math.abs(idx - (bins - 1)).coerceIn(0, bins - 1)
                    val gRatio = radial[dist].gasVelocityRatio
                    val x = xForSym(idx, throatHalfW * 0.96f)
                    val arrowLen = (14f + gRatio * 18f).coerceIn(14f, 46f)
                    val yStart = bottomY - 12f
                    val yEnd = yStart - arrowLen
                    drawLine(
                        color = TelemetryCyan,
                        start = Offset(x, yStart),
                        end = Offset(x, yEnd),
                        strokeWidth = 2.4f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = TelemetryCyan,
                        radius = 3.2f,
                        center = Offset(x, yEnd)
                    )
                }
            }

            // Summary metrics row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BurdenStatPill(
                    label = "Cohesive Shape",
                    value = snapshot.cohesiveZoneShape.label,
                    accent = MoltenOrange,
                    modifier = Modifier.weight(1.2f)
                )
                BurdenStatPill(
                    label = "Center/Wall Gas",
                    value = "${String.format("%.2f", snapshot.centralGasFlowIndex)}×",
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1f)
                )
                BurdenStatPill(
                    label = "Descent Speed",
                    value = "${String.format("%.1f", snapshot.burdenDescentRateMPerHr)} m/h",
                    accent = MoltenAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LegendPill(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BurdenStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun CalculatedVoidagesSummaryCard(snapshot: SimulationSnapshot) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calculated_voidages_summary_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calculated Zone Voidages (ε)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${snapshot.furnaceWorkingVolumeM3.toInt()} m³ BF",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TelemetryCyan
                )
            }
            Text(
                text = "Derived from input particle diameters, particle densities & bulk densities",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BurdenStatPill(
                    label = "Burden ε",
                    value = "${String.format("%.1f", snapshot.burdenVoidage * 100f)}%",
                    accent = EmeraldOptimal,
                    modifier = Modifier.weight(1f)
                )
                BurdenStatPill(
                    label = "Cohesive Zone ε",
                    value = "${String.format("%.1f", snapshot.cohesiveZoneVoidage * 100f)}%",
                    accent = VioletBurden,
                    modifier = Modifier.weight(1f)
                )
                BurdenStatPill(
                    label = "Deadman ε",
                    value = "${String.format("%.1f", snapshot.deadmanVoidage * 100f)}%",
                    accent = MoltenAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BrinkmanFlowSummaryCard(snapshot: SimulationSnapshot) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brinkman_flow_summary_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Darcy–Brinkman–Forchheimer Flow",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "δB = ${String.format("%.2f", snapshot.brinkmanWallBoundaryLayerM)} m",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TelemetryCyan
                )
            }
            Text(
                text = "Stack alternating ore (d=${String.format("%.1f", snapshot.ferrousAvgDiameterMm)}mm) + coke (d=${String.format("%.1f", snapshot.cokeAvgDiameterMm)}mm) in series; melted lower zone uses coke-only solid.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BurdenStatPill(
                    label = "Stack K_series",
                    value = "${String.format("%.2f", snapshot.stackSeriesPermeabilityE6)}e-6",
                    accent = VioletBurden,
                    modifier = Modifier.weight(1f)
                )
                BurdenStatPill(
                    label = "CZ / DM K_coke",
                    value = "${String.format("%.2f", snapshot.cohesiveZoneCokePermeabilityE6)} / ${String.format("%.2f", snapshot.lowerZoneCokePermeabilityE6)}",
                    accent = MoltenAmber,
                    modifier = Modifier.weight(1.25f)
                )
                BurdenStatPill(
                    label = "ΔP Stack / Lower",
                    value = "${snapshot.upperStackDeltaPKPa.toInt()} / ${snapshot.lowerZoneDeltaPKPa.toInt()} kPa",
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1.1f)
                )
            }
        }
    }
}


