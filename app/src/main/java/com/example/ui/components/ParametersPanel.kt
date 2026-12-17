package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.simulation.BlastFurnaceInputs
import com.example.simulation.BurdenShapeMode
import com.example.simulation.FurnacePreset
import com.example.simulation.SimulationSnapshot
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.VioletBurden

@Composable
fun ParametersPanel(
    inputs: BlastFurnaceInputs,
    snapshot: SimulationSnapshot,
    activePreset: FurnacePreset?,
    onApplyPreset: (FurnacePreset) -> Unit,
    onUpdateInputs: ((BlastFurnaceInputs) -> BlastFurnaceInputs) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("parameters_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Operating Presets Header & Chips
        item {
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
                                text = "Operating Scenarios",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activePreset?.summary ?: "Custom operator parameters (sliders or typed values)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onReset,
                            modifier = Modifier.testTag("reset_parameters_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = "Reset defaults",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Reset", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FurnacePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = activePreset == preset,
                                onClick = { onApplyPreset(preset) },
                                modifier = Modifier.testTag("preset_${preset.name.lowercase()}"),
                                label = {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }

        // Burden Distribution & Stockline Shape
        item {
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
                    Text(
                        text = "Burden Distribution & Shape",
                        style = MaterialTheme.typography.titleMedium,
                        color = VioletBurden
                    )
                    Text(
                        text = inputs.burdenShapeMode.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BurdenShapeMode.entries.forEach { shapeMode ->
                            FilterChip(
                                selected = inputs.burdenShapeMode == shapeMode,
                                onClick = {
                                    onUpdateInputs { it.copy(burdenShapeMode = shapeMode) }
                                },
                                modifier = Modifier.testTag("burden_shape_${shapeMode.name.lowercase()}"),
                                label = {
                                    Text(
                                        text = shapeMode.shortLabel,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    DualSliderNumberRow(
                        label = "Bell-less Chute Tilt Angle",
                        unit = "°",
                        value = inputs.chuteTiltAngleDeg,
                        valueRange = 15f..60f,
                        decimals = 1,
                        accent = VioletBurden,
                        testTag = "slider_chute_tilt",
                        onValueChange = { v -> onUpdateInputs { it.copy(chuteTiltAngleDeg = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Center Coke Charging Share",
                        unit = "%",
                        value = inputs.centerCokeRatioPct,
                        valueRange = 0f..50f,
                        decimals = 1,
                        accent = MoltenAmber,
                        testTag = "slider_center_coke",
                        onValueChange = { v -> onUpdateInputs { it.copy(centerCokeRatioPct = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Ferrous Charge Batch (Ore/Sinter/Pellet)",
                        unit = "t",
                        value = inputs.ferrousBatchTons,
                        valueRange = 5f..180f,
                        decimals = 1,
                        accent = VioletBurden,
                        testTag = "slider_ferrous_batch",
                        onValueChange = { v -> onUpdateInputs { it.copy(ferrousBatchTons = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Coke Charge Batch",
                        unit = "t",
                        value = inputs.cokeBatchTons,
                        valueRange = 2f..60f,
                        decimals = 1,
                        accent = MoltenAmber,
                        testTag = "slider_coke_batch",
                        onValueChange = { v -> onUpdateInputs { it.copy(cokeBatchTons = v) } }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_split_summary"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Charge Batch: ${String.format("%.1f", inputs.totalChargeBatchTons)} t",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TelemetryCyan
                        )
                        Text(
                            text = "Batch O/C: ${String.format("%.2f", inputs.batchOreToCokeRatio)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Separate Ferrous Burden vs Coke Particle Sizing (Alternating Stack + Coke-Only Lower Zone)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("separate_particle_sizing_card"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Separate Ferrous & Coke Sizing (Brinkman Flow)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TelemetryCyan
                    )
                    Text(
                        text = "Alternating ore/coke layers charge in series in the upper stack; below the cohesive zone, ferrous ore melts so coke is the only solid skeleton.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    DualSliderNumberRow(
                        label = "Ferrous Burden Avg Size (Upper/Mid Stack)",
                        unit = "mm",
                        value = inputs.materials.blendedFerrousDiameterMm,
                        valueRange = 4f..60f,
                        decimals = 1,
                        accent = VioletBurden,
                        testTag = "slider_ferrous_avg_size",
                        onValueChange = { v ->
                            onUpdateInputs {
                                it.copy(materials = it.materials.withFerrousAverageDiameter(v))
                            }
                        }
                    )

                    DualSliderNumberRow(
                        label = "Coke Avg Size (Stack + Lower Zone Only Solid)",
                        unit = "mm",
                        value = inputs.materials.coke.avgDiameterMm,
                        valueRange = 12f..120f,
                        decimals = 1,
                        accent = MoltenAmber,
                        testTag = "slider_coke_avg_size",
                        onValueChange = { v ->
                            onUpdateInputs {
                                it.copy(
                                    materials = it.materials.copy(
                                        coke = it.materials.coke.withPhysical(avgDiameterMm = v)
                                    )
                                )
                            }
                        }
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Stack Series K (Ore ${String.format("%.2f", snapshot.stackFerrousPermeabilityE6)} / Coke ${String.format("%.2f", snapshot.stackCokePermeabilityE6)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${String.format("%.2f", snapshot.stackSeriesPermeabilityE6)}×10⁻⁶ m²",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TelemetryCyan
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Lower Coke-Only K (CZ ${String.format("%.2f", snapshot.cohesiveZoneCokePermeabilityE6)} / DM ${String.format("%.2f", snapshot.lowerZoneCokePermeabilityE6)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "ΔP ${snapshot.upperStackDeltaPKPa.toInt()} + ${snapshot.lowerZoneDeltaPKPa.toInt()} kPa",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MoltenAmber
                                )
                            }
                        }
                    }
                }
            }
        }

        // Group 1: Hot Blast & Tuyere Injection
        item {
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
                    Text(
                        text = "Hot Blast & Tuyere Injection",
                        style = MaterialTheme.typography.titleMedium,
                        color = MoltenOrange
                    )

                    DualSliderNumberRow(
                        label = "Blast Volume Rate (2,000 m³ BF)",
                        unit = "Nm³/m",
                        value = inputs.blastRateNm3Min,
                        valueRange = 800f..7500f,
                        decimals = 0,
                        accent = TelemetryCyan,
                        testTag = "slider_blast_rate",
                        onValueChange = { v -> onUpdateInputs { it.copy(blastRateNm3Min = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Tuyere Diameter (${snapshot.activeTuyereCount}/26 Active)",
                        unit = "mm",
                        value = inputs.tuyereDiameterMm,
                        valueRange = 60f..220f,
                        decimals = 0,
                        accent = MoltenAmber,
                        testTag = "slider_tuyere_diameter",
                        onValueChange = { v -> onUpdateInputs { it.copy(tuyereDiameterMm = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Hot Blast Temperature",
                        unit = "°C",
                        value = inputs.blastTempC,
                        valueRange = 700f..1450f,
                        decimals = 0,
                        accent = MoltenOrange,
                        testTag = "slider_blast_temp",
                        onValueChange = { v -> onUpdateInputs { it.copy(blastTempC = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Oxygen Enrichment (+O₂)",
                        unit = "%",
                        value = inputs.oxygenEnrichmentPct,
                        valueRange = 0f..25f,
                        decimals = 1,
                        accent = MoltenAmber,
                        testTag = "slider_o2_enrichment",
                        onValueChange = { v -> onUpdateInputs { it.copy(oxygenEnrichmentPct = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Blast Moisture (Humidity)",
                        unit = "g/Nm³",
                        value = inputs.blastMoistureGPerNm3,
                        valueRange = 0f..80f,
                        decimals = 1,
                        accent = TelemetryCyan,
                        testTag = "slider_blast_moisture",
                        onValueChange = { v -> onUpdateInputs { it.copy(blastMoistureGPerNm3 = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Pulverized Coal Injection (PCI)",
                        unit = "kg/t",
                        value = inputs.pciRateKgPerTHM,
                        valueRange = 0f..350f,
                        decimals = 0,
                        accent = MoltenAmber,
                        testTag = "slider_pci_rate",
                        onValueChange = { v -> onUpdateInputs { it.copy(pciRateKgPerTHM = v) } }
                    )
                }
            }
        }

        // Group 2: Burden Charge & Top Pressure
        item {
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
                    Text(
                        text = "Burden Charge & Top Pressure",
                        style = MaterialTheme.typography.titleMedium,
                        color = TelemetryCyan
                    )

                    DualSliderNumberRow(
                        label = "Coke Rate",
                        unit = "kg/t",
                        value = inputs.cokeRateKgPerTHM,
                        valueRange = 150f..750f,
                        decimals = 0,
                        accent = MoltenAmber,
                        testTag = "slider_coke_rate",
                        onValueChange = { v -> onUpdateInputs { it.copy(cokeRateKgPerTHM = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Ore-to-Coke Burden Ratio",
                        unit = "O/C",
                        value = inputs.oreToCokeRatio,
                        valueRange = 1.5f..7.5f,
                        decimals = 2,
                        accent = MoltenOrange,
                        testTag = "slider_ore_coke_ratio",
                        onValueChange = { v -> onUpdateInputs { it.copy(oreToCokeRatio = v) } }
                    )

                    DualSliderNumberRow(
                        label = "Top Gas Back-Pressure",
                        unit = "kPa",
                        value = inputs.topPressureKPa,
                        valueRange = 50f..400f,
                        decimals = 0,
                        accent = TelemetryCyan,
                        testTag = "slider_top_pressure",
                        onValueChange = { v -> onUpdateInputs { it.copy(topPressureKPa = v) } }
                    )

                    val mats = inputs.materials
                    val shareSum = (
                        mats.oreSharePct + mats.sinterSharePct + mats.pelletSharePct +
                            mats.mnOreSharePct + mats.feMnOreSharePct
                        ).coerceAtLeast(1f)
                    val blendedFe = (
                        mats.ironOre.fePct * mats.oreSharePct +
                            mats.sinter.fePct * mats.sinterSharePct +
                            mats.pellet.fePct * mats.pelletSharePct +
                            mats.mnOre.fePct * mats.mnOreSharePct +
                            mats.feMnOre.fePct * mats.feMnOreSharePct
                        ) / shareSum

                    // Read-only calculated burden & slag metrics (no longer inputs)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Blended Ferrous Grade (Materials Tab)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Ore ${mats.oreSharePct.toInt()}% • Sinter ${mats.sinterSharePct.toInt()}% • Pellet ${mats.pelletSharePct.toInt()}% • Mn ${mats.mnOreSharePct.toInt()}% • Fe-Mn ${mats.feMnOreSharePct.toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${String.format("%.1f", blendedFe)} % Fe",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MoltenOrange
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Calculated Slag Basicity (B₂ = CaO/SiO₂)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Derived from burden gangue & coke/PCI ash assays",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = String.format("%.2f", snapshot.slagComp.basicityB2),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldOptimal,
                                    modifier = Modifier.testTag("calculated_basicity_readout")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Calculated Voidages (Burden / CZ / Deadman)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Working Vol ${snapshot.furnaceWorkingVolumeM3.toInt()} m³ • Area ${String.format("%.3f", snapshot.totalTuyereAreaM2)} m²",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${(snapshot.burdenVoidage * 100).toInt()} / ${(snapshot.cohesiveZoneVoidage * 100).toInt()} / ${(snapshot.deadmanVoidage * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TelemetryCyan,
                                    modifier = Modifier.testTag("calculated_voidages_readout")
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
