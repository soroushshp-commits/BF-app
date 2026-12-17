package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.simulation.AxialNode
import com.example.simulation.BlastFurnaceInputs
import com.example.simulation.BlastFurnacePhysicsEngine
import com.example.simulation.BurdenShapeMode
import com.example.simulation.CohesiveZoneShape
import com.example.simulation.RadialBurdenNode
import com.example.simulation.SimulationSnapshot
import com.example.simulation.ThermalZoneId
import com.example.ui.theme.HearthCrimson
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.VioletBurden
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val depth: Float,
    val scale: Float
)

private data class VectorArrow3D(
    val start: Vec3,
    val end: Vec3,
    val depth: Float,
    val color: Color,
    val strokeWidth: Float
)

@Composable
fun Furnace3DVisualizerCard(
    inputs: BlastFurnaceInputs,
    snapshot: SimulationSnapshot,
    selectedZone: ThermalZoneId,
    cutawayEnabled: Boolean,
    showFlowVectors: Boolean,
    showThermalZones: Boolean,
    showBurdenLayers: Boolean,
    autoRotate: Boolean,
    isRunning: Boolean,
    onSelectZone: (ThermalZoneId) -> Unit,
    onToggleCutaway: () -> Unit,
    onToggleFlowVectors: () -> Unit,
    onToggleThermalZones: () -> Unit,
    onToggleBurdenLayers: () -> Unit,
    onToggleAutoRotate: () -> Unit,
    onToggleTuyere: (Int) -> Unit,
    onSetTuyereStates: (List<Boolean>) -> Unit,
    onUpdateTuyereDiameter: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var yaw by remember { mutableFloatStateOf(0.42f) }
    var pitch by remember { mutableFloatStateOf(0.24f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var animPhase by remember { mutableFloatStateOf(0f) }
    var viewModeIndex by remember { mutableIntStateOf(0) } // 0 = 3D Cutaway, 1 = Top-Down 26 Tuyeres
    var showCompactZoneDetails by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, autoRotate) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (isRunning) {
                        animPhase = (animPhase + dt * (0.45f + snapshot.shaftGasVelocityMs * 0.12f)) % 1000f
                    }
                    if (autoRotate && viewModeIndex == 0) {
                        yaw = (yaw + dt * 0.42f) % (2f * PI.toFloat())
                    }
                }
                lastNanos = nanos
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactHeight = maxHeight < 460.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 8.dp)
        ) {
            // Mode Selector: 3D Cutaway vs Top-Down 26 Tuyeres
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("furnace_view_mode_toggle")
            ) {
                listOf(
                    "3D Thermal (2,000 m³)",
                    "Top-Down Tuyeres (${snapshot.activeTuyereCount}/26)"
                ).forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = viewModeIndex == idx,
                        onClick = { viewModeIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                        modifier = Modifier.testTag("furnace_view_tab_$idx")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Viewport Container (3D Cutaway OR Interactive 26-Tuyere Top-Down)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(if (isCompactHeight) 16.dp else 20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            ) {
                if (viewModeIndex == 1) {
                    TuyereTopDownView(
                        inputs = inputs,
                        snapshot = snapshot,
                        animPhase = animPhase,
                        onToggleTuyere = onToggleTuyere,
                        onSetTuyereStates = onSetTuyereStates,
                        onUpdateTuyereDiameter = onUpdateTuyereDiameter
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val outlineColor = MaterialTheme.colorScheme.outline
                        val surfaceColor = MaterialTheme.colorScheme.surface
                        val highlightCyan = TelemetryCyan

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("furnace_3d_canvas")
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        yaw += dragAmount.x * 0.0085f
                                        pitch = (pitch + dragAmount.y * 0.0065f).coerceIn(-0.62f, 0.78f)
                                    }
                                }
                        ) {
                            drawFurnace3DScene(
                                inputs = inputs,
                                snapshot = snapshot,
                                selectedZone = selectedZone,
                                yaw = yaw,
                                pitch = pitch,
                                zoom = zoom,
                                animPhase = animPhase,
                                cutawayEnabled = cutawayEnabled,
                                showFlowVectors = showFlowVectors,
                                showThermalZones = showThermalZones,
                                showBurdenLayers = showBurdenLayers,
                                shellColor = outlineColor,
                                bgColor = surfaceColor,
                                highlightColor = highlightCyan
                            )
                        }

                        // Top-left Thermal & Pressure Color Legend
                        ThermalAndPressureLegend(
                            snapshot = snapshot,
                            compact = isCompactHeight,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(if (isCompactHeight) 8.dp else 12.dp)
                        )

                        // Top-right 3D Camera & Layer Controls (3x2 grid in compact height, column in portrait)
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(if (isCompactHeight) 6.dp else 10.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            val iconSize = if (isCompactHeight) 18.dp else 22.dp
                            if (isCompactHeight) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(2.dp)
                                ) {
                                    Row {
                                        IconButton(
                                            onClick = onToggleCutaway,
                                            modifier = Modifier.testTag("toggle_cutaway_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Visibility,
                                                contentDescription = "Toggle cutaway shell",
                                                tint = if (cutawayEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(iconSize)
                                            )
                                        }
                                        IconButton(
                                            onClick = onToggleFlowVectors,
                                            modifier = Modifier.testTag("toggle_vectors_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Air,
                                                contentDescription = "Toggle flow vectors",
                                                tint = if (showFlowVectors) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(iconSize)
                                            )
                                        }
                                        IconButton(
                                            onClick = onToggleThermalZones,
                                            modifier = Modifier.testTag("toggle_zones_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Layers,
                                                contentDescription = "Toggle thermal zones",
                                                tint = if (showThermalZones) MoltenAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(iconSize)
                                            )
                                        }
                                    }
                                    Row {
                                        IconButton(
                                            onClick = onToggleBurdenLayers,
                                            modifier = Modifier.testTag("toggle_burden_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Grain,
                                                contentDescription = "Toggle burden layers",
                                                tint = if (showBurdenLayers) VioletBurden else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(iconSize)
                                            )
                                        }
                                        IconButton(
                                            onClick = onToggleAutoRotate,
                                            modifier = Modifier.testTag("toggle_autorotate_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.RotateRight,
                                                contentDescription = "Toggle auto spin",
                                                tint = if (autoRotate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(iconSize)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                yaw = 0.42f
                                                pitch = 0.24f
                                                zoom = 1.0f
                                            },
                                            modifier = Modifier.testTag("reset_3d_camera_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CenterFocusStrong,
                                                contentDescription = "Reset 3D camera",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(iconSize)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(2.dp)
                                ) {
                                    IconButton(
                                        onClick = onToggleCutaway,
                                        modifier = Modifier.testTag("toggle_cutaway_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Visibility,
                                            contentDescription = "Toggle cutaway shell",
                                            tint = if (cutawayEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = onToggleFlowVectors,
                                        modifier = Modifier.testTag("toggle_vectors_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Air,
                                            contentDescription = "Toggle flow vectors",
                                            tint = if (showFlowVectors) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = onToggleThermalZones,
                                        modifier = Modifier.testTag("toggle_zones_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Layers,
                                            contentDescription = "Toggle thermal zones",
                                            tint = if (showThermalZones) MoltenAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = onToggleBurdenLayers,
                                        modifier = Modifier.testTag("toggle_burden_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Grain,
                                            contentDescription = "Toggle burden layers",
                                            tint = if (showBurdenLayers) VioletBurden else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = onToggleAutoRotate,
                                        modifier = Modifier.testTag("toggle_autorotate_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RotateRight,
                                            contentDescription = "Toggle auto spin",
                                            tint = if (autoRotate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            yaw = 0.42f
                                            pitch = 0.24f
                                            zoom = 1.0f
                                        },
                                        modifier = Modifier.testTag("reset_3d_camera_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CenterFocusStrong,
                                            contentDescription = "Reset 3D camera",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom-left Touch Orbit Hint & Zoom Pill
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(if (isCompactHeight) 8.dp else 12.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                if (!isCompactHeight) {
                                    Text(
                                        text = "Drag to orbit 3D",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                                Surface(
                                    onClick = { zoom = if (zoom < 1.25f) 1.35f else 1.0f },
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = if (zoom > 1.1f) "1.35×" else "1.0×",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Bottom-right Tuyere & Cohesive Telemetry Badge
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(if (isCompactHeight) 8.dp else 12.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${snapshot.burdenShapeMode.shortLabel} • ${snapshot.cohesiveZoneShape.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VioletBurden,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${snapshot.activeTuyereCount}/26 Tuyeres • ${snapshot.racewayGasVelocityMs.toInt()} m/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TelemetryCyan,
                                    maxLines = 1
                                )
                            }
                        }

                        // Compact-height expandable Zone Inspector Overlay
                        val selectedSummaryOverlay = snapshot.zones.find { it.id == selectedZone }
                        if (isCompactHeight && showCompactZoneDetails && selectedSummaryOverlay != null) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(8.dp)
                                    .testTag("selected_zone_inspector"),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${selectedZone.title} (${selectedZone.elevationRangeM})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(onClick = { showCompactZoneDetails = false }) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Close zone details",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = selectedZone.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        MiniZoneMetric(
                                            label = "Avg / Peak",
                                            value = "${selectedSummaryOverlay.avgTempC.toInt()}/${selectedSummaryOverlay.peakTempC.toInt()}°C",
                                            accent = temperatureToColor(selectedSummaryOverlay.peakTempC),
                                            modifier = Modifier.weight(1f)
                                        )
                                        MiniZoneMetric(
                                            label = "Pressure",
                                            value = "${selectedSummaryOverlay.avgPressureKPa.toInt()} kPa",
                                            accent = TelemetryCyan,
                                            modifier = Modifier.weight(1f)
                                        )
                                        MiniZoneMetric(
                                            label = "Gas",
                                            value = "${String.format("%.1f", selectedSummaryOverlay.avgGasVelocityMs)} m/s",
                                            accent = MoltenAmber,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Zone Selector Strip + Compact Details Trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThermalZoneId.entries.forEach { zone ->
                        val isSelected = zone == selectedZone
                        val zoneSummary = snapshot.zones.find { it.id == zone }
                        val badgeTemp = zoneSummary?.avgTempC?.toInt() ?: 0
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectZone(zone) },
                            modifier = Modifier.testTag("zone_chip_${zone.name.lowercase()}"),
                            label = {
                                Text(
                                    text = "${zone.shortTitle} ${badgeTemp}°C",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                if (isCompactHeight && viewModeIndex == 0) {
                    FilterChip(
                        selected = showCompactZoneDetails,
                        onClick = { showCompactZoneDetails = !showCompactZoneDetails },
                        modifier = Modifier.testTag("compact_zone_details_toggle"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = "Zone details",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Zone",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            // Selected Zone Telemetry Detail Card (full height only — in compact height it opens as overlay)
            val selectedSummary = snapshot.zones.find { it.id == selectedZone }
            if (!isCompactHeight && selectedSummary != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_zone_inspector"),
                    shape = RoundedCornerShape(16.dp),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(temperatureToColor(selectedSummary.peakTempC))
                                )
                                Text(
                                    text = selectedZone.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Depth ${selectedZone.elevationRangeM}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = selectedZone.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiniZoneMetric(
                                label = "Avg / Peak T",
                                value = "${selectedSummary.avgTempC.toInt()} / ${selectedSummary.peakTempC.toInt()}°C",
                                accent = temperatureToColor(selectedSummary.peakTempC),
                                modifier = Modifier.weight(1f)
                            )
                            MiniZoneMetric(
                                label = "Pressure",
                                value = "${selectedSummary.avgPressureKPa.toInt()} kPa",
                                accent = TelemetryCyan,
                                modifier = Modifier.weight(1f)
                            )
                            MiniZoneMetric(
                                label = "Gas Speed",
                                value = "${String.format("%.1f", selectedSummary.avgGasVelocityMs)} m/s",
                                accent = MoltenAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedSummary.keyReaction,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = selectedSummary.dominantGasSpecies,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniZoneMetric(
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun ThermalAndPressureLegend(
    snapshot: SimulationSnapshot,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val barWidth = if (compact) 76.dp else 96.dp
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 5.dp else 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Thermostat,
                    contentDescription = null,
                    tint = MoltenOrange,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (compact) "Thermal" else "Thermal Zones",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF1D4ED8),
                                Color(0xFF06B6D4),
                                Color(0xFFF59E0B),
                                Color(0xFFFF5722),
                                Color(0xFFFFF1B8)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier.width(barWidth),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${snapshot.topGasTempC.toInt()}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryCyan
                )
                Text(
                    text = "${snapshot.racewayAdiabaticFlameTempC.toInt()}°C",
                    style = MaterialTheme.typography.labelSmall,
                    color = MoltenAmber
                )
            }
        }
    }
}

private fun DrawScope.drawFurnace3DScene(
    inputs: BlastFurnaceInputs,
    snapshot: SimulationSnapshot,
    selectedZone: ThermalZoneId,
    yaw: Float,
    pitch: Float,
    zoom: Float,
    animPhase: Float,
    cutawayEnabled: Boolean,
    showFlowVectors: Boolean,
    showThermalZones: Boolean,
    showBurdenLayers: Boolean,
    shellColor: Color,
    bgColor: Color,
    highlightColor: Color
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.51f
    val midY = BlastFurnacePhysicsEngine.TOTAL_HEIGHT_M * 0.5f // 14.0f
    val tuyereYWorld = BlastFurnacePhysicsEngine.TUYERE_ELEVATION_M - midY // 10.5f
    val minDim = minOf(size.width, size.height)
    val worldScale = (minOf(size.height, size.width * 1.85f) / 32.5f) * zoom
    val focal = 54f

    fun project(p: Vec3): ProjectedPoint {
        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val x1 = p.x * cosY - p.z * sinY
        val z1 = p.x * sinY + p.z * cosY

        val cosP = cos(pitch)
        val sinP = sin(pitch)
        val y2 = p.y * cosP - z1 * sinP
        val z2 = p.y * sinP + z1 * cosP

        val persp = focal / (focal + z2).coerceAtLeast(12f)
        return ProjectedPoint(
            x = cx + x1 * worldScale * persp,
            y = cy + y2 * worldScale * persp,
            depth = z2,
            scale = persp
        )
    }

    // Subtle atmospheric hearth glow
    val hearthCenter = project(Vec3(0f, tuyereYWorld, 0f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                MoltenOrange.copy(alpha = 0.24f),
                MoltenAmber.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(hearthCenter.x, hearthCenter.y),
            radius = minDim * 0.44f
        ),
        radius = minDim * 0.44f,
        center = Offset(hearthCenter.x, hearthCenter.y)
    )

    val nodes = snapshot.axialProfile
    if (nodes.isEmpty()) return

    val radialSegments = 28

    // 1. Draw 3D Volumetric Thermal Zones (back-to-front or stacked slices)
    if (showThermalZones) {
        val sortedSlices = nodes.sortedByDescending { node ->
            val yWorld = node.heightM - midY
            project(Vec3(0f, yWorld, 0f)).depth
        }

        for (node in sortedSlices) {
            val yWorld = node.heightM - midY
            val r = node.radiusM * 0.94f
            val isSelected = node.zoneId == selectedZone
            val wallColor = temperatureToColor(node.wallTempC)
            val coreColor = temperatureToColor(node.coreTempC)

            // Outer thermal disc ring
            draw3DHorizontalDisk(
                yWorld = yWorld,
                radius = r,
                segments = radialSegments,
                color = wallColor.copy(alpha = if (isSelected) 0.42f else 0.22f),
                strokeColor = if (isSelected) highlightColor.copy(alpha = 0.85f) else wallColor.copy(alpha = 0.40f),
                strokeWidth = if (isSelected) 2.2f else 1.0f,
                project = ::project
            )

            // Inner high-temperature core lobe sculpted by Cohesive Zone Shape (Inverted-V / M-Arch / Flat / W-Arch)
            val coreApexOffset = when (node.zoneId) {
                ThermalZoneId.COHESIVE_ZONE -> when (snapshot.cohesiveZoneShape) {
                    CohesiveZoneShape.INVERTED_V -> -1.45f
                    CohesiveZoneShape.DOUBLE_PEAK_M -> -0.65f
                    CohesiveZoneShape.FLAT_ARCH -> -0.18f
                    CohesiveZoneShape.W_ARCH -> +0.75f
                }
                else -> 0f
            }
            val coreRadius = when (node.zoneId) {
                ThermalZoneId.COHESIVE_ZONE -> r * 0.62f
                ThermalZoneId.DRIPPING_RACEWAY -> r * 0.72f
                ThermalZoneId.HEARTH -> r * 0.86f
                else -> r * 0.48f
            }
            draw3DHorizontalDisk(
                yWorld = yWorld + coreApexOffset,
                radius = coreRadius,
                segments = 20,
                color = coreColor.copy(alpha = if (node.heightM > BlastFurnacePhysicsEngine.TUYERE_ELEVATION_M) 0.58f else 0.34f),
                strokeColor = coreColor.copy(alpha = 0.65f),
                strokeWidth = 1.1f,
                project = ::project
            )
        }

        // Draw Molten Hearth Metal & Slag Pool at z=25.5..28m
        draw3DHorizontalDisk(
            yWorld = 25.8f - midY, // Slag layer
            radius = 5.05f,
            segments = 24,
            color = MoltenAmber.copy(alpha = 0.55f),
            strokeColor = MoltenAmber.copy(alpha = 0.9f),
            strokeWidth = 1.6f,
            project = ::project
        )
        draw3DHorizontalDisk(
            yWorld = 27.1f - midY, // Molten Hot Metal pool
            radius = 5.10f,
            segments = 24,
            color = Color(0xFFEF4444).copy(alpha = 0.68f),
            strokeColor = Color(0xFFFCA5A5).copy(alpha = 0.85f),
            strokeWidth = 1.8f,
            project = ::project
        )

        // Draw all 26 3D Tuyere Nozzles & Raceway Flame Lobes at z = 24.5m (respecting active/plugged state)
        val tuyereCount = BlastFurnacePhysicsEngine.TUYERE_COUNT
        val tuyereIntensity = ((snapshot.racewayAdiabaticFlameTempC - 1800f) / 600f).coerceIn(0.45f, 1.0f)
        val pulse = 0.92f + 0.08f * sin(animPhase * 4.5f)
        val hearthR = BlastFurnacePhysicsEngine.furnaceRadiusAt(BlastFurnacePhysicsEngine.TUYERE_ELEVATION_M)
        val lobeR = (hearthR - snapshot.racewayPenetrationM * 0.72f).coerceIn(2.6f, 4.4f)
        for (k in 0 until tuyereCount) {
            val isWorking = inputs.tuyereStates.getOrElse(k) { true }
            val angle = (k.toFloat() / tuyereCount) * 2f * PI.toFloat()
            val tx = cos(angle) * lobeR
            val tz = sin(angle) * lobeR
            val pCenter = project(Vec3(tx, tuyereYWorld, tz))
            val pTip = project(Vec3(cos(angle) * (hearthR + 0.35f), tuyereYWorld, sin(angle) * (hearthR + 0.35f)))

            drawLine(
                color = if (isWorking) MoltenAmber else HearthCrimson.copy(alpha = 0.55f),
                start = Offset(pTip.x, pTip.y),
                end = Offset(pCenter.x, pCenter.y),
                strokeWidth = (if (isWorking) 2.2f else 1.5f) * pCenter.scale,
                cap = StrokeCap.Round
            )
            if (isWorking) {
                val glowRadius = (8f + 7f * tuyereIntensity) * pulse * pCenter.scale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFFBEB).copy(alpha = 0.92f * tuyereIntensity),
                            MoltenAmber.copy(alpha = 0.60f * tuyereIntensity),
                            Color.Transparent
                        ),
                        center = Offset(pCenter.x, pCenter.y),
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = Offset(pCenter.x, pCenter.y)
                )
            }
        }
    }

    // 1.5 Draw 3D Burden Shape Stockline, Descending Ore/Coke Strata & Rotating Chute
    if (showBurdenLayers && snapshot.radialBurdenProfile.isNotEmpty()) {
        val radialBins = snapshot.radialBurdenProfile
        val layerSpacing = (1.85f * (inputs.totalChargeBatchTons / 45f).coerceIn(0.65f, 1.45f))
        val descentOffset = (animPhase * (snapshot.burdenDescentRateMPerHr / 5.8f) * 0.72f) % (layerSpacing * 2f)
        val czLimitH = (snapshot.cohesiveZoneApexHeightM - 0.7f).coerceIn(11.0f, 16.5f)
        val isCokeWrappedV = inputs.burdenShapeMode == BurdenShapeMode.V_COKE_ENCLOSED

        // Draw descending alternating Ore & Coke shaped surfaces
        var layerIdx = 0
        var baseH = 0.95f + descentOffset
        while (baseH < czLimitH) {
            val isOreLayer = layerIdx % 2 == 0
            val layerColor = if (isOreLayer) VioletBurden else Color(0xFF475569)
            val outerR = BlastFurnacePhysicsEngine.furnaceRadiusAt(baseH) * 0.90f

            // Draw concentric rings sculpted by stocklineOffsetM (V / V-Coke Wrap / M / Flat / W shape)
            val contourFractions = if (isCokeWrappedV && isOreLayer) {
                listOf(0.24f, 0.48f, 0.70f, 0.86f)
            } else {
                listOf(0.18f, 0.48f, 0.75f, 0.96f)
            }
            for (rf in contourFractions) {
                val rNode = findNearestRadialNode(radialBins, rf)
                val ySculpted = (baseH + rNode.stocklineOffsetM * 0.85f) - midY
                val alphaScale = if (rf >= 0.84f || rf == 0.48f) 0.55f else 0.35f
                draw3DHorizontalDisk(
                    yWorld = ySculpted,
                    radius = outerR * rf,
                    segments = 22,
                    color = layerColor.copy(alpha = if (isOreLayer) 0.14f else 0.14f),
                    strokeColor = layerColor.copy(alpha = alphaScale),
                    strokeWidth = if (layerIdx == 0) 1.7f else 1.1f,
                    project = ::project
                )
            }

            // Outer wall coke ring collar for V_COKE_ENCLOSED mode
            if (isCokeWrappedV && isOreLayer) {
                val wallNode = findNearestRadialNode(radialBins, 0.98f)
                draw3DHorizontalDisk(
                    yWorld = (baseH + wallNode.stocklineOffsetM * 0.85f) - midY,
                    radius = outerR * 0.96f,
                    segments = 22,
                    color = Color(0xFF1E293B).copy(alpha = 0.20f),
                    strokeColor = MoltenAmber.copy(alpha = 0.45f),
                    strokeWidth = 1.4f,
                    project = ::project
                )
            }

            // Draw radial meridian profile cross-section lines on top burden layer (layerIdx == 0)
            if (layerIdx == 0) {
                for (m in 0 until 4) {
                    val mAngle = m * (PI.toFloat() / 2f)
                    val path = Path()
                    radialBins.forEachIndexed { idx, rb ->
                        val rr = outerR * rb.normalizedRadius
                        val yy = (baseH + rb.stocklineOffsetM * 0.85f) - midY
                        val pt = project(Vec3(cos(mAngle) * rr, yy, sin(mAngle) * rr))
                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    drawPath(
                        path = path,
                        color = VioletBurden.copy(alpha = 0.85f),
                        style = Stroke(width = 2.0f)
                    )
                }
            }

            baseH += layerSpacing
            layerIdx++
        }

        // Draw Center Coke Chimney when center coke charging > 8%
        if (inputs.centerCokeRatioPct > 8f) {
            val chimneyR = 0.50f + (inputs.centerCokeRatioPct / 35f) * 0.88f
            for (chH in listOf(2.0f, 5.5f, 9.5f, 13.5f)) {
                draw3DHorizontalDisk(
                    yWorld = chH - midY,
                    radius = chimneyR,
                    segments = 14,
                    color = MoltenAmber.copy(alpha = 0.24f),
                    strokeColor = MoltenAmber.copy(alpha = 0.72f),
                    strokeWidth = 1.4f,
                    project = ::project
                )
            }
        }

        // Draw Rotating Paul Wurth Charging Chute at Throat
        val chuteYaw = animPhase * 1.45f
        val tiltRad = (inputs.chuteTiltAngleDeg * PI.toFloat() / 180f)
        val chuteLen = 2.8f
        val pivotY = -midY - 1.5f
        val pivot = Vec3(0f, pivotY, 0f)
        val tipR = sin(tiltRad) * chuteLen
        val tipY = pivotY + cos(tiltRad) * chuteLen
        val chuteTip = Vec3(cos(chuteYaw) * tipR, tipY, sin(chuteYaw) * tipR)
        val pPivot = project(pivot)
        val pTip = project(chuteTip)
        drawLine(
            color = TelemetryCyan,
            start = Offset(pPivot.x, pPivot.y),
            end = Offset(pTip.x, pTip.y),
            strokeWidth = 4.0f * pPivot.scale,
            cap = StrokeCap.Round
        )
        // Falling burden stream from chute tip onto stockline
        val impactR = (tipR * 1.25f).coerceAtMost(3.55f)
        val impactNode = findNearestRadialNode(radialBins, (impactR / 3.80f).coerceIn(0f, 1f))
        val pImpact = project(
            Vec3(
                cos(chuteYaw) * impactR,
                (0.95f + impactNode.stocklineOffsetM * 0.85f) - midY,
                sin(chuteYaw) * impactR
            )
        )
        drawLine(
            color = VioletBurden.copy(alpha = 0.8f),
            start = Offset(pTip.x, pTip.y),
            end = Offset(pImpact.x, pImpact.y),
            strokeWidth = 2.4f * pTip.scale,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = VioletBurden,
            radius = 4.2f * pImpact.scale,
            center = Offset(pImpact.x, pImpact.y)
        )
    }

    // 2. Draw 3D Animated Gas Velocity & Pressure Vectors (biased by radial burden distribution)
    if (showFlowVectors && snapshot.activeTuyereCount > 0) {
        val arrows = mutableListOf<VectorArrow3D>()
        val streamlines = 6
        val arrowsPerStream = 5
        val minP = snapshot.axialProfile.minOf { it.pressureKPa }
        val maxP = snapshot.axialProfile.maxOf { it.pressureKPa }.coerceAtLeast(minP + 10f)
        val radialBins = snapshot.radialBurdenProfile

        for (s in 0 until streamlines) {
            val baseAngle = (s.toFloat() / streamlines) * 2f * PI.toFloat() + 0.25f
            val radialFraction = if (s % 2 == 0) 0.34f else 0.80f
            val radialBias = if (radialBins.isNotEmpty()) {
                findNearestRadialNode(radialBins, radialFraction).gasVelocityRatio
            } else 1.0f

            for (a in 0 until arrowsPerStream) {
                val u = ((a.toFloat() / arrowsPerStream) + (animPhase * 0.22f * radialBias.coerceIn(0.65f, 1.55f))) % 1.0f
                // Flow travels UPWARD from tuyeres (24.5m) to throat (0.5m)
                val heightM = BlastFurnacePhysicsEngine.TUYERE_ELEVATION_M * (1f - u) + 0.5f
                val node = findNearestNode(nodes, heightM)

                // Radial inward compression at raceway -> outward/inward around cohesive zone -> stack distribution
                val rFactor = when {
                    heightM > 21.5f -> radialFraction * 0.85f
                    heightM > 16.5f -> (radialFraction + 0.14f).coerceAtMost(0.88f)
                    else -> radialFraction
                }
                val r = BlastFurnacePhysicsEngine.furnaceRadiusAt(heightM) * rFactor
                val swirlAngle = baseAngle + u * 0.55f
                val x = cos(swirlAngle) * r
                val z = sin(swirlAngle) * r
                val y = heightM - midY

                // Vector length proportional to local gas velocity * radial burden permeability
                val vNorm = ((node.gasVelocityMs * radialBias) / 6.5f).coerceIn(0.45f, 1.65f)
                val dy = -(1.25f + vNorm * 1.25f) // upward in furnace (-Y in screen world)
                val radialStep = node.radialTilt * -0.8f
                val dx = cos(swirlAngle) * radialStep
                val dz = sin(swirlAngle) * radialStep

                val startVec = Vec3(x, y, z)
                val endVec = Vec3(x + dx, y + dy, z + dz)
                val midDepth = project(Vec3(x + dx * 0.5f, y + dy * 0.5f, z + dz * 0.5f)).depth

                val pNorm = ((node.pressureKPa - minP) / (maxP - minP)).coerceIn(0f, 1f)
                val arrowColor = pressureToColor(pNorm)

                arrows.add(
                    VectorArrow3D(
                        start = startVec,
                        end = endVec,
                        depth = midDepth,
                        color = arrowColor,
                        strokeWidth = 2.0f + vNorm * 1.1f
                    )
                )
            }
        }

        // Depth-sort arrows back-to-front
        arrows.sortByDescending { it.depth }
        for (arrow in arrows) {
            val pStart = project(arrow.start)
            val pEnd = project(arrow.end)
            val dx = pEnd.x - pStart.x
            val dy = pEnd.y - pStart.y
            val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            val headSize = (6.5f * pEnd.scale).coerceIn(4f, 10f)

            drawLine(
                color = arrow.color.copy(alpha = 0.92f),
                start = Offset(pStart.x, pStart.y),
                end = Offset(pEnd.x, pEnd.y),
                strokeWidth = arrow.strokeWidth * pStart.scale,
                cap = StrokeCap.Round
            )

            // Arrowhead chevron
            val leftX = pEnd.x - ux * headSize - uy * headSize * 0.52f
            val leftY = pEnd.y - uy * headSize + ux * headSize * 0.52f
            val rightX = pEnd.x - ux * headSize + uy * headSize * 0.52f
            val rightY = pEnd.y - uy * headSize - ux * headSize * 0.52f
            val headPath = Path().apply {
                moveTo(pEnd.x, pEnd.y)
                lineTo(leftX, leftY)
                lineTo(rightX, rightY)
                close()
            }
            drawPath(headPath, color = arrow.color)
        }
    }

    // 3. Draw 3D Furnace Steel Outer Shell Wireframe (28m tall / 2,000 m³ profile, optional cutaway)
    val keyElevations = listOf(0f, 3.0f, 7.0f, 10.5f, 14.0f, 17.0f, 20.2f, 24.5f, 28.0f)
    val meridians = 16

    for (h in keyElevations) {
        val r = BlastFurnacePhysicsEngine.furnaceRadiusAt(h)
        val y = h - midY
        val isBoundary = h == 0f || h == 17.0f || h == 20.2f || h == 24.5f || h == 28.0f
        for (seg in 0 until radialSegments) {
            val a1 = (seg.toFloat() / radialSegments) * 2f * PI.toFloat()
            val a2 = ((seg + 1).toFloat() / radialSegments) * 2f * PI.toFloat()
            val midA = (a1 + a2) * 0.5f

            val pMid = project(Vec3(cos(midA) * r, y, sin(midA) * r))
            val isFrontSide = pMid.depth < 0.0f
            if (cutawayEnabled && isFrontSide && h > 0.5f && h < 27.5f) {
                continue // Leave cutaway open so inner thermal core & vectors shine cleanly
            }

            val p1 = project(Vec3(cos(a1) * r, y, sin(a1) * r))
            val p2 = project(Vec3(cos(a2) * r, y, sin(a2) * r))
            drawLine(
                color = shellColor.copy(alpha = if (isFrontSide) 0.85f else 0.38f),
                start = Offset(p1.x, p1.y),
                end = Offset(p2.x, p2.y),
                strokeWidth = if (isBoundary) 2.2f else 1.1f
            )
        }
    }

    // Vertical Stave Ribs
    for (m in 0 until meridians) {
        val angle = (m.toFloat() / meridians) * 2f * PI.toFloat()
        for (idx in 0 until keyElevations.lastIndex) {
            val h1 = keyElevations[idx]
            val h2 = keyElevations[idx + 1]
            val r1 = BlastFurnacePhysicsEngine.furnaceRadiusAt(h1)
            val r2 = BlastFurnacePhysicsEngine.furnaceRadiusAt(h2)
            val p1 = project(Vec3(cos(angle) * r1, h1 - midY, sin(angle) * r1))
            val p2 = project(Vec3(cos(angle) * r2, h2 - midY, sin(angle) * r2))
            val isFront = (p1.depth + p2.depth) * 0.5f < 0.0f
            if (cutawayEnabled && isFront) continue

            drawLine(
                color = shellColor.copy(alpha = if (isFront) 0.75f else 0.32f),
                start = Offset(p1.x, p1.y),
                end = Offset(p2.x, p2.y),
                strokeWidth = 1.25f
            )
        }
    }

    // Highlight Ring for Selected Zone
    val (selH1, selH2) = when (selectedZone) {
        ThermalZoneId.THROAT -> 0.2f to 2.9f
        ThermalZoneId.UPPER_STACK -> 3.2f to 10.3f
        ThermalZoneId.THERMAL_RESERVE -> 10.7f to 16.4f
        ThermalZoneId.COHESIVE_ZONE -> snapshot.cohesiveZoneTopM to snapshot.cohesiveZoneBottomM
        ThermalZoneId.DRIPPING_RACEWAY -> 21.0f to 24.4f
        ThermalZoneId.HEARTH -> 24.8f to 27.8f
    }
    listOf(selH1, selH2).forEach { h ->
        val r = BlastFurnacePhysicsEngine.furnaceRadiusAt(h) + 0.45f
        draw3DHorizontalDisk(
            yWorld = h - midY,
            radius = r,
            segments = radialSegments,
            color = Color.Transparent,
            strokeColor = highlightColor.copy(alpha = 0.85f),
            strokeWidth = 2.0f,
            project = ::project
        )
    }
}

private fun DrawScope.draw3DHorizontalDisk(
    yWorld: Float,
    radius: Float,
    segments: Int,
    color: Color,
    strokeColor: Color,
    strokeWidth: Float,
    project: (Vec3) -> ProjectedPoint
) {
    val path = Path()
    for (i in 0 until segments) {
        val angle = (i.toFloat() / segments) * 2f * PI.toFloat()
        val pt = project(Vec3(cos(angle) * radius, yWorld, sin(angle) * radius))
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    path.close()
    if (color.alpha > 0f) {
        drawPath(path = path, color = color)
    }
    if (strokeColor.alpha > 0f) {
        drawPath(path = path, color = strokeColor, style = Stroke(width = strokeWidth))
    }
}

private fun findNearestNode(nodes: List<AxialNode>, heightM: Float): AxialNode {
    var best = nodes.first()
    var bestDist = kotlin.math.abs(best.heightM - heightM)
    for (n in nodes) {
        val d = kotlin.math.abs(n.heightM - heightM)
        if (d < bestDist) {
            best = n
            bestDist = d
        }
    }
    return best
}

private fun findNearestRadialNode(nodes: List<RadialBurdenNode>, rNorm: Float): RadialBurdenNode {
    var best = nodes.first()
    var bestDist = kotlin.math.abs(best.normalizedRadius - rNorm)
    for (n in nodes) {
        val d = kotlin.math.abs(n.normalizedRadius - rNorm)
        if (d < bestDist) {
            best = n
            bestDist = d
        }
    }
    return best
}

fun temperatureToColor(tempC: Float): Color {
    val t = ((tempC - 150f) / 2050f).coerceIn(0f, 1f)
    return when {
        t < 0.25f -> lerpColor(Color(0xFF1D4ED8), Color(0xFF06B6D4), t / 0.25f)
        t < 0.50f -> lerpColor(Color(0xFF06B6D4), Color(0xFFF59E0B), (t - 0.25f) / 0.25f)
        t < 0.78f -> lerpColor(Color(0xFFF59E0B), Color(0xFFFF4500), (t - 0.50f) / 0.28f)
        else -> lerpColor(Color(0xFFFF4500), Color(0xFFFFF7CC), (t - 0.78f) / 0.22f)
    }
}

private fun pressureToColor(pNorm: Float): Color {
    return when {
        pNorm < 0.45f -> lerpColor(TelemetryCyan, Color(0xFF34D399), pNorm / 0.45f)
        pNorm < 0.78f -> lerpColor(Color(0xFF34D399), MoltenAmber, (pNorm - 0.45f) / 0.33f)
        else -> lerpColor(MoltenAmber, Color(0xFFFF3B6B), (pNorm - 0.78f) / 0.22f)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}
