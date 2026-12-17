package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.simulation.BlastFurnaceInputs
import com.example.simulation.FerrousMaterialComposition
import com.example.simulation.MaterialInputs
import com.example.simulation.SimulationSnapshot
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.HearthCrimson
import com.example.ui.theme.IndigoVapor
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.VioletBurden

enum class MaterialCategory(val label: String) {
    IRON_ORE("Iron Ore"),
    SINTER("Sinter"),
    PELLET("Pellet"),
    MN_ORE("Mn Ore"),
    FE_MN_ORE("Fe-Mn Ore"),
    COKE("Coke"),
    PCI("PCI"),
    INPUT_GAS("Input Gas")
}

private data class CompositionSegment(
    val label: String,
    val pct: Float,
    val color: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaterialsInputTab(
    inputs: BlastFurnaceInputs,
    snapshot: SimulationSnapshot,
    onUpdateInputs: ((BlastFurnaceInputs) -> BlastFurnaceInputs) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMaterial by remember { mutableStateOf(MaterialCategory.IRON_ORE) }
    val mats = inputs.materials

    val isFerrousMaterial = selectedMaterial == MaterialCategory.IRON_ORE ||
        selectedMaterial == MaterialCategory.SINTER ||
        selectedMaterial == MaterialCategory.PELLET ||
        selectedMaterial == MaterialCategory.MN_ORE ||
        selectedMaterial == MaterialCategory.FE_MN_ORE

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("materials_input_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Calculated Output Composition & Slag Basicity Banner
        item {
            CalculatedOutputPreviewCard(snapshot = snapshot)
        }

        // 2. Material Selector Chips + Reset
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
                                text = "Input Material Compositions",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Slider or manual numeric entry • Unassigned % becomes Other",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdateInputs { it.copy(materials = MaterialInputs()) }
                            },
                            modifier = Modifier.testTag("reset_materials_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = "Reset material assays",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Defaults", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MaterialCategory.entries.forEach { cat ->
                            val hasError = when (cat) {
                                MaterialCategory.IRON_ORE -> mats.ironOre.isOver100Pct
                                MaterialCategory.SINTER -> mats.sinter.isOver100Pct
                                MaterialCategory.PELLET -> mats.pellet.isOver100Pct
                                MaterialCategory.MN_ORE -> mats.mnOre.isOver100Pct
                                MaterialCategory.FE_MN_ORE -> mats.feMnOre.isOver100Pct
                                MaterialCategory.COKE -> mats.coke.isOver100Pct
                                MaterialCategory.PCI -> mats.pci.isOver100Pct
                                MaterialCategory.INPUT_GAS -> mats.inputGas.isOver100Pct
                            }
                            FilterChip(
                                selected = selectedMaterial == cat,
                                onClick = { selectedMaterial = cat },
                                modifier = Modifier.testTag("material_chip_${cat.name.lowercase()}"),
                                leadingIcon = if (hasError) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = "${cat.label} exceeds 100%",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (hasError) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    selectedLabelColor = if (hasError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    labelColor = if (hasError) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }

        // 3. Ferrous & Mn Burden Blend Ratio Card
        if (isFerrousMaterial) {
            item {
                FerrousBlendCard(
                    mats = mats,
                    onUpdateBlend = { updatedMats ->
                        onUpdateInputs { it.copy(materials = updatedMats) }
                    }
                )
            }
        }

        // 4. Selected Material Chemical Assay Editor
        item {
            when (selectedMaterial) {
                MaterialCategory.IRON_ORE -> {
                    FerrousCompositionEditorCard(
                        title = "Iron Ore (Lump) Assay (% wt)",
                        subtitle = "Hematite lump ore • Fe ${String.format("%.1f", mats.ironOre.fePct)}% • Derived Fe₂O₃ eq. ${String.format("%.1f", mats.ironOre.derivedFe2O3Pct)}%",
                        comp = mats.ironOre,
                        accent = MoltenOrange,
                        testPrefix = "ore",
                        onChange = { updated ->
                            onUpdateInputs { it.copy(materials = it.materials.copy(ironOre = updated)) }
                        }
                    )
                }
                MaterialCategory.SINTER -> {
                    FerrousCompositionEditorCard(
                        title = "Fluxed Sinter Assay (% wt)",
                        subtitle = "Self-fluxed sinter • Fe ${String.format("%.1f", mats.sinter.fePct)}% • Sinter B₂ = ${String.format("%.2f", mats.sinter.caoPct / mats.sinter.sio2Pct.coerceAtLeast(0.5f))}",
                        comp = mats.sinter,
                        accent = MoltenAmber,
                        testPrefix = "sinter",
                        onChange = { updated ->
                            onUpdateInputs { it.copy(materials = it.materials.copy(sinter = updated)) }
                        }
                    )
                }
                MaterialCategory.PELLET -> {
                    FerrousCompositionEditorCard(
                        title = "Iron Ore Pellet Assay (% wt)",
                        subtitle = "High-grade oxide pellets • Fe ${String.format("%.1f", mats.pellet.fePct)}% • Derived Fe₂O₃ eq. ${String.format("%.1f", mats.pellet.derivedFe2O3Pct)}%",
                        comp = mats.pellet,
                        accent = VioletBurden,
                        testPrefix = "pellet",
                        onChange = { updated ->
                            onUpdateInputs { it.copy(materials = it.materials.copy(pellet = updated)) }
                        }
                    )
                }
                MaterialCategory.MN_ORE -> {
                    FerrousCompositionEditorCard(
                        title = "Manganese Ore (Mn Ore) Assay (% wt)",
                        subtitle = "High-Mn oxide ore • MnO ${String.format("%.1f", mats.mnOre.mnoPct)}% • Fe ${String.format("%.1f", mats.mnOre.fePct)}%",
                        comp = mats.mnOre,
                        accent = EmeraldOptimal,
                        testPrefix = "mn_ore",
                        onChange = { updated ->
                            onUpdateInputs { it.copy(materials = it.materials.copy(mnOre = updated)) }
                        }
                    )
                }
                MaterialCategory.FE_MN_ORE -> {
                    FerrousCompositionEditorCard(
                        title = "Iron Ore with Manganese Assay (% wt)",
                        subtitle = "Ferruginous Mn ore • Fe ${String.format("%.1f", mats.feMnOre.fePct)}% • MnO ${String.format("%.1f", mats.feMnOre.mnoPct)}%",
                        comp = mats.feMnOre,
                        accent = TelemetryCyan,
                        testPrefix = "fe_mn_ore",
                        onChange = { updated ->
                            onUpdateInputs { it.copy(materials = it.materials.copy(feMnOre = updated)) }
                        }
                    )
                }
                MaterialCategory.COKE -> {
                    CokeEditorCard(
                        mats = mats,
                        cokeRateKg = inputs.cokeRateKgPerTHM,
                        onUpdateMaterials = { updatedMats ->
                            onUpdateInputs { it.copy(materials = updatedMats) }
                        }
                    )
                }
                MaterialCategory.PCI -> {
                    PciEditorCard(
                        mats = mats,
                        pciRateKg = inputs.pciRateKgPerTHM,
                        onUpdateMaterials = { updatedMats ->
                            onUpdateInputs { it.copy(materials = updatedMats) }
                        }
                    )
                }
                MaterialCategory.INPUT_GAS -> {
                    InputGasEditorCard(
                        mats = mats,
                        blastRateNm3Min = inputs.blastRateNm3Min,
                        onUpdateMaterials = { updatedMats ->
                            onUpdateInputs { it.copy(materials = updatedMats) }
                        }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun CalculatedOutputPreviewCard(snapshot: SimulationSnapshot) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calculated_output_preview"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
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
                    text = "Calculated Output Compositions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = "${String.format("%.1f", snapshot.hotMetalProductionTph)} t/h HM",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MoltenAmber
                )
            }

            OutputSummaryRow(
                title = "Hot Metal",
                items = "Fe ${String.format("%.2f", snapshot.hotMetalComp.fePct)}% • C ${String.format("%.2f", snapshot.hotMetalComp.cPct)}% • Si ${String.format("%.2f", snapshot.hotMetalComp.siPct)}% • Mn ${String.format("%.2f", snapshot.hotMetalComp.mnPct)}% • P ${String.format("%.2f", snapshot.hotMetalComp.pPct)}% • S ${String.format("%.3f", snapshot.hotMetalComp.sPct)}%",
                accent = MoltenOrange
            )
            OutputSummaryRow(
                title = "Slag (${snapshot.slagRateKgPerTHM.toInt()} kg/t) • Calculated B₂ = ${String.format("%.2f", snapshot.slagComp.basicityB2)}",
                items = "CaO ${String.format("%.1f", snapshot.slagComp.caoPct)}% • SiO₂ ${String.format("%.1f", snapshot.slagComp.sio2Pct)}% • Al₂O₃ ${String.format("%.1f", snapshot.slagComp.al2o3Pct)}% • MgO ${String.format("%.1f", snapshot.slagComp.mgoPct)}% • MnO ${String.format("%.1f", snapshot.slagComp.mnoPct)}%",
                accent = MoltenAmber
            )
            OutputSummaryRow(
                title = "Top Off-Gas",
                items = "CO ${String.format("%.1f", snapshot.topGasComp.coPct)}% • CO₂ ${String.format("%.1f", snapshot.topGasComp.co2Pct)}% • H₂ ${String.format("%.1f", snapshot.topGasComp.h2Pct)}% • N₂ ${String.format("%.1f", snapshot.topGasComp.n2Pct)}% • H₂O ${String.format("%.1f", snapshot.topGasComp.h2oPct)}%",
                accent = TelemetryCyan
            )
            OutputSummaryRow(
                title = "Calculated Bed Voidages & Brinkman ΔP (2,000 m³ BF)",
                items = "Burden ε = ${String.format("%.3f", snapshot.burdenVoidage)} (${String.format("%.1f", snapshot.burdenVoidage * 100f)}%) • CZ ε = ${String.format("%.3f", snapshot.cohesiveZoneVoidage)} • Deadman ε = ${String.format("%.3f", snapshot.deadmanVoidage)}\nFerrous d=${String.format("%.1f", snapshot.ferrousAvgDiameterMm)}mm / Coke d=${String.format("%.1f", snapshot.cokeAvgDiameterMm)}mm • ΔP Stack ${snapshot.upperStackDeltaPKPa.toInt()} kPa + Lower ${snapshot.lowerZoneDeltaPKPa.toInt()} kPa",
                accent = EmeraldOptimal
            )
        }
    }
}

@Composable
private fun OutputSummaryRow(title: String, items: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        Text(
            text = items,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FerrousBlendCard(
    mats: MaterialInputs,
    onUpdateBlend: (MaterialInputs) -> Unit
) {
    val shareSum = (
        mats.oreSharePct + mats.sinterSharePct + mats.pelletSharePct +
            mats.mnOreSharePct + mats.feMnOreSharePct
        ).coerceAtLeast(1f)
    val blendedFe = (
        mats.oreSharePct * mats.ironOre.fePct +
            mats.sinterSharePct * mats.sinter.fePct +
            mats.pelletSharePct * mats.pellet.fePct +
            mats.mnOreSharePct * mats.mnOre.fePct +
            mats.feMnOreSharePct * mats.feMnOre.fePct
        ) / shareSum
    val blendedMno = (
        mats.oreSharePct * mats.ironOre.mnoPct +
            mats.sinterSharePct * mats.sinter.mnoPct +
            mats.pelletSharePct * mats.pellet.mnoPct +
            mats.mnOreSharePct * mats.mnOre.mnoPct +
            mats.feMnOreSharePct * mats.feMnOre.mnoPct
        ) / shareSum

    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                    text = "Ferrous & Mn Burden Blend (Unlinked)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = "Sum ${String.format("%.1f", mats.totalBlendSharePct)}% • Fe ${String.format("%.1f", blendedFe)}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (mats.isBlendOver100Pct) MaterialTheme.colorScheme.error else EmeraldOptimal
                )
            }

            if (mats.isBlendOver100Pct) {
                Over100ErrorBanner(
                    groupName = "Ferrous Blend Share",
                    totalPct = mats.totalBlendSharePct,
                    hasSingleItemOver100 = mats.hasBlendItemOver100Pct,
                    testTag = "blend_over_100_error"
                )
            }

            StackedCompositionBar(
                segments = listOf(
                    CompositionSegment("Ore", mats.oreSharePct, MoltenOrange),
                    CompositionSegment("Sinter", mats.sinterSharePct, MoltenAmber),
                    CompositionSegment("Pellet", mats.pelletSharePct, VioletBurden),
                    CompositionSegment("Mn Ore", mats.mnOreSharePct, EmeraldOptimal),
                    CompositionSegment("Fe-Mn", mats.feMnOreSharePct, TelemetryCyan)
                )
            )

            DualSliderNumberRow(
                label = "Iron Ore (Lump) Share",
                unit = "%",
                value = mats.oreSharePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenOrange,
                testTag = "slider_blend_ore",
                onValueChange = { v -> onUpdateBlend(mats.withBlendShare(ore = v)) }
            )
            DualSliderNumberRow(
                label = "Sinter Share",
                unit = "%",
                value = mats.sinterSharePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenAmber,
                testTag = "slider_blend_sinter",
                onValueChange = { v -> onUpdateBlend(mats.withBlendShare(sinter = v)) }
            )
            DualSliderNumberRow(
                label = "Pellet Share",
                unit = "%",
                value = mats.pelletSharePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = VioletBurden,
                testTag = "slider_blend_pellet",
                onValueChange = { v -> onUpdateBlend(mats.withBlendShare(pellet = v)) }
            )
            DualSliderNumberRow(
                label = "Mn Ore Share",
                unit = "%",
                value = mats.mnOreSharePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = EmeraldOptimal,
                testTag = "slider_blend_mn_ore",
                onValueChange = { v -> onUpdateBlend(mats.withBlendShare(mnOre = v)) }
            )
            DualSliderNumberRow(
                label = "Iron Ore with Mn Share",
                unit = "%",
                value = mats.feMnOreSharePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_blend_fe_mn_ore",
                onValueChange = { v -> onUpdateBlend(mats.withBlendShare(feMnOre = v)) }
            )
        }
    }
}

@Composable
private fun FerrousCompositionEditorCard(
    title: String,
    subtitle: String,
    comp: FerrousMaterialComposition,
    accent: Color,
    testPrefix: String,
    onChange: (FerrousMaterialComposition) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            StackedCompositionBar(
                segments = listOf(
                    CompositionSegment("Fe ${String.format("%.1f", comp.fePct)}%", comp.fePct, MoltenOrange),
                    CompositionSegment("MnO ${String.format("%.1f", comp.mnoPct)}%", comp.mnoPct, EmeraldOptimal),
                    CompositionSegment("SiO₂ ${String.format("%.1f", comp.sio2Pct)}%", comp.sio2Pct, TelemetryCyan),
                    CompositionSegment("CaO ${String.format("%.1f", comp.caoPct)}%", comp.caoPct, MoltenAmber),
                    CompositionSegment("Al₂O₃ ${String.format("%.1f", comp.al2o3Pct)}%", comp.al2o3Pct, IndigoVapor),
                    CompositionSegment("Other ${String.format("%.1f", comp.otherPct)}%", comp.otherPct, VioletBurden)
                )
            )

            if (comp.isOver100Pct) {
                Over100ErrorBanner(
                    groupName = "Material Assay",
                    totalPct = comp.enteredSumPct,
                    hasSingleItemOver100 = comp.hasItemOver100Pct,
                    testTag = "${testPrefix}_over_100_error"
                )
            }

            DualSliderNumberRow(
                label = "Total Iron (Fe)",
                unit = "%",
                value = comp.fePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenOrange,
                testTag = "slider_${testPrefix}_fe",
                onValueChange = { v -> onChange(comp.withField(fe = v)) }
            )
            DualSliderNumberRow(
                label = "FeO (Wüstite Phase)",
                unit = "%",
                value = comp.feoPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = HearthCrimson,
                testTag = "slider_${testPrefix}_feo",
                onValueChange = { v -> onChange(comp.withField(feo = v)) }
            )
            DualSliderNumberRow(
                label = "SiO₂ (Silica)",
                unit = "%",
                value = comp.sio2Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_${testPrefix}_sio2",
                onValueChange = { v -> onChange(comp.withField(sio2 = v)) }
            )
            DualSliderNumberRow(
                label = "Al₂O₃ (Alumina)",
                unit = "%",
                value = comp.al2o3Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = IndigoVapor,
                testTag = "slider_${testPrefix}_al2o3",
                onValueChange = { v -> onChange(comp.withField(al2o3 = v)) }
            )
            DualSliderNumberRow(
                label = "CaO (Lime)",
                unit = "%",
                value = comp.caoPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenAmber,
                testTag = "slider_${testPrefix}_cao",
                onValueChange = { v -> onChange(comp.withField(cao = v)) }
            )
            DualSliderNumberRow(
                label = "MgO (Magnesia)",
                unit = "%",
                value = comp.mgoPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = EmeraldOptimal,
                testTag = "slider_${testPrefix}_mgo",
                onValueChange = { v -> onChange(comp.withField(mgo = v)) }
            )
            DualSliderNumberRow(
                label = "MnO (Manganese Oxide)",
                unit = "%",
                value = comp.mnoPct,
                valueRange = 0f..100f,
                decimals = 2,
                accent = VioletBurden,
                testTag = "slider_${testPrefix}_mno",
                onValueChange = { v -> onChange(comp.withField(mno = v)) }
            )
            DualSliderNumberRow(
                label = "P₂O₅ (Phosphorus)",
                unit = "%",
                value = comp.p2o5Pct,
                valueRange = 0f..25f,
                decimals = 2,
                accent = HearthCrimson,
                testTag = "slider_${testPrefix}_p2o5",
                onValueChange = { v -> onChange(comp.withField(p2o5 = v)) }
            )
            DualSliderNumberRow(
                label = "Moisture / LOI",
                unit = "%",
                value = comp.moistureLoiPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_${testPrefix}_moi",
                onValueChange = { v -> onChange(comp.withField(moistureLoi = v)) }
            )

            OtherRemainderBadge(
                label = if (comp.enteredSumPct > 100.05f) {
                    "Entered Sum (Over 100%!)"
                } else {
                    "Other (Bound O₂ in Oxides & Trace)"
                },
                valueText = if (comp.enteredSumPct > 100.05f) {
                    "${String.format("%.1f", comp.enteredSumPct)} %"
                } else {
                    "${String.format("%.1f", comp.otherPct)} %"
                },
                accent = accent,
                isError = comp.enteredSumPct > 100.05f
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )

            Text(
                text = "Ferrous Particle Sizing & Density (Upper Stack Alternating Layers)",
                style = MaterialTheme.typography.titleMedium,
                color = TelemetryCyan
            )

            DualSliderNumberRow(
                label = "Average Particle Diameter",
                unit = "mm",
                value = comp.avgDiameterMm,
                valueRange = 2f..80f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_${testPrefix}_diam",
                onValueChange = { v -> onChange(comp.withPhysical(avgDiameterMm = v)) }
            )
            DualSliderNumberRow(
                label = "Particle Density (Apparent)",
                unit = "kg/m³",
                value = comp.particleDensityKgM3,
                valueRange = 1500f..5500f,
                decimals = 0,
                accent = IndigoVapor,
                testTag = "slider_${testPrefix}_particle_density",
                onValueChange = { v -> onChange(comp.withPhysical(particleDensityKgM3 = v)) }
            )
            DualSliderNumberRow(
                label = "Bulk Density",
                unit = "kg/m³",
                value = comp.bulkDensityKgM3,
                valueRange = 600f..3600f,
                decimals = 0,
                accent = MoltenAmber,
                testTag = "slider_${testPrefix}_bulk_density",
                onValueChange = { v -> onChange(comp.withPhysical(bulkDensityKgM3 = v)) }
            )

            OtherRemainderBadge(
                label = "Calculated Material Voidage (1 − ρ_b / ρ_p)",
                valueText = "ε = ${String.format("%.3f", comp.materialVoidage)} (${String.format("%.1f", comp.materialVoidage * 100f)}%)",
                accent = EmeraldOptimal
            )
        }
    }
}

@Composable
private fun CokeEditorCard(
    mats: MaterialInputs,
    cokeRateKg: Float,
    onUpdateMaterials: (MaterialInputs) -> Unit
) {
    val c = mats.coke
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Metallurgical Coke Proximate (% of Coke)",
                style = MaterialTheme.typography.titleMedium,
                color = MoltenAmber
            )
            Text(
                text = "Charge Rate ${cokeRateKg.toInt()} kg/tHM • Total Ash ${String.format("%.1f", c.ashPct)}% of Coke",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            StackedCompositionBar(
                segments = listOf(
                    CompositionSegment("C ${String.format("%.1f", c.fixedCarbonPct)}%", c.fixedCarbonPct, MoltenAmber),
                    CompositionSegment("Ash ${String.format("%.1f", c.ashPct)}%", c.ashPct, TelemetryCyan),
                    CompositionSegment("VM/H₂O ${String.format("%.1f", c.volatileMatterPct + c.moisturePct)}%", c.volatileMatterPct + c.moisturePct, IndigoVapor),
                    CompositionSegment("S ${String.format("%.2f", c.sulfurPct)}%", c.sulfurPct, HearthCrimson),
                    CompositionSegment("Other ${String.format("%.1f", c.otherCokePct)}%", c.otherCokePct, EmeraldOptimal)
                )
            )

            if (c.isProximateOver100Pct) {
                Over100ErrorBanner(
                    groupName = "Coke Proximate",
                    totalPct = c.totalProximatePct,
                    hasSingleItemOver100 = c.hasProximateItemOver100Pct,
                    testTag = "coke_proximate_over_100_error"
                )
            }

            DualSliderNumberRow(
                label = "Fixed Carbon (C)",
                unit = "%",
                value = c.fixedCarbonPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenAmber,
                testTag = "slider_coke_fc",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withProximate(fixedCarbon = v))) }
            )
            DualSliderNumberRow(
                label = "Total Ash (% of Coke)",
                unit = "%",
                value = c.ashPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_coke_ash",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withProximate(ash = v))) }
            )
            DualSliderNumberRow(
                label = "Volatile Matter",
                unit = "%",
                value = c.volatileMatterPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = VioletBurden,
                testTag = "slider_coke_vm",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withProximate(volatileMatter = v))) }
            )
            DualSliderNumberRow(
                label = "Moisture H₂O",
                unit = "%",
                value = c.moisturePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_coke_moi",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withProximate(moisture = v))) }
            )
            DualSliderNumberRow(
                label = "Sulfur (S)",
                unit = "%",
                value = c.sulfurPct,
                valueRange = 0f..25f,
                decimals = 2,
                accent = HearthCrimson,
                testTag = "slider_coke_sulfur",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withProximate(sulfur = v))) }
            )

            OtherRemainderBadge(
                label = if (c.totalProximatePct > 100.05f) {
                    "Proximate Total (Over 100%!)"
                } else {
                    "Other (Trace H / N / Balance)"
                },
                valueText = if (c.totalProximatePct > 100.05f) {
                    "${String.format("%.1f", c.totalProximatePct)} %"
                } else {
                    "${String.format("%.1f", c.otherCokePct)} %"
                },
                accent = EmeraldOptimal,
                isError = c.totalProximatePct > 100.05f
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )

            Text(
                text = "Coke Ash Composition (% of Ash = 100%)",
                style = MaterialTheme.typography.titleMedium,
                color = TelemetryCyan
            )
            Text(
                text = "Assay of ash (${String.format("%.1f", c.ashPct)}% of coke) • Unlinked inputs",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (c.isAshOver100Pct) {
                Over100ErrorBanner(
                    groupName = "Coke Ash Oxides",
                    totalPct = c.totalAshPct,
                    hasSingleItemOver100 = c.hasAshItemOver100Pct,
                    testTag = "coke_ash_over_100_error"
                )
            }

            StackedCompositionBar(
                segments = listOf(
                    CompositionSegment("SiO₂ ${String.format("%.1f", c.ashSiO2Pct)}%", c.ashSiO2Pct, TelemetryCyan),
                    CompositionSegment("Al₂O₃ ${String.format("%.1f", c.ashAl2O3Pct)}%", c.ashAl2O3Pct, IndigoVapor),
                    CompositionSegment("Fe₂O₃ ${String.format("%.1f", c.ashFe2O3Pct)}%", c.ashFe2O3Pct, MoltenOrange),
                    CompositionSegment("CaO/MgO ${String.format("%.1f", c.ashCaOPct + c.ashMgOPct)}%", c.ashCaOPct + c.ashMgOPct, MoltenAmber),
                    CompositionSegment("Other ${String.format("%.1f", c.otherAshPct)}%", c.otherAshPct, EmeraldOptimal)
                )
            )

            DualSliderNumberRow(
                label = "Ash SiO₂ (% of Ash)",
                unit = "%",
                value = c.ashSiO2Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_coke_ash_sio2",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withAshOxide(ashSiO2 = v))) }
            )
            DualSliderNumberRow(
                label = "Ash Al₂O₃ (% of Ash)",
                unit = "%",
                value = c.ashAl2O3Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = IndigoVapor,
                testTag = "slider_coke_ash_al2o3",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withAshOxide(ashAl2O3 = v))) }
            )
            DualSliderNumberRow(
                label = "Ash CaO (% of Ash)",
                unit = "%",
                value = c.ashCaOPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenAmber,
                testTag = "slider_coke_ash_cao",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withAshOxide(ashCaO = v))) }
            )
            DualSliderNumberRow(
                label = "Ash MgO (% of Ash)",
                unit = "%",
                value = c.ashMgOPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = EmeraldOptimal,
                testTag = "slider_coke_ash_mgo",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withAshOxide(ashMgO = v))) }
            )
            DualSliderNumberRow(
                label = "Ash Fe₂O₃ (% of Ash)",
                unit = "%",
                value = c.ashFe2O3Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenOrange,
                testTag = "slider_coke_ash_fe2o3",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withAshOxide(ashFe2O3 = v))) }
            )

            OtherRemainderBadge(
                label = if (c.totalAshPct > 100.05f) {
                    "Ash Oxide Total (Over 100%!)"
                } else {
                    "Other Ash Oxides (TiO₂ / Alkalis / P₂O₅)"
                },
                valueText = if (c.totalAshPct > 100.05f) {
                    "${String.format("%.1f", c.totalAshPct)} %"
                } else {
                    "${String.format("%.1f", c.otherAshPct)} %"
                },
                accent = TelemetryCyan,
                isError = c.totalAshPct > 100.05f
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )

            Text(
                text = "Coke Sizing & Density (Stack Layers + Only Solid in CZ & Deadman)",
                style = MaterialTheme.typography.titleMedium,
                color = MoltenAmber
            )

            DualSliderNumberRow(
                label = "Coke Average Diameter",
                unit = "mm",
                value = c.avgDiameterMm,
                valueRange = 12f..120f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_coke_diam",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withPhysical(avgDiameterMm = v))) }
            )
            DualSliderNumberRow(
                label = "Coke Particle Density (Apparent)",
                unit = "kg/m³",
                value = c.particleDensityKgM3,
                valueRange = 600f..1700f,
                decimals = 0,
                accent = IndigoVapor,
                testTag = "slider_coke_particle_density",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withPhysical(particleDensityKgM3 = v))) }
            )
            DualSliderNumberRow(
                label = "Coke Bulk Density",
                unit = "kg/m³",
                value = c.bulkDensityKgM3,
                valueRange = 250f..950f,
                decimals = 0,
                accent = MoltenAmber,
                testTag = "slider_coke_bulk_density",
                onValueChange = { v -> onUpdateMaterials(mats.copy(coke = c.withPhysical(bulkDensityKgM3 = v))) }
            )

            OtherRemainderBadge(
                label = "Calculated Coke Voidage (1 − ρ_b / ρ_p)",
                valueText = "ε = ${String.format("%.3f", c.materialVoidage)} (${String.format("%.1f", c.materialVoidage * 100f)}%)",
                accent = EmeraldOptimal
            )
        }
    }
}

@Composable
private fun PciEditorCard(
    mats: MaterialInputs,
    pciRateKg: Float,
    onUpdateMaterials: (MaterialInputs) -> Unit
) {
    val p = mats.pci
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Pulverized Coal (PCI) Proximate (% of Coal)",
                style = MaterialTheme.typography.titleMedium,
                color = VioletBurden
            )
            Text(
                text = "Injection Rate ${pciRateKg.toInt()} kg/tHM • Ash ${String.format("%.1f", p.ashPct)}% of PCI",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            StackedCompositionBar(
                segments = listOf(
                    CompositionSegment("C ${String.format("%.1f", p.fixedCarbonPct)}%", p.fixedCarbonPct, MoltenAmber),
                    CompositionSegment("VM ${String.format("%.1f", p.volatileMatterPct)}%", p.volatileMatterPct, VioletBurden),
                    CompositionSegment("Ash ${String.format("%.1f", p.ashPct)}%", p.ashPct, TelemetryCyan),
                    CompositionSegment("H₂O/S", p.moisturePct + p.sulfurPct, HearthCrimson),
                    CompositionSegment("Other ${String.format("%.1f", p.otherPciPct)}%", p.otherPciPct, EmeraldOptimal)
                )
            )

            if (p.isProximateOver100Pct) {
                Over100ErrorBanner(
                    groupName = "PCI Proximate",
                    totalPct = p.totalProximatePct,
                    hasSingleItemOver100 = p.hasProximateItemOver100Pct,
                    testTag = "pci_proximate_over_100_error"
                )
            }

            DualSliderNumberRow(
                label = "Fixed Carbon (C)",
                unit = "%",
                value = p.fixedCarbonPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenAmber,
                testTag = "slider_pci_fc",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withProximate(fixedCarbon = v))) }
            )
            DualSliderNumberRow(
                label = "Volatile Matter (H₂/CH₄ eq.)",
                unit = "%",
                value = p.volatileMatterPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = VioletBurden,
                testTag = "slider_pci_vm",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withProximate(volatileMatter = v))) }
            )
            DualSliderNumberRow(
                label = "Total Ash (% of PCI)",
                unit = "%",
                value = p.ashPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_pci_ash",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withProximate(ash = v))) }
            )
            DualSliderNumberRow(
                label = "Moisture H₂O",
                unit = "%",
                value = p.moisturePct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_pci_moi",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withProximate(moisture = v))) }
            )
            DualSliderNumberRow(
                label = "Sulfur (S)",
                unit = "%",
                value = p.sulfurPct,
                valueRange = 0f..25f,
                decimals = 2,
                accent = HearthCrimson,
                testTag = "slider_pci_sulfur",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withProximate(sulfur = v))) }
            )

            OtherRemainderBadge(
                label = if (p.totalProximatePct > 100.05f) {
                    "PCI Proximate Total (Over 100%!)"
                } else {
                    "Other (Organic H / N / O)"
                },
                valueText = if (p.totalProximatePct > 100.05f) {
                    "${String.format("%.1f", p.totalProximatePct)} %"
                } else {
                    "${String.format("%.1f", p.otherPciPct)} %"
                },
                accent = EmeraldOptimal,
                isError = p.totalProximatePct > 100.05f
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )

            Text(
                text = "PCI Ash Composition (% of Ash = 100%)",
                style = MaterialTheme.typography.titleMedium,
                color = TelemetryCyan
            )

            if (p.isAshOver100Pct) {
                Over100ErrorBanner(
                    groupName = "PCI Ash Oxides",
                    totalPct = p.totalAshPct,
                    hasSingleItemOver100 = p.hasAshItemOver100Pct,
                    testTag = "pci_ash_over_100_error"
                )
            }

            DualSliderNumberRow(
                label = "Ash SiO₂ (% of Ash)",
                unit = "%",
                value = p.ashSiO2Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = TelemetryCyan,
                testTag = "slider_pci_ash_sio2",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withAshOxide(ashSiO2 = v))) }
            )
            DualSliderNumberRow(
                label = "Ash Al₂O₃ (% of Ash)",
                unit = "%",
                value = p.ashAl2O3Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = IndigoVapor,
                testTag = "slider_pci_ash_al2o3",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withAshOxide(ashAl2O3 = v))) }
            )
            DualSliderNumberRow(
                label = "Ash CaO (% of Ash)",
                unit = "%",
                value = p.ashCaOPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenAmber,
                testTag = "slider_pci_ash_cao",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withAshOxide(ashCaO = v))) }
            )
            DualSliderNumberRow(
                label = "Ash MgO (% of Ash)",
                unit = "%",
                value = p.ashMgOPct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = EmeraldOptimal,
                testTag = "slider_pci_ash_mgo",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withAshOxide(ashMgO = v))) }
            )
            DualSliderNumberRow(
                label = "Ash Fe₂O₃ (% of Ash)",
                unit = "%",
                value = p.ashFe2O3Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenOrange,
                testTag = "slider_pci_ash_fe2o3",
                onValueChange = { v -> onUpdateMaterials(mats.copy(pci = p.withAshOxide(ashFe2O3 = v))) }
            )

            OtherRemainderBadge(
                label = if (p.totalAshPct > 100.05f) {
                    "PCI Ash Total (Over 100%!)"
                } else {
                    "Other Ash Oxides"
                },
                valueText = if (p.totalAshPct > 100.05f) {
                    "${String.format("%.1f", p.totalAshPct)} %"
                } else {
                    "${String.format("%.1f", p.otherAshPct)} %"
                },
                accent = VioletBurden,
                isError = p.totalAshPct > 100.05f
            )
        }
    }
}

@Composable
private fun InputGasEditorCard(
    mats: MaterialInputs,
    blastRateNm3Min: Float,
    onUpdateMaterials: (MaterialInputs) -> Unit
) {
    val g = mats.inputGas
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Input Blast & Tuyere Gas (% vol)",
                style = MaterialTheme.typography.titleMedium,
                color = TelemetryCyan
            )
            Text(
                text = "Total Blast ${blastRateNm3Min.toInt()} Nm³/min • O₂ Enrich +${String.format("%.1f", (g.o2Pct - 21f).coerceAtLeast(0f))}%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (g.isOver100Pct) {
                Over100ErrorBanner(
                    groupName = "Input Blast Gas",
                    totalPct = g.totalGasPct,
                    hasSingleItemOver100 = g.hasItemOver100Pct,
                    testTag = "input_gas_over_100_error"
                )
            }

            StackedCompositionBar(
                segments = listOf(
                    CompositionSegment("N₂ ${String.format("%.1f", g.n2Pct)}%", g.n2Pct, IndigoVapor),
                    CompositionSegment("O₂ ${String.format("%.1f", g.o2Pct)}%", g.o2Pct, MoltenOrange),
                    CompositionSegment("H₂O ${String.format("%.1f", g.h2oPct)}%", g.h2oPct, TelemetryCyan),
                    CompositionSegment("CH₄/CO₂", g.ch4AuxPct + g.co2AuxPct, EmeraldOptimal),
                    CompositionSegment("Other ${String.format("%.1f", g.otherPct)}%", g.otherPct, VioletBurden)
                )
            )

            DualSliderNumberRow(
                label = "Oxygen (O₂)",
                unit = "%",
                value = g.o2Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = MoltenOrange,
                testTag = "slider_ingas_o2",
                onValueChange = { v -> onUpdateMaterials(mats.copy(inputGas = g.withField(o2 = v))) }
            )
            DualSliderNumberRow(
                label = "Nitrogen (N₂)",
                unit = "%",
                value = g.n2Pct,
                valueRange = 0f..100f,
                decimals = 1,
                accent = IndigoVapor,
                testTag = "slider_ingas_n2",
                onValueChange = { v -> onUpdateMaterials(mats.copy(inputGas = g.withField(n2 = v))) }
            )
            DualSliderNumberRow(
                label = "Steam / Moisture (H₂O)",
                unit = "%",
                value = g.h2oPct,
                valueRange = 0f..100f,
                decimals = 2,
                accent = TelemetryCyan,
                testTag = "slider_ingas_h2o",
                onValueChange = { v -> onUpdateMaterials(mats.copy(inputGas = g.withField(h2o = v))) }
            )
            DualSliderNumberRow(
                label = "Natural Gas Aux (CH₄)",
                unit = "%",
                value = g.ch4AuxPct,
                valueRange = 0f..100f,
                decimals = 2,
                accent = EmeraldOptimal,
                testTag = "slider_ingas_ch4",
                onValueChange = { v -> onUpdateMaterials(mats.copy(inputGas = g.withField(ch4Aux = v))) }
            )
            DualSliderNumberRow(
                label = "Top Gas / CO₂ Inject",
                unit = "%",
                value = g.co2AuxPct,
                valueRange = 0f..100f,
                decimals = 2,
                accent = MoltenAmber,
                testTag = "slider_ingas_co2",
                onValueChange = { v -> onUpdateMaterials(mats.copy(inputGas = g.withField(co2Aux = v))) }
            )

            OtherRemainderBadge(
                label = if (g.totalGasPct > 100.05f) {
                    "Input Gas Total (Over 100%!)"
                } else {
                    "Other (Argon / Inert Trace)"
                },
                valueText = if (g.totalGasPct > 100.05f) {
                    "${String.format("%.1f", g.totalGasPct)} %"
                } else {
                    "${String.format("%.1f", g.otherPct)} %"
                },
                accent = VioletBurden,
                isError = g.totalGasPct > 100.05f
            )
        }
    }
}

@Composable
private fun Over100ErrorBanner(
    groupName: String,
    totalPct: Float,
    hasSingleItemOver100: Boolean,
    testTag: String
) {
    val msg = when {
        hasSingleItemOver100 && totalPct > 100.05f ->
            "Error: Item exceeds 100% and $groupName total is ${String.format("%.1f", totalPct)}% (over 100% by +${String.format("%.1f", totalPct - 100f)}%)."
        hasSingleItemOver100 ->
            "Error: An input item in $groupName exceeds 100%."
        else ->
            "Error: $groupName total is ${String.format("%.1f", totalPct)}% — exceeds 100% by +${String.format("%.1f", totalPct - 100f)}%."
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = "Total exceeds 100 percent error",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun OtherRemainderBadge(
    label: String,
    valueText: String,
    accent: Color,
    isError: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isError) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                }
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (isError) MaterialTheme.colorScheme.error else accent
        )
    }
}

@Composable
private fun StackedCompositionBar(segments: List<CompositionSegment>) {
    val total = segments.sumOf { it.pct.toDouble() }.toFloat().coerceAtLeast(1f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            segments.filter { it.pct > 0.1f }.forEach { seg ->
                Box(
                    modifier = Modifier
                        .weight((seg.pct / total).coerceAtLeast(0.015f))
                        .fillMaxHeight()
                        .background(seg.color)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            segments.forEach { seg ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(seg.color)
                    )
                    Text(
                        text = seg.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
