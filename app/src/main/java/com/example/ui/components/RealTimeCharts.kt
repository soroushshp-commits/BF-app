package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.simulation.SimulationSnapshot
import com.example.simulation.TelemetryHistoryPoint
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.HearthCrimson
import com.example.ui.theme.IndigoVapor
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.VioletBurden

data class ChartSeries(
    val label: String,
    val latestText: String,
    val color: Color,
    val values: List<Float>,
    val fillArea: Boolean = false
)

@Composable
fun RealTimeGraphsView(
    inputs: com.example.simulation.BlastFurnaceInputs,
    snapshot: SimulationSnapshot,
    history: List<TelemetryHistoryPoint>,
    modifier: Modifier = Modifier
) {
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Live Trends, 1 = Axial Profiles, 2 = Burden Shape

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("graph_mode_toggle")
        ) {
            listOf("Live Trends", "Axial (0–28m)", "Burden Shape").forEachIndexed { idx, title ->
                SegmentedButton(
                    selected = modeIndex == idx,
                    onClick = { modeIndex = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    modifier = Modifier.testTag("graph_tab_$idx")
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        when (modeIndex) {
            0 -> LiveTimeSeriesList(snapshot = snapshot, history = history)
            1 -> AxialProfileChartsList(snapshot = snapshot)
            else -> BurdenDistributionView(inputs = inputs, snapshot = snapshot)
        }
    }
}

@Composable
private fun LiveTimeSeriesList(
    snapshot: SimulationSnapshot,
    history: List<TelemetryHistoryPoint>
) {
    val xStartLabel = history.firstOrNull()?.let { "${String.format("%.1f", it.timeMin)}m" } ?: "0.0m"
    val xEndLabel = history.lastOrNull()?.let { "${String.format("%.1f", it.timeMin)}m" } ?: "0.0m"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("live_trends_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MultiLineChartCard(
                title = "Hot Metal Output & Temperature",
                subtitle = "Real-time tapping rate (t/h) & hearth temperature (°C)",
                xLeftLabel = xStartLabel,
                xRightLabel = xEndLabel,
                seriesList = listOf(
                    ChartSeries(
                        label = "Output (t/h)",
                        latestText = "${String.format("%.1f", snapshot.hotMetalProductionTph)} t/h",
                        color = MoltenOrange,
                        values = history.map { it.hotMetalTph },
                        fillArea = true
                    ),
                    ChartSeries(
                        label = "HM Temp (°C)",
                        latestText = "${snapshot.hotMetalTempC.toInt()} °C",
                        color = MoltenAmber,
                        values = history.map { it.hotMetalTempC }
                    )
                ),
                normalizedDualScale = true
            )
        }

        item {
            MultiLineChartCard(
                title = "Pressure Drop (ΔP) & Gas Utilization (ηCO)",
                subtitle = "Burden permeability resistance vs indirect CO conversion",
                xLeftLabel = xStartLabel,
                xRightLabel = xEndLabel,
                seriesList = listOf(
                    ChartSeries(
                        label = "ΔP (kPa)",
                        latestText = "${snapshot.totalPressureDropKPa.toInt()} kPa",
                        color = HearthCrimson,
                        values = history.map { it.deltaPKPa },
                        fillArea = true
                    ),
                    ChartSeries(
                        label = "ηCO (%)",
                        latestText = "${String.format("%.1f", snapshot.gasUtilizationEtaCo)}%",
                        color = TelemetryCyan,
                        values = history.map { it.etaCoPct }
                    )
                ),
                normalizedDualScale = true
            )
        }

        item {
            MultiLineChartCard(
                title = "Raceway Flame (RAFT) & Top Gas Temp",
                subtitle = "Tuyere adiabatic combustion vs throat off-gas temperature",
                xLeftLabel = xStartLabel,
                xRightLabel = xEndLabel,
                seriesList = listOf(
                    ChartSeries(
                        label = "RAFT (°C)",
                        latestText = "${snapshot.racewayAdiabaticFlameTempC.toInt()} °C",
                        color = MoltenAmber,
                        values = history.map { it.raftTempC },
                        fillArea = true
                    ),
                    ChartSeries(
                        label = "Top Gas (°C)",
                        latestText = "${snapshot.topGasTempC.toInt()} °C",
                        color = IndigoVapor,
                        values = history.map { it.topGasTempC }
                    )
                ),
                normalizedDualScale = true
            )
        }

        item {
            MultiLineChartCard(
                title = "Top Gas Composition (% vol)",
                subtitle = "Live CO, CO₂, and H₂ concentrations exiting throat",
                xLeftLabel = xStartLabel,
                xRightLabel = xEndLabel,
                seriesList = listOf(
                    ChartSeries(
                        label = "CO",
                        latestText = "${String.format("%.1f", snapshot.topGasComp.coPct)}%",
                        color = MoltenOrange,
                        values = history.map { it.coPct }
                    ),
                    ChartSeries(
                        label = "CO₂",
                        latestText = "${String.format("%.1f", snapshot.topGasComp.co2Pct)}%",
                        color = EmeraldOptimal,
                        values = history.map { it.co2Pct }
                    ),
                    ChartSeries(
                        label = "H₂",
                        latestText = "${String.format("%.1f", snapshot.topGasComp.h2Pct)}%",
                        color = TelemetryCyan,
                        values = history.map { it.h2Pct }
                    )
                ),
                normalizedDualScale = false
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AxialProfileChartsList(
    snapshot: SimulationSnapshot
) {
    val nodes = snapshot.axialProfile
    if (nodes.isEmpty()) return

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("axial_profiles_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MultiLineChartCard(
                title = "Axial Temperature Distribution T(z)",
                subtitle = "Core, mid-radius, and wall temperatures from Throat (0m) to Hearth (28m)",
                xLeftLabel = "0m Throat",
                xRightLabel = "28m Hearth",
                seriesList = listOf(
                    ChartSeries(
                        label = "Core T",
                        latestText = "${nodes.maxOf { it.coreTempC }.toInt()}°C peak",
                        color = MoltenOrange,
                        values = nodes.map { it.coreTempC },
                        fillArea = true
                    ),
                    ChartSeries(
                        label = "Mid-Radial T",
                        latestText = "${nodes[12].midTempC.toInt()}°C",
                        color = MoltenAmber,
                        values = nodes.map { it.midTempC }
                    ),
                    ChartSeries(
                        label = "Wall T",
                        latestText = "${nodes[12].wallTempC.toInt()}°C",
                        color = TelemetryCyan,
                        values = nodes.map { it.wallTempC }
                    )
                ),
                normalizedDualScale = false
            )
        }

        item {
            MultiLineChartCard(
                title = "Pressure P(z) & Gas Velocity v(z)",
                subtitle = "Ergun pressure drop across cohesive zone & interstitial gas speed",
                xLeftLabel = "0m Throat",
                xRightLabel = "28m Hearth",
                seriesList = listOf(
                    ChartSeries(
                        label = "Pressure (kPa)",
                        latestText = "${snapshot.blastPressureKPa.toInt()} kPa max",
                        color = HearthCrimson,
                        values = nodes.map { it.pressureKPa },
                        fillArea = true
                    ),
                    ChartSeries(
                        label = "Velocity (m/s)",
                        latestText = "${String.format("%.1f", nodes.maxOf { it.gasVelocityMs })} m/s",
                        color = TelemetryCyan,
                        values = nodes.map { it.gasVelocityMs }
                    )
                ),
                normalizedDualScale = true
            )
        }

        item {
            MultiLineChartCard(
                title = "Gas Species Profile (% vol vs Height)",
                subtitle = "CO consumption & CO₂ generation rising from raceway to throat",
                xLeftLabel = "0m Throat",
                xRightLabel = "28m Hearth",
                seriesList = listOf(
                    ChartSeries(
                        label = "CO %",
                        latestText = "${String.format("%.1f", snapshot.topGasComp.coPct)}→${String.format("%.1f", snapshot.racewayGasComp.coPct)}%",
                        color = MoltenOrange,
                        values = nodes.map { it.gasComposition.coPct }
                    ),
                    ChartSeries(
                        label = "CO₂ %",
                        latestText = "${String.format("%.1f", snapshot.topGasComp.co2Pct)}%",
                        color = EmeraldOptimal,
                        values = nodes.map { it.gasComposition.co2Pct }
                    ),
                    ChartSeries(
                        label = "H₂ %",
                        latestText = "${String.format("%.1f", snapshot.racewayGasComp.h2Pct)}%",
                        color = TelemetryCyan,
                        values = nodes.map { it.gasComposition.h2Pct }
                    )
                ),
                normalizedDualScale = false
            )
        }

        item {
            MultiLineChartCard(
                title = "Iron Ore Reduction Profile (% wt vs Height)",
                subtitle = "Stepwise reduction Fe₂O₃ → Fe₃O₄ → FeO → Metallic Fe",
                xLeftLabel = "0m Throat",
                xRightLabel = "28m Hearth",
                seriesList = listOf(
                    ChartSeries(
                        label = "Fe₂O₃",
                        latestText = "Ore",
                        color = VioletBurden,
                        values = nodes.map { it.solidComposition.fe2o3Pct }
                    ),
                    ChartSeries(
                        label = "Fe₃O₄",
                        latestText = "Upper",
                        color = IndigoVapor,
                        values = nodes.map { it.solidComposition.fe3o4Pct }
                    ),
                    ChartSeries(
                        label = "FeO",
                        latestText = "Reserve",
                        color = MoltenAmber,
                        values = nodes.map { it.solidComposition.feoPct }
                    ),
                    ChartSeries(
                        label = "Metallic Fe",
                        latestText = "${String.format("%.1f", snapshot.hotMetalComp.fePct)}%",
                        color = EmeraldOptimal,
                        values = nodes.map { it.solidComposition.metallicFePct },
                        fillArea = true
                    )
                ),
                normalizedDualScale = false
            )
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiLineChartCard(
    title: String,
    subtitle: String,
    xLeftLabel: String,
    xRightLabel: String,
    seriesList: List<ChartSeries>,
    normalizedDualScale: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Responsive Legend Chips FlowRow for narrow landscape panes
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                seriesList.forEach { series ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(series.color)
                        )
                        Column {
                            Text(
                                text = series.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = series.latestText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = series.color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
            ) {
                val padTop = 10f
                val padBottom = 10f
                val chartH = (size.height - padTop - padBottom).coerceAtLeast(20f)
                val chartW = size.width

                // Horizontal dashed gridlines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                for (g in 0..3) {
                    val gy = padTop + (g / 3f) * chartH
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, gy),
                        end = Offset(chartW, gy),
                        strokeWidth = 1f,
                        pathEffect = dashEffect
                    )
                }

                // Shared global min/max if not dual scale
                val globalMin = if (!normalizedDualScale) {
                    (seriesList.flatMap { it.values }.minOrNull() ?: 0f)
                } else 0f
                val globalMax = if (!normalizedDualScale) {
                    (seriesList.flatMap { it.values }.maxOrNull() ?: 100f)
                } else 100f

                seriesList.forEach { series ->
                    val vals = series.values
                    if (vals.size < 2) return@forEach

                    val rawMin = if (normalizedDualScale) (vals.minOrNull() ?: 0f) else globalMin
                    val rawMax = if (normalizedDualScale) (vals.maxOrNull() ?: 1f) else globalMax
                    val span = (rawMax - rawMin).coerceAtLeast(if (rawMax > 10f) rawMax * 0.08f else 2f)
                    val sMin = rawMin - span * 0.08f
                    val sMax = rawMax + span * 0.08f

                    val linePath = Path()
                    val fillPath = Path()
                    var lastOffset = Offset.Zero

                    vals.forEachIndexed { idx, v ->
                        val x = (idx.toFloat() / (vals.size - 1)) * chartW
                        val normY = ((v - sMin) / (sMax - sMin).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                        val y = padTop + chartH * (1f - normY)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, padTop + chartH)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        if (idx == vals.lastIndex) {
                            lastOffset = Offset(x, y)
                        }
                    }

                    if (series.fillArea) {
                        fillPath.lineTo(lastOffset.x, padTop + chartH)
                        fillPath.close()
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    series.color.copy(alpha = 0.28f),
                                    series.color.copy(alpha = 0.02f)
                                )
                            )
                        )
                    }

                    drawPath(
                        path = linePath,
                        color = series.color,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Live endpoint marker
                    drawCircle(
                        color = series.color.copy(alpha = 0.28f),
                        radius = 8f,
                        center = lastOffset
                    )
                    drawCircle(
                        color = series.color,
                        radius = 4f,
                        center = lastOffset
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = xLeftLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = xRightLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
