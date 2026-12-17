package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.simulation.AppDestination
import com.example.simulation.BlastFurnaceUiState
import com.example.simulation.BlastFurnaceViewModel
import com.example.simulation.FurnaceAlertLevel
import com.example.simulation.SimulationSnapshot
import com.example.ui.components.ChemistryView
import com.example.ui.components.Furnace3DVisualizerCard
import com.example.ui.components.MaterialsInputTab
import com.example.ui.components.ParametersPanel
import com.example.ui.components.RealTimeGraphsView
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.FurnaceSimTheme
import com.example.ui.theme.HearthCrimson
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan

@Composable
fun FurnaceSimApp(
    viewModel: BlastFurnaceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    FurnaceSimTheme(darkTheme = state.darkTheme) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isLandscape = maxWidth > maxHeight
            val isCompactHeight = maxHeight < 520.dp
            val useNavigationRail = maxWidth >= 600.dp || (isLandscape && maxWidth >= 520.dp)
            val useDualPane = maxWidth >= 720.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopTelemetryHeader(
                        state = state,
                        compact = isCompactHeight,
                        onToggleRun = viewModel::toggleRunning,
                        onCycleSpeed = viewModel::cycleSimSpeed,
                        onToggleTheme = viewModel::toggleTheme
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = state.destination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectDestination(dest) },
                                    modifier = Modifier.testTag("nav_item_${dest.name.lowercase()}"),
                                    icon = {
                                        Icon(
                                            imageVector = destinationIcon(dest, selected),
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            modifier = Modifier
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom)
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = if (isCompactHeight) 4.dp else 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 6.dp)
                            ) {
                                AppDestination.entries.forEach { dest ->
                                    val selected = state.destination == dest
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectDestination(dest) },
                                        modifier = Modifier.testTag("rail_item_${dest.name.lowercase()}"),
                                        icon = {
                                            Icon(
                                                imageVector = destinationIcon(dest, selected),
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    val contentHorizontalInsets = if (useNavigationRail) {
                        WindowInsetsSides.End + WindowInsetsSides.Bottom
                    } else {
                        WindowInsetsSides.Horizontal
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(contentHorizontalInsets))
                            .padding(
                                horizontal = if (isCompactHeight) 10.dp else 12.dp,
                                vertical = if (isCompactHeight) 4.dp else 8.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)
                    ) {
                        // Persistent KPI Ribbon & Diagnostic Status Banner
                        KpiRibbon(
                            snapshot = state.snapshot,
                            compact = isCompactHeight
                        )

                        // Main Content Area
                        if (useDualPane) {
                            // Tablet / Foldable / Landscape Dual-Pane Cockpit
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(modifier = Modifier.weight(1.1f).fillMaxHeight()) {
                                    when (state.destination) {
                                        AppDestination.FURNACE_3D,
                                        AppDestination.PARAMETERS -> {
                                            Furnace3DVisualizerCard(
                                                inputs = state.inputs,
                                                snapshot = state.snapshot,
                                                selectedZone = state.selectedZone,
                                                cutawayEnabled = state.cutawayEnabled,
                                                showFlowVectors = state.showFlowVectors,
                                                showThermalZones = state.showThermalZones,
                                                showBurdenLayers = state.showBurdenLayers,
                                                autoRotate = state.autoRotate3D,
                                                isRunning = state.isRunning,
                                                onSelectZone = viewModel::selectZone,
                                                onToggleCutaway = viewModel::toggleCutaway,
                                                onToggleFlowVectors = viewModel::toggleFlowVectors,
                                                onToggleThermalZones = viewModel::toggleThermalZones,
                                                onToggleBurdenLayers = viewModel::toggleBurdenLayers,
                                                onToggleAutoRotate = viewModel::toggleAutoRotate3D,
                                                onToggleTuyere = viewModel::toggleTuyere,
                                                onSetTuyereStates = viewModel::setTuyereStates,
                                                onUpdateTuyereDiameter = { d ->
                                                    viewModel.updateInputs { it.copy(tuyereDiameterMm = d) }
                                                }
                                            )
                                        }
                                        AppDestination.MATERIALS -> {
                                            MaterialsInputTab(
                                                inputs = state.inputs,
                                                snapshot = state.snapshot,
                                                onUpdateInputs = viewModel::updateInputs
                                            )
                                        }
                                        AppDestination.GRAPHS -> {
                                            RealTimeGraphsView(
                                                inputs = state.inputs,
                                                snapshot = state.snapshot,
                                                history = state.history
                                            )
                                        }
                                        AppDestination.CHEMISTRY -> {
                                            ChemistryView(snapshot = state.snapshot)
                                        }
                                    }
                                }
                                Box(modifier = Modifier.weight(0.9f).fillMaxHeight()) {
                                    when (state.destination) {
                                        AppDestination.MATERIALS -> {
                                            ChemistryView(snapshot = state.snapshot)
                                        }
                                        AppDestination.CHEMISTRY -> {
                                            RealTimeGraphsView(
                                                inputs = state.inputs,
                                                snapshot = state.snapshot,
                                                history = state.history
                                            )
                                        }
                                        else -> {
                                            ParametersPanel(
                                                inputs = state.inputs,
                                                snapshot = state.snapshot,
                                                activePreset = state.activePreset,
                                                onApplyPreset = viewModel::applyPreset,
                                                onUpdateInputs = viewModel::updateInputs,
                                                onReset = viewModel::resetToDefault
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Compact Handheld Single-Pane View
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                when (state.destination) {
                                    AppDestination.FURNACE_3D -> {
                                        Furnace3DVisualizerCard(
                                            inputs = state.inputs,
                                            snapshot = state.snapshot,
                                            selectedZone = state.selectedZone,
                                            cutawayEnabled = state.cutawayEnabled,
                                            showFlowVectors = state.showFlowVectors,
                                            showThermalZones = state.showThermalZones,
                                            showBurdenLayers = state.showBurdenLayers,
                                            autoRotate = state.autoRotate3D,
                                            isRunning = state.isRunning,
                                            onSelectZone = viewModel::selectZone,
                                            onToggleCutaway = viewModel::toggleCutaway,
                                            onToggleFlowVectors = viewModel::toggleFlowVectors,
                                            onToggleThermalZones = viewModel::toggleThermalZones,
                                            onToggleBurdenLayers = viewModel::toggleBurdenLayers,
                                            onToggleAutoRotate = viewModel::toggleAutoRotate3D,
                                            onToggleTuyere = viewModel::toggleTuyere,
                                            onSetTuyereStates = viewModel::setTuyereStates,
                                            onUpdateTuyereDiameter = { d ->
                                                viewModel.updateInputs { it.copy(tuyereDiameterMm = d) }
                                            }
                                        )
                                    }
                                    AppDestination.MATERIALS -> {
                                        MaterialsInputTab(
                                            inputs = state.inputs,
                                            snapshot = state.snapshot,
                                            onUpdateInputs = viewModel::updateInputs
                                        )
                                    }
                                    AppDestination.GRAPHS -> {
                                        RealTimeGraphsView(
                                            inputs = state.inputs,
                                            snapshot = state.snapshot,
                                            history = state.history
                                        )
                                    }
                                    AppDestination.CHEMISTRY -> {
                                        ChemistryView(snapshot = state.snapshot)
                                    }
                                    AppDestination.PARAMETERS -> {
                                        ParametersPanel(
                                            inputs = state.inputs,
                                            snapshot = state.snapshot,
                                            activePreset = state.activePreset,
                                            onApplyPreset = viewModel::applyPreset,
                                            onUpdateInputs = viewModel::updateInputs,
                                            onReset = viewModel::resetToDefault
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopTelemetryHeader(
    state: BlastFurnaceUiState,
    compact: Boolean,
    onToggleRun: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val statusColor = when (state.snapshot.status.level) {
        FurnaceAlertLevel.OPTIMAL -> EmeraldOptimal
        FurnaceAlertLevel.CAUTION -> MoltenAmber
        FurnaceAlertLevel.CRITICAL -> HearthCrimson
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 14.dp,
                    vertical = if (compact) 4.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(if (compact) 8.dp else 10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(if (compact) 30.dp else 36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = "FurnaceSim",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(if (compact) 17.dp else 20.dp)
                        )
                    }
                }
                if (compact) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "FurnaceSim",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "t=${String.format("%.1f", state.snapshot.simTimeMin)}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = state.snapshot.status.headline,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "FurnaceSim",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "t=${String.format("%.1f", state.snapshot.simTimeMin)}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = state.snapshot.status.headline,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    onClick = onCycleSpeed,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("speed_toggle_button")
                ) {
                    Text(
                        text = "${state.simSpeedMultiplier}×",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = if (compact) 5.dp else 8.dp
                        )
                    )
                }

                IconButton(
                    onClick = onToggleRun,
                    modifier = Modifier.testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = if (state.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isRunning) "Pause simulation" else "Run simulation",
                        tint = if (state.isRunning) MaterialTheme.colorScheme.primary else EmeraldOptimal,
                        modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                    )
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Brightness4,
                        contentDescription = "Toggle theme",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiRibbon(
    snapshot: SimulationSnapshot,
    compact: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        KpiTile(
            label = "Hot Metal",
            value = "${String.format("%.1f", snapshot.hotMetalProductionTph)} t/h",
            sub = "${snapshot.hotMetalTempC.toInt()}°C",
            accent = MoltenOrange,
            compact = compact,
            modifier = Modifier.weight(1f)
        )
        KpiTile(
            label = "Flame RAFT",
            value = "${snapshot.racewayAdiabaticFlameTempC.toInt()}°C",
            sub = "${snapshot.racewayGasVelocityMs.toInt()} m/s",
            accent = MoltenAmber,
            compact = compact,
            modifier = Modifier.weight(1f)
        )
        KpiTile(
            label = "ΔP Drop",
            value = "${snapshot.totalPressureDropKPa.toInt()} kPa",
            sub = "P₀ ${snapshot.blastPressureKPa.toInt()}",
            accent = if (snapshot.totalPressureDropKPa >= 185f) HearthCrimson else TelemetryCyan,
            compact = compact,
            modifier = Modifier.weight(1f)
        )
        KpiTile(
            label = "Util. ηCO",
            value = "${String.format("%.1f", snapshot.gasUtilizationEtaCo)}%",
            sub = "Slag ${snapshot.slagRateKgPerTHM.toInt()}",
            accent = EmeraldOptimal,
            compact = compact,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (compact) 10.dp else 12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1
                )
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1
                )
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun destinationIcon(dest: AppDestination, selected: Boolean) = when (dest) {
    AppDestination.FURNACE_3D -> if (selected) Icons.Filled.ViewInAr else Icons.Outlined.ViewInAr
    AppDestination.MATERIALS -> if (selected) Icons.Filled.Category else Icons.Outlined.Category
    AppDestination.GRAPHS -> if (selected) Icons.Filled.ShowChart else Icons.Outlined.ShowChart
    AppDestination.CHEMISTRY -> if (selected) Icons.Filled.Science else Icons.Outlined.Science
    AppDestination.PARAMETERS -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
}
