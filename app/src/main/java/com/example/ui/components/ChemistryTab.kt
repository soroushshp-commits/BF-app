package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.simulation.ChemicalReactionState
import com.example.simulation.SimulationSnapshot
import com.example.ui.theme.EmeraldOptimal
import com.example.ui.theme.HearthCrimson
import com.example.ui.theme.IndigoVapor
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenOrange
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.VioletBurden

private data class CompoundSlice(
    val formula: String,
    val name: String,
    val pct: Float,
    val color: Color
)

@Composable
fun ChemistryView(
    snapshot: SimulationSnapshot,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("chemistry_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hot Metal Output & Composition
        item {
            CompoundCard(
                title = "Hot Metal (Pig Iron) — ${String.format("%.1f", snapshot.hotMetalProductionTph)} t/h",
                subtitle = "${snapshot.hotMetalDailyTpd.toInt()} t/day • Tapping Temp ${snapshot.hotMetalTempC.toInt()}°C",
                slices = listOf(
                    CompoundSlice("Fe", "Iron", snapshot.hotMetalComp.fePct, MoltenOrange),
                    CompoundSlice("C", "Carbon", snapshot.hotMetalComp.cPct, MoltenAmber),
                    CompoundSlice("Mn", "Manganese", snapshot.hotMetalComp.mnPct, TelemetryCyan),
                    CompoundSlice("Si", "Silicon", snapshot.hotMetalComp.siPct, IndigoVapor),
                    CompoundSlice("P", "Phosphorus", snapshot.hotMetalComp.pPct, VioletBurden),
                    CompoundSlice("S", "Sulfur", snapshot.hotMetalComp.sPct, HearthCrimson)
                ),
                unitLabel = "% wt",
                precisionDigits = 2
            )
        }

        // 2. Top Gas & Raceway Gas Composition
        item {
            CompoundCard(
                title = "Top Off-Gas (% vol) — ${snapshot.topGasFlowNm3Min.toInt()} Nm³/min",
                subtitle = "Gas Utilization ηCO = ${String.format("%.1f", snapshot.gasUtilizationEtaCo)}% • Temp ${snapshot.topGasTempC.toInt()}°C",
                slices = listOf(
                    CompoundSlice("N₂", "Nitrogen", snapshot.topGasComp.n2Pct, IndigoVapor),
                    CompoundSlice("CO", "Carbon Monoxide", snapshot.topGasComp.coPct, MoltenOrange),
                    CompoundSlice("CO₂", "Carbon Dioxide", snapshot.topGasComp.co2Pct, EmeraldOptimal),
                    CompoundSlice("H₂", "Hydrogen", snapshot.topGasComp.h2Pct, TelemetryCyan),
                    CompoundSlice("H₂O", "Water Vapor", snapshot.topGasComp.h2oPct, VioletBurden)
                ),
                unitLabel = "% vol",
                precisionDigits = 1
            )
        }

        item {
            CompoundCard(
                title = "Tuyere Raceway Gas (% vol)",
                subtitle = "Combustion gas at ${snapshot.racewayAdiabaticFlameTempC.toInt()}°C RAFT • Jet ${snapshot.racewayGasVelocityMs.toInt()} m/s",
                slices = listOf(
                    CompoundSlice("N₂", "Nitrogen", snapshot.racewayGasComp.n2Pct, IndigoVapor),
                    CompoundSlice("CO", "Carbon Monoxide", snapshot.racewayGasComp.coPct, MoltenAmber),
                    CompoundSlice("H₂", "Hydrogen", snapshot.racewayGasComp.h2Pct, TelemetryCyan),
                    CompoundSlice("H₂O", "Steam", snapshot.racewayGasComp.h2oPct, VioletBurden),
                    CompoundSlice("CO₂", "Residual CO₂", snapshot.racewayGasComp.co2Pct, EmeraldOptimal)
                ),
                unitLabel = "% vol",
                precisionDigits = 1
            )
        }

        // 3. Slag Composition
        item {
            CompoundCard(
                title = "Molten Slag — ${snapshot.slagRateKgPerTHM.toInt()} kg/tHM",
                subtitle = "Basicity B₂ (CaO/SiO₂) = ${String.format("%.2f", snapshot.slagComp.basicityB2)} • ${String.format("%.1f", snapshot.slagProductionTph)} t/h",
                slices = listOf(
                    CompoundSlice("CaO", "Lime", snapshot.slagComp.caoPct, MoltenAmber),
                    CompoundSlice("SiO₂", "Silica", snapshot.slagComp.sio2Pct, TelemetryCyan),
                    CompoundSlice("Al₂O₃", "Alumina", snapshot.slagComp.al2o3Pct, IndigoVapor),
                    CompoundSlice("MgO", "Magnesia", snapshot.slagComp.mgoPct, EmeraldOptimal),
                    CompoundSlice("S", "Sulfide Cap.", snapshot.slagComp.sulfurPct, VioletBurden),
                    CompoundSlice("MnO", "Manganese Ox.", snapshot.slagComp.mnoPct, Color(0xFF94A3B8)),
                    CompoundSlice("FeO", "Iron Loss", snapshot.slagComp.feoPct, HearthCrimson)
                ),
                unitLabel = "% wt",
                precisionDigits = 1
            )
        }

        // 4. Iron Ore Burden & Coke Fuel
        item {
            CompoundCard(
                title = "Iron Ore Burden Charge",
                subtitle = "Hematite/Magnetite Sinter & Pellets charged at Throat",
                slices = listOf(
                    CompoundSlice("Fe₂O₃", "Hematite", snapshot.oreComp.fe2o3Pct, MoltenOrange),
                    CompoundSlice("Fe₃O₄", "Magnetite", snapshot.oreComp.fe3o4Pct, MoltenAmber),
                    CompoundSlice("SiO₂", "Silica Gangue", snapshot.oreComp.sio2Pct, TelemetryCyan),
                    CompoundSlice("Al₂O₃", "Alumina Gangue", snapshot.oreComp.al2o3Pct, IndigoVapor),
                    CompoundSlice("FeO", "Wüstite", snapshot.oreComp.feoPct, HearthCrimson),
                    CompoundSlice("H₂O", "Moisture/LOI", snapshot.oreComp.moistureLoiPct, EmeraldOptimal),
                    CompoundSlice("CaO+", "Flux CaO/MgO", snapshot.oreComp.gangueCaOMgOPct, VioletBurden)
                ),
                unitLabel = "% wt",
                precisionDigits = 1
            )
        }

        item {
            CompoundCard(
                title = "Metallurgical Coke Composition",
                subtitle = "Total Fuel Rate ${snapshot.fuelRateKgPerTHM.toInt()} kg/tHM • CO₂ ${snapshot.co2IntensityKgPerTHM.toInt()} kg/tHM",
                slices = listOf(
                    CompoundSlice("C", "Fixed Carbon", snapshot.cokeComp.fixedCarbonPct, MoltenAmber),
                    CompoundSlice("Ash", "SiO₂ + Al₂O₃", snapshot.cokeComp.ashSio2Al2o3Pct, TelemetryCyan),
                    CompoundSlice("H₂O", "Moisture", snapshot.cokeComp.moisturePct, IndigoVapor),
                    CompoundSlice("VM", "Volatiles", snapshot.cokeComp.volatileMatterPct, EmeraldOptimal),
                    CompoundSlice("S", "Sulfur", snapshot.cokeComp.sulfurPct, HearthCrimson)
                ),
                unitLabel = "% wt",
                precisionDigits = 1
            )
        }

        // 5. Active Chemical Reactions Header
        item {
            Text(
                text = "Active Thermochemical Reactions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(snapshot.reactions, key = { it.name }) { reaction ->
            ReactionStateCard(reaction = reaction)
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun CompoundCard(
    title: String,
    subtitle: String,
    slices: List<CompoundSlice>,
    unitLabel: String,
    precisionDigits: Int
) {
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

            // Proportional Stacked Composition Bar
            val total = slices.sumOf { it.pct.toDouble() }.toFloat().coerceAtLeast(1f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                slices.filter { it.pct > 0.1f }.forEach { slice ->
                    Box(
                        modifier = Modifier
                            .weight((slice.pct / total).coerceAtLeast(0.015f))
                            .fillMaxHeight()
                            .background(slice.color)
                    )
                }
            }

            // Two-column compound percentage readout grid
            val rows = slices.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { slice ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(slice.color)
                                    )
                                    Column {
                                        Text(
                                            text = slice.formula,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = slice.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "${String.format("%.${precisionDigits}f", slice.pct)}$unitLabel",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = slice.color
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactionStateCard(reaction: ChemicalReactionState) {
    val isExo = reaction.enthalpyKjPerMol < 0f
    val thermalTagColor = if (isExo) MoltenOrange else TelemetryCyan
    val thermalLabel = if (isExo) {
        "Exothermic ΔH = ${reaction.enthalpyKjPerMol.toInt()} kJ/mol"
    } else {
        "Endothermic ΔH = +${reaction.enthalpyKjPerMol.toInt()} kJ/mol"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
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
                    text = reaction.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = reaction.zone.shortTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = reaction.equation,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = thermalLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = thermalTagColor
                )
                Text(
                    text = "${String.format("%.0f", reaction.rateKmolPerHr)} kmol/h • ${(reaction.progressFraction * 100).toInt()}% conv.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            LinearProgressIndicator(
                progress = { reaction.progressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = thermalTagColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}
