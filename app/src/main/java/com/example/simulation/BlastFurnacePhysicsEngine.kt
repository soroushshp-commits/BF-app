package com.example.simulation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object BlastFurnacePhysicsEngine {

    const val TOTAL_HEIGHT_M = 28.0f
    const val STOCKLINE_HEIGHT_M = 0.95f
    const val TUYERE_ELEVATION_M = 24.5f
    const val TUYERE_COUNT = 26
    private const val NODE_COUNT = 24

    fun furnaceRadiusAt(heightM: Float): Float {
        return when {
            heightM <= 3.0f -> 3.80f
            heightM <= 17.0f -> {
                val t = (heightM - 3.0f) / 14.0f
                3.80f + t * (6.10f - 3.80f)
            }
            heightM <= 20.2f -> 6.10f
            heightM <= 24.5f -> {
                val t = (heightM - 20.2f) / 4.3f
                6.10f - t * (6.10f - 5.25f)
            }
            else -> 5.25f
        }
    }

    /** Exact conical-frustum working volume from stockline (0.95m) to tuyere axis (24.5m) ≈ 2,000 m³ */
    fun workingVolumeM3(): Float {
        fun frustumVol(h: Float, r1: Float, r2: Float): Float =
            ((PI * h / 3.0) * (r1 * r1 + r1 * r2 + r2 * r2)).toFloat()

        val vThroat = frustumVol(3.0f - STOCKLINE_HEIGHT_M, 3.80f, 3.80f)
        val vStack = frustumVol(17.0f - 3.0f, 3.80f, 6.10f)
        val vBelly = frustumVol(20.2f - 17.0f, 6.10f, 6.10f)
        val vBosh = frustumVol(TUYERE_ELEVATION_M - 20.2f, 6.10f, 5.25f)
        return vThroat + vStack + vBelly + vBosh
    }

    private fun zoneForHeight(h: Float, czTop: Float, czBottom: Float): ThermalZoneId {
        return when {
            h < 3.0f -> ThermalZoneId.THROAT
            h < 10.5f -> ThermalZoneId.UPPER_STACK
            h < czTop -> ThermalZoneId.THERMAL_RESERVE
            h <= czBottom -> ThermalZoneId.COHESIVE_ZONE
            h < TUYERE_ELEVATION_M -> ThermalZoneId.DRIPPING_RACEWAY
            else -> ThermalZoneId.HEARTH
        }
    }

    fun step(
        previous: SimulationSnapshot,
        inputs: BlastFurnaceInputs,
        dtSec: Float,
        isInitial: Boolean = false
    ): SimulationSnapshot {
        val alphaFast = if (isInitial) 1.0f else (dtSec * 0.85f).coerceIn(0.05f, 0.65f)
        val alphaThermal = if (isInitial) 1.0f else (dtSec * 0.35f).coerceIn(0.02f, 0.35f)

        val mats = inputs.materials
        val inGas = mats.inputGas

        // 1. Blended Ferrous Burden Mass Balance (Iron Ore + Sinter + Pellet + Mn Ore + Fe-Mn Ore)
        val blendSum = (
            mats.oreSharePct + mats.sinterSharePct + mats.pelletSharePct +
                mats.mnOreSharePct + mats.feMnOreSharePct
            ).coerceAtLeast(1f)
        val wOre = mats.oreSharePct / blendSum
        val wSinter = mats.sinterSharePct / blendSum
        val wPellet = mats.pelletSharePct / blendSum
        val wMnOre = mats.mnOreSharePct / blendSum
        val wFeMnOre = mats.feMnOreSharePct / blendSum

        fun normFerrous(comp: FerrousMaterialComposition, get: (FerrousMaterialComposition) -> Float): Float {
            val scale = if (comp.enteredSumPct > 100f) 100f / comp.enteredSumPct else 1f
            return get(comp) * scale
        }

        fun blend(get: (FerrousMaterialComposition) -> Float): Float =
            wOre * normFerrous(mats.ironOre, get) +
                wSinter * normFerrous(mats.sinter, get) +
                wPellet * normFerrous(mats.pellet, get) +
                wMnOre * normFerrous(mats.mnOre, get) +
                wFeMnOre * normFerrous(mats.feMnOre, get)

        val blendedFePct = blend { it.fePct }.coerceIn(5f, 75f)
        val blendedFe2O3 = blend { it.derivedFe2O3Pct }
        val blendedFeO = blend { it.feoPct }
        val blendedSiO2 = blend { it.sio2Pct }
        val blendedAl2O3 = blend { it.al2o3Pct }
        val blendedCaO = blend { it.caoPct }
        val blendedMgO = blend { it.mgoPct }
        val blendedMnO = blend { it.mnoPct }
        val blendedP2O5 = blend { it.p2o5Pct }
        val blendedMoistureLoi = blend { it.moistureLoiPct }

        // 1.5 Separate Ferrous Burden vs Coke Sizing, Densities & Two-Region Voidages
        // Reason 1: Upper/Middle Stack has alternating Ferrous + Coke layers in series.
        // Reason 2: Below CZ softening/melting, Ferrous melts; Coke is the ONLY solid phase.
        fun harmonicBlend(get: (FerrousMaterialComposition) -> Float): Float {
            val inv = (wOre / get(mats.ironOre).coerceAtLeast(1e-3f)) +
                (wSinter / get(mats.sinter).coerceAtLeast(1e-3f)) +
                (wPellet / get(mats.pellet).coerceAtLeast(1e-3f)) +
                (wMnOre / get(mats.mnOre).coerceAtLeast(1e-3f)) +
                (wFeMnOre / get(mats.feMnOre).coerceAtLeast(1e-3f))
            return (1f / inv.coerceAtLeast(1e-5f))
        }

        val ferrousDiamMm = harmonicBlend { it.avgDiameterMm }.coerceIn(2f, 80f)
        val blendedParticleDensity = harmonicBlend { it.particleDensityKgM3 }.coerceIn(1200f, 5600f)
        val blendedBulkDensity = harmonicBlend { it.bulkDensityKgM3 }.coerceIn(500f, blendedParticleDensity * 0.88f)
        val epsFerrous = (1f - (blendedBulkDensity / blendedParticleDensity)).coerceIn(0.15f, 0.65f)

        val cokeDiamMm = mats.coke.avgDiameterMm.coerceIn(10f, 130f)
        val cokeParticleDensity = mats.coke.particleDensityKgM3.coerceIn(550f, 1800f)
        val cokeBulkDensity = mats.coke.bulkDensityKgM3.coerceIn(220f, cokeParticleDensity * 0.85f)
        val epsCoke = (1f - (cokeBulkDensity / cokeParticleDensity)).coerceIn(0.20f, 0.72f)

        // Binary size-ratio Yu-Standish packing contraction ONLY at thin ore/coke charging interfaces
        val sizeRatio = (min(ferrousDiamMm, cokeDiamMm) / max(ferrousDiamMm, cokeDiamMm)).coerceIn(0.05f, 1.0f)
        val mixingVoidLoss = (0.048f * (1f - sizeRatio)).coerceIn(0f, 0.045f)

        val effectiveBatchTons = inputs.totalChargeBatchTons
        val defaults = BlastFurnaceInputs()
        val batchChangedDirectly =
            inputs.ferrousBatchTons != defaults.ferrousBatchTons ||
                inputs.cokeBatchTons != defaults.cokeBatchTons
        val effectiveOreToCoke = if (batchChangedDirectly && inputs.oreToCokeRatio == defaults.oreToCokeRatio) {
            inputs.batchOreToCokeRatio
        } else {
            inputs.oreToCokeRatio
        }

        // Alternating layer volume fractions in stack (from O/C ratio and bulk densities)
        val volRatioFerrousToCoke = (effectiveOreToCoke / blendedBulkDensity) / (1f / cokeBulkDensity)
        val volFracFerrous = (volRatioFerrousToCoke / (1f + volRatioFerrousToCoke)).coerceIn(0.25f, 0.82f)
        val volFracCoke = 1f - volFracFerrous

        // Interface fraction increases with smaller batch weights (more ore/coke interfaces per meter)
        val deltaMix = (
            0.075f * min(volFracFerrous, volFracCoke) *
                (45f / effectiveBatchTons.coerceAtLeast(15f)).pow(0.35f)
            ).coerceIn(0.01f, 0.09f)
        val epsMix = (volFracFerrous * epsFerrous + volFracCoke * epsCoke - mixingVoidLoss).coerceIn(0.16f, 0.62f)

        val burdenVoidage = (
            (volFracFerrous - 0.5f * deltaMix) * epsFerrous +
                (volFracCoke - 0.5f * deltaMix) * epsCoke +
                deltaMix * epsMix
            ).coerceIn(0.20f, 0.65f)

        // Carman-Kozeny intrinsic permeabilities (m²) with industrial particle sphericities
        val phiFerrous = 0.64f
        val phiCoke = 0.74f
        val dFerrousEffM = (ferrousDiamMm / 1000f) * phiFerrous
        val dCokeEffM = (cokeDiamMm / 1000f) * phiCoke
        val dMixEffM = 1f / (volFracFerrous / dFerrousEffM + volFracCoke / dCokeEffM)

        val kFerrous = ((epsFerrous.pow(3) * dFerrousEffM * dFerrousEffM) /
            (150f * (1f - epsFerrous).pow(2))).coerceAtLeast(1e-9f)
        val kCoke = ((epsCoke.pow(3) * dCokeEffM * dCokeEffM) /
            (150f * (1f - epsCoke).pow(2))).coerceAtLeast(1e-9f)
        val kMix = ((epsMix.pow(3) * dMixEffM * dMixEffM) /
            (150f * (1f - epsMix).pow(2))).coerceAtLeast(1e-9f)

        // Alternating Ore + Coke Layers in Series: 1/K_stack = f_ore/K_ore + f_coke/K_coke + f_mix/K_mix
        val invKStack = ((volFracFerrous - 0.5f * deltaMix).coerceAtLeast(0.05f) / kFerrous) +
            ((volFracCoke - 0.5f * deltaMix).coerceAtLeast(0.05f) / kCoke) +
            (deltaMix / kMix)
        val kStackSeries = (1f / invKStack.coerceAtLeast(1f)).coerceAtLeast(1e-9f)

        // Sinter & Pellet improve reducibility and softening permeability vs lump ore and Mn ores
        val ferrousReducibilityBonus = (wPellet * 1.4f + wSinter * 0.9f - wOre * 1.5f - wFeMnOre * 1.4f - wMnOre * 2.0f)
        val ferrousPermeabilityBonus = (wPellet * 0.08f + wSinter * 0.04f - wOre * 0.11f - wFeMnOre * 0.10f - wMnOre * 0.14f)

        // 2. 26-Tuyere Configuration, Active Map, Diameter & Circumferential Asymmetry
        val normalizedTuyeres = List(TUYERE_COUNT) { idx -> inputs.tuyereStates.getOrElse(idx) { true } }
        val activeTuyeres = normalizedTuyeres.count { it }
        val tuyereDiamM = (inputs.tuyereDiameterMm / 1000f).coerceIn(0.05f, 0.25f)
        val singleTuyereAreaM2 = (PI * (tuyereDiamM * 0.5f) * (tuyereDiamM * 0.5f)).toFloat()
        val totalTuyereAreaM2 = (activeTuyeres * singleTuyereAreaM2).coerceAtLeast(0f)

        var sumCos = 0f
        var sumSin = 0f
        for (k in 0 until TUYERE_COUNT) {
            if (normalizedTuyeres[k]) {
                val theta = (k.toFloat() / TUYERE_COUNT) * 2f * PI.toFloat()
                sumCos += cos(theta)
                sumSin += sin(theta)
            }
        }
        val resultantMag = hypot(sumCos, sumSin)
        val closedFraction = (TUYERE_COUNT - activeTuyeres).toFloat() / TUYERE_COUNT
        val tuyereAsymmetryIndex = if (activeTuyeres == 0) {
            1.0f
        } else {
            (0.35f * closedFraction + 0.65f * (resultantMag / activeTuyeres.toFloat())).coerceIn(0f, 1f)
        }

        // 3. Input Gas & Tuyere Stoichiometry (normalized safely if user entered >100%)
        val gasNorm = if (inGas.totalGasPct > 100f) 100f / inGas.totalGasPct else 1f
        val effO2Pct = inGas.o2Pct * gasNorm
        val effN2Pct = inGas.n2Pct * gasNorm
        val effH2oPct = inGas.h2oPct * gasNorm
        val effCh4Pct = inGas.ch4AuxPct * gasNorm
        val effCo2Pct = inGas.co2AuxPct * gasNorm

        val o2Frac = (effO2Pct / 100f).coerceIn(0.12f, 0.70f)
        val h2oFrac = (effH2oPct / 100f).coerceIn(0.0f, 0.18f)
        val ch4Frac = (effCh4Pct / 100f).coerceIn(0.0f, 0.18f)
        val co2InFrac = (effCo2Pct / 100f).coerceIn(0.0f, 0.18f)
        val n2BlastFrac = (effN2Pct / 100f).coerceIn(0.10f, 0.90f)

        val effectiveBlastFlowNm3Min = if (activeTuyeres == 0) 0f else inputs.blastRateNm3Min
        val dryO2RateNm3Min = effectiveBlastFlowNm3Min * o2Frac
        val moistureO2EqNm3Min = effectiveBlastFlowNm3Min * (h2oFrac * 0.5f + co2InFrac * 0.5f)

        // 4. Raceway Adiabatic Flame Temperature (RAFT) driven by Input Gas, PCI & Blast Temp
        val o2EnrichAboveAir = (effO2Pct - 21.0f)
        val moistureEqGrams = effH2oPct * 8.04f // 1% H2O vol ≈ 8.04 g/Nm3
        val pciVmNorm = mats.pci.volatileMatterPct * (if (mats.pci.totalProximatePct > 100f) 100f / mats.pci.totalProximatePct else 1f)
        val pciCoolingFactor = 1.05f + (pciVmNorm - 18.5f) * 0.025f
        val targetRaft = (
            1985f +
                0.80f * (inputs.blastTempC - 1100f) +
                44.0f * o2EnrichAboveAir -
                5.5f * (moistureEqGrams - 10f) -
                effCh4Pct * 42.0f -
                effCo2Pct * 28.0f -
                pciCoolingFactor * (inputs.pciRateKgPerTHM - 120f) -
                tuyereAsymmetryIndex * 55f
            ).coerceIn(1200f, 2900f)

        // 5. Darcy-Brinkman-Forchheimer Radial Gas Flow Profile (separate K_ferrous & K_coke in series)
        val stackMeanRadiusM = 4.95f
        val stackMeanTempK = ((previous.topGasTempC + 1020f) * 0.5f + 273.15f).coerceIn(600f, 1400f)
        val stackAbsPKPa = (inputs.topPressureKPa + 101.325f + previous.upperStackDeltaPKPa * 0.5f).coerceAtLeast(150f)
        val stackMuGas = 1.72e-5f * (stackMeanTempK / 273.15f).pow(0.68f)
        val stackRhoGas = (stackAbsPKPa * 1000f * 0.0292f) / (8.314f * stackMeanTempK)
        val estStackGasNm3Sec = (if (activeTuyeres == 0) 0f else inputs.blastRateNm3Min * 1.38f / 60f)
            .coerceAtLeast(5f)
        val estU0 = ((estStackGasNm3Sec * (stackMeanTempK / 273.15f) * (101.325f / stackAbsPKPa)) /
            (PI.toFloat() * stackMeanRadiusM * stackMeanRadiusM)).coerceIn(0.25f, 4.5f)
        val stackDispersionVisc = (stackMuGas + stackRhoGas * estU0 * (0.045f * stackMeanRadiusM + 1.8f * dMixEffM) * 48f)
            .coerceIn(6f, 80f)
        val cfStackMean = (1.75f / kotlin.math.sqrt(150f)) / burdenVoidage.pow(1.5f)
        val dDragMean = (stackMuGas / kStackSeries) + (stackRhoGas * cfStackMean * estU0 / kotlin.math.sqrt(kStackSeries))
        val brinkmanWallBoundaryLayerM = kotlin.math.sqrt((stackDispersionVisc / dDragMean.coerceAtLeast(1f)).toDouble())
            .toFloat()
            .coerceIn(0.06f, 0.90f)
        val brinkmanDarcyNumberE6 = ((kStackSeries / (stackMeanRadiusM * stackMeanRadiusM)) * 1_000_000f)
            .coerceIn(0.0005f, 5.0f)

        val radialBurdenProfile = computeBrinkmanRadialProfile(
            inputs = inputs,
            effectiveOreToCoke = effectiveOreToCoke,
            baseBurdenVoidage = burdenVoidage,
            kFerrous = kFerrous,
            kCoke = kCoke,
            kMix = kMix,
            deltaMix = deltaMix,
            blendedBulkDensity = blendedBulkDensity,
            cokeBulkDensity = cokeBulkDensity,
            muGas = stackMuGas,
            rhoGas = stackRhoGas,
            muEff = stackDispersionVisc,
            u0 = estU0,
            stackRadiusM = stackMeanRadiusM,
            deltaBM = brinkmanWallBoundaryLayerM,
            meanTopTempC = previous.topGasTempC
        )
        val centerGasAvg = radialBurdenProfile.take(3).map { it.gasVelocityRatio }.average().toFloat()
        val wallGasAvg = radialBurdenProfile.takeLast(3).map { it.gasVelocityRatio }.average().toFloat().coerceAtLeast(0.25f)
        val centralGasFlowIndex = (centerGasAvg / wallGasAvg).coerceIn(0.45f, 2.85f)

        val burdenEtaBonus = when (inputs.burdenShapeMode) {
            BurdenShapeMode.M_SHAPE -> +1.8f
            BurdenShapeMode.V_COKE_ENCLOSED -> +1.3f
            BurdenShapeMode.V_SHAPE -> +0.9f
            BurdenShapeMode.FLAT -> -0.6f
            BurdenShapeMode.W_SHAPE -> -2.2f
        } + ((inputs.chuteTiltAngleDeg - 38f) * 0.08f) - ((inputs.centerCokeRatioPct - 18f) * 0.05f)

        // 6. Fuel Carbon & Gas Utilization (eta_CO) scaled to 2,000 m³ nominal blast (3600 Nm3/min)
        val fuelRate = inputs.cokeRateKgPerTHM + inputs.pciRateKgPerTHM
        val effectiveCarbonKgPerTHM = inputs.cokeRateKgPerTHM * (mats.coke.fixedCarbonPct / 100f) +
            inputs.pciRateKgPerTHM * ((mats.pci.fixedCarbonPct + mats.pci.volatileMatterPct * 0.38f) / 100f)
        val carbonSupplyRatio = (effectiveCarbonKgPerTHM / 402f).coerceIn(0.75f, 1.35f)

        val burdenPermeabilityFactor = (
            1.0f - 0.14f * ((effectiveOreToCoke - 3.85f) / 1.4f) +
                0.08f * ((blendedFePct - 62f) / 6f) +
                (inputs.centerCokeRatioPct - 18f) * 0.0025f +
                (burdenVoidage - 0.445f) * 0.9f +
                ferrousPermeabilityBonus
            ).coerceIn(0.62f, 1.28f)

        val targetEtaCo = (
            48.5f +
                burdenEtaBonus +
                ferrousReducibilityBonus +
                (effectiveOreToCoke - 3.85f) * 3.1f +
                (blendedFePct - 62.0f) * 0.38f -
                (effectiveBlastFlowNm3Min - 3600f) * 0.0022f +
                (inputs.topPressureKPa - 210f) * 0.022f -
                (inputs.pciRateKgPerTHM - 145f) * 0.015f -
                tuyereAsymmetryIndex * 5.2f
            ).coerceIn(30.0f, 58.5f)

        // 7. Hot Metal Production (t/h) for 2,000 m³ BF from Oxygen-Carbon & Blended Fe Mass Balance
        val totalTuyereO2EquivalentNm3Hr = (dryO2RateNm3Min + moistureO2EqNm3Min) * 60f
        val specificO2PerTHM = (
            248f -
                (blendedFePct - 62.0f) * 1.55f -
                (targetEtaCo - 48.5f) * 1.4f +
                (fuelRate - 480f) * 0.18f
            ).coerceIn(190f, 330f)
        val oreConstraintFactor = (effectiveOreToCoke / 3.85f).pow(0.24f).coerceIn(0.85f, 1.18f)
        val targetHmTph = if (activeTuyeres == 0) {
            0f
        } else {
            (
                (totalTuyereO2EquivalentNm3Hr / specificO2PerTHM) *
                    oreConstraintFactor *
                    carbonSupplyRatio.coerceAtMost(1.12f) *
                    burdenPermeabilityFactor.coerceAtLeast(0.70f) *
                    (1f - tuyereAsymmetryIndex * 0.14f)
                ).coerceIn(20f, 650f)
        }

        val hmTph = lerp(previous.hotMetalProductionTph, targetHmTph, alphaThermal)
        val raftC = lerp(previous.racewayAdiabaticFlameTempC, targetRaft, alphaFast)
        val etaCo = lerp(previous.gasUtilizationEtaCo, targetEtaCo, alphaThermal)

        // 8. Hot Metal Temperature & Cohesive Zone Position (scaled to 28.0 m height)
        val heatInputIndex = (
            (raftC - 2150f) * 0.11f +
                (effectiveCarbonKgPerTHM - 402f) * 0.34f -
                (effectiveOreToCoke - 3.85f) * 24f -
                (moistureEqGrams - 14f) * 1.1f
            )
        val targetHmTemp = (1505f + heatInputIndex).coerceIn(1220f, 1700f)
        val hmTempC = lerp(previous.hotMetalTempC, targetHmTemp, alphaThermal)

        val czCenterM = (
            18.7f -
                (hmTempC - 1505f) * 0.022f -
                o2EnrichAboveAir * 0.20f +
                (effectiveBlastFlowNm3Min - 3600f) * 0.0006f
            ).coerceIn(15.2f, 21.8f)
        val czThicknessM = (
            3.7f +
                (effectiveOreToCoke - 3.85f) * 0.78f -
                (blendedFePct - 62.0f) * 0.10f
            ).coerceIn(2.2f, 5.4f)
        val czTop = (czCenterM - czThicknessM * 0.5f).coerceAtLeast(12.2f)
        val czBottom = (czCenterM + czThicknessM * 0.5f).coerceAtMost(23.6f)

        val czShape = when (inputs.burdenShapeMode) {
            BurdenShapeMode.V_SHAPE -> if (centralGasFlowIndex >= 1.05f) CohesiveZoneShape.INVERTED_V else CohesiveZoneShape.DOUBLE_PEAK_M
            BurdenShapeMode.V_COKE_ENCLOSED -> CohesiveZoneShape.INVERTED_V
            BurdenShapeMode.M_SHAPE -> CohesiveZoneShape.DOUBLE_PEAK_M
            BurdenShapeMode.FLAT -> CohesiveZoneShape.FLAT_ARCH
            BurdenShapeMode.W_SHAPE -> CohesiveZoneShape.W_ARCH
        }
        val czApexHeightM = when (czShape) {
            CohesiveZoneShape.INVERTED_V -> (czTop - 1.4f * (centralGasFlowIndex - 0.8f).coerceIn(0.2f, 1.8f)).coerceAtLeast(11.5f)
            CohesiveZoneShape.DOUBLE_PEAK_M -> czTop - 0.35f
            CohesiveZoneShape.FLAT_ARCH -> czCenterM - 0.7f
            CohesiveZoneShape.W_ARCH -> (czCenterM + 0.95f).coerceAtMost(czBottom)
        }
        val czRootHeightM = when (czShape) {
            CohesiveZoneShape.INVERTED_V -> czBottom + 0.5f
            CohesiveZoneShape.DOUBLE_PEAK_M -> czBottom + 0.2f
            CohesiveZoneShape.FLAT_ARCH -> czBottom - 0.25f
            CohesiveZoneShape.W_ARCH -> (czTop - 0.6f).coerceAtLeast(13.2f)
        }

        // Cohesive Zone Voidage (Ferrous burden softens/melts; Coke Slits are the ONLY open solid passages)
        val cokeSlitSizeFactor = (cokeDiamMm / 52.0f).pow(0.18f).coerceIn(0.75f, 1.22f)
        val thermalSlitFactor = (1f + (hmTempC - 1505f) * 0.0005f).coerceIn(0.88f, 1.12f)
        val czThicknessAdjust = (1.0f - (czThicknessM - 3.7f) * 0.045f).coerceIn(0.75f, 1.18f)
        val slitOpenFraction = (volFracCoke * czThicknessAdjust).coerceIn(0.16f, 0.68f)
        val cohesiveZoneVoidage = (
            slitOpenFraction * epsCoke * cokeSlitSizeFactor * thermalSlitFactor + 0.068f
            ).coerceIn(0.09f, 0.44f)
        val kCohesiveCoke = (
            (cohesiveZoneVoidage.pow(3) * dCokeEffM * dCokeEffM) /
                (150f * (1f - cohesiveZoneVoidage).pow(2))
            ) * (slitOpenFraction / 0.34f).coerceIn(0.55f, 1.65f)

        // 9. Slag Volume & Composition (% wt) + Calculated Basicity B2 from Input Material Gangue & 100%-Basis Coke/PCI Ash
        val cokeProxNorm = if (mats.coke.totalProximatePct > 100f) 100f / mats.coke.totalProximatePct else 1f
        val cokeAshNorm = if (mats.coke.totalAshPct > 100f) 100f / mats.coke.totalAshPct else 1f
        val pciProxNorm = if (mats.pci.totalProximatePct > 100f) 100f / mats.pci.totalProximatePct else 1f
        val pciAshNorm = if (mats.pci.totalAshPct > 100f) 100f / mats.pci.totalAshPct else 1f

        val cokeAshKg = inputs.cokeRateKgPerTHM * ((mats.coke.ashPct * cokeProxNorm) / 100f)
        val pciAshKg = inputs.pciRateKgPerTHM * ((mats.pci.ashPct * pciProxNorm) / 100f)
        val ashFeKg = cokeAshKg * ((mats.coke.ashFe2O3Pct * cokeAshNorm) / 100f) * 0.6994f +
            pciAshKg * ((mats.pci.ashFe2O3Pct * pciAshNorm) / 100f) * 0.6994f

        val ferrousBurdenKgPerTHM = ((942f - ashFeKg).coerceAtLeast(450f) / (blendedFePct / 100f))
            .coerceIn(1200f, 5500f)

        val inputSiO2Kg = ferrousBurdenKgPerTHM * (blendedSiO2 / 100f) +
            cokeAshKg * ((mats.coke.ashSiO2Pct * cokeAshNorm) / 100f) +
            pciAshKg * ((mats.pci.ashSiO2Pct * pciAshNorm) / 100f)
        val inputAl2O3Kg = ferrousBurdenKgPerTHM * (blendedAl2O3 / 100f) +
            cokeAshKg * ((mats.coke.ashAl2O3Pct * cokeAshNorm) / 100f) +
            pciAshKg * ((mats.pci.ashAl2O3Pct * pciAshNorm) / 100f)
        val inputCaOKg = ferrousBurdenKgPerTHM * (blendedCaO / 100f) +
            cokeAshKg * ((mats.coke.ashCaOPct * cokeAshNorm) / 100f) +
            pciAshKg * ((mats.pci.ashCaOPct * pciAshNorm) / 100f)
        val inputMgOKg = ferrousBurdenKgPerTHM * (blendedMgO / 100f) +
            cokeAshKg * ((mats.coke.ashMgOPct * cokeAshNorm) / 100f) +
            pciAshKg * ((mats.pci.ashMgOPct * pciAshNorm) / 100f)
        val inputMnOKg = ferrousBurdenKgPerTHM * (blendedMnO / 100f)
        val inputP2O5Kg = ferrousBurdenKgPerTHM * (blendedP2O5 / 100f)
        val totalSulfurKg = inputs.cokeRateKgPerTHM * ((mats.coke.sulfurPct * cokeProxNorm) / 100f) +
            inputs.pciRateKgPerTHM * ((mats.pci.sulfurPct * pciProxNorm) / 100f) +
            ferrousBurdenKgPerTHM * 0.00025f

        val rawInputBasicity = (inputCaOKg / (inputSiO2Kg - 10f).coerceAtLeast(15f)).coerceIn(0.25f, 3.0f)

        // Hot Metal Silicon reduced from input SiO2 (leaves remaining SiO2 in slag)
        val hmSiTarget = (
            0.46f +
                (hmTempC - 1505f) * 0.0085f +
                ((inputSiO2Kg - 105f) * 0.0032f) -
                (rawInputBasicity - 1.16f) * 0.42f
            ).coerceIn(0.12f, 2.50f)
        val siToMetalKg = hmSiTarget * 10f
        val slagSiO2Kg = (inputSiO2Kg - siToMetalKg * (60.08f / 28.085f)).coerceAtLeast(15f)

        // Slag CaO and MgO come directly from input materials (no artificial target basicity trim)
        val slagCaOKg = inputCaOKg.coerceAtLeast(2f)
        val slagMgOKg = inputMgOKg.coerceAtLeast(1f)
        val calculatedBasicityB2 = (slagCaOKg / slagSiO2Kg.coerceAtLeast(1f)).coerceIn(0.05f, 4.5f)

        // Mn partition (~60-80% to Hot Metal, remainder as MnO in slag)
        val mnRecoveryToMetal = (0.64f + (hmTempC - 1505f) * 0.002f + (calculatedBasicityB2 - 1.16f) * 0.14f)
            .coerceIn(0.40f, 0.85f)
        val totalMnKg = inputMnOKg * (54.938f / 70.937f)
        val hmMn = ((totalMnKg * mnRecoveryToMetal) / 10f).coerceIn(0.02f, 18.0f)
        val slagMnOKg = (inputMnOKg * (1f - mnRecoveryToMetal)).coerceAtLeast(0.2f)

        // Phosphorus partition (~90% reports to Hot Metal under BF reducing conditions)
        val totalPKg = inputP2O5Kg * (61.948f / 141.945f)
        val hmP = ((totalPKg * 0.90f) / 10f).coerceIn(0.01f, 1.20f)

        // Sulfur partition Ls = (S)/[S] driven by calculated basicity & hearth temp
        val sulfurPartitionLs = (34f + (calculatedBasicityB2 - 1.15f) * 42f + (hmTempC - 1505f) * 0.22f)
            .coerceIn(8f, 95f)
        val rawSlagBaseKg = (slagCaOKg + slagSiO2Kg + inputAl2O3Kg + slagMgOKg + slagMnOKg).coerceAtLeast(50f)
        val slagFeOFrac = (0.65f + ((1505f - hmTempC) * 0.025f).coerceAtLeast(-0.35f)).coerceIn(0.25f, 4.5f) / 100f
        val targetSlagKgPerTHM = (rawSlagBaseKg / (1f - slagFeOFrac - 0.015f)).coerceIn(60f, 1400f)
        val slagRate = lerp(previous.slagRateKgPerTHM, targetSlagKgPerTHM, alphaThermal)

        // Solve S balance: totalS = [S]*10 + (S)_slag_kg, where ((S)/slagKg*100) / [S] = Ls
        val hmS = (totalSulfurKg / (10f + sulfurPartitionLs * (slagRate / 100f))).coerceIn(0.008f, 0.350f)
        val slagSKg = (totalSulfurKg - hmS * 10f).coerceAtLeast(0.2f)
        val slagFeOKg = targetSlagKgPerTHM * slagFeOFrac

        val slagTotalCalc = (slagCaOKg + slagSiO2Kg + inputAl2O3Kg + slagMgOKg + slagFeOKg + slagMnOKg + slagSKg)
            .coerceAtLeast(1f)
        val slagCaO = slagCaOKg / slagTotalCalc * 100f
        val slagSiO2 = slagSiO2Kg / slagTotalCalc * 100f
        val slagAl2O3 = inputAl2O3Kg / slagTotalCalc * 100f
        val slagMgO = slagMgOKg / slagTotalCalc * 100f
        val slagFeO = slagFeOKg / slagTotalCalc * 100f
        val slagMnO = slagMnOKg / slagTotalCalc * 100f
        val slagS = slagSKg / slagTotalCalc * 100f

        val slagComp = SlagComposition(
            caoPct = slagCaO,
            sio2Pct = slagSiO2,
            al2o3Pct = slagAl2O3,
            mgoPct = slagMgO,
            feoPct = slagFeO,
            mnoPct = slagMnO,
            sulfurPct = slagS,
            basicityB2 = slagCaO / slagSiO2.coerceAtLeast(0.5f)
        )

        // 9. Hot Metal Composition (% wt)
        val hmSi = hmSiTarget
        val hmC = (4.58f + (hmTempC - 1505f) * 0.0022f - hmSi * 0.22f + hmMn * 0.03f).coerceIn(3.80f, 5.40f)
        val hmFe = (100f - hmC - hmSi - hmMn - hmP - hmS).coerceIn(72.0f, 96.2f)

        val hotMetalComp = HotMetalComposition(
            fePct = hmFe,
            cPct = hmC,
            siPct = hmSi,
            mnPct = hmMn,
            pPct = hmP,
            sPct = hmS
        )

        // 10. Blended Ferrous Burden & Coke Output Summaries (% wt, normalized to 100%)
        val rawOreFe3O4 = blendedFeO * 0.25f
        val rawOreFeO = blendedFeO * 0.75f
        val rawOreCaOMgO = blendedCaO + blendedMgO + blendedMnO + blendedP2O5
        val rawOreSum = (blendedFe2O3 + rawOreFe3O4 + rawOreFeO + blendedSiO2 + blendedAl2O3 + rawOreCaOMgO + blendedMoistureLoi)
            .coerceAtLeast(1f)
        val oreScale = 100f / rawOreSum
        val oreComp = IronOreComposition(
            fe2o3Pct = blendedFe2O3 * oreScale,
            fe3o4Pct = rawOreFe3O4 * oreScale,
            feoPct = rawOreFeO * oreScale,
            sio2Pct = blendedSiO2 * oreScale,
            al2o3Pct = blendedAl2O3 * oreScale,
            gangueCaOMgOPct = rawOreCaOMgO * oreScale,
            moistureLoiPct = blendedMoistureLoi * oreScale
        )

        val rawCokeAshAndOther = (mats.coke.ashPct + mats.coke.otherCokePct) * cokeProxNorm
        val cokeComp = CokeComposition(
            fixedCarbonPct = mats.coke.fixedCarbonPct * cokeProxNorm,
            ashSio2Al2o3Pct = rawCokeAshAndOther,
            volatileMatterPct = mats.coke.volatileMatterPct * cokeProxNorm,
            moisturePct = mats.coke.moisturePct * cokeProxNorm,
            sulfurPct = mats.coke.sulfurPct * cokeProxNorm
        )

        // 11. Raceway & Top Gas Compositions (% vol) from Input Gas + PCI Volatiles + Coke Moisture
        val racewayH2 = (
            effH2oPct * 0.85f +
                effCh4Pct * 1.85f +
                inputs.pciRateKgPerTHM * (pciVmNorm / 18.5f) * 0.022f +
                (mats.coke.volatileMatterPct * cokeProxNorm) * 0.35f
            ).coerceIn(1.5f, 16.5f)
        val racewayCo2 = (0.20f + effCo2Pct * 0.18f).coerceIn(0.15f, 2.5f)
        val racewayH2o = (0.35f + effH2oPct * 0.12f).coerceIn(0.25f, 2.5f)
        val coPotential = 2f * o2Frac + ch4Frac + co2InFrac * 2f + h2oFrac
        val racewayN2 = ((100f - racewayH2 - racewayCo2 - racewayH2o) *
            (n2BlastFrac / (n2BlastFrac + coPotential).coerceAtLeast(0.2f)))
            .coerceIn(28f, 75f)
        val racewayCo = (100f - racewayH2 - racewayCo2 - racewayH2o - racewayN2).coerceAtLeast(20f)

        val racewayGas = GasComposition(
            coPct = racewayCo,
            co2Pct = racewayCo2,
            h2Pct = racewayH2,
            n2Pct = racewayN2,
            h2oPct = racewayH2o
        )

        // Top gas after indirect reduction (CO -> CO2, H2 -> H2O) & burden moisture evaporation
        val totalCoPlusCo2 = (racewayCo * 1.12f + effCo2Pct * 0.45f).coerceIn(34f, 58f)
        val topCo2 = totalCoPlusCo2 * (etaCo / 100f)
        val topCo = totalCoPlusCo2 - topCo2
        val h2Util = 0.36f
        val topH2 = (racewayH2 * (1f - h2Util) + 0.6f).coerceIn(1.2f, 12.0f)
        val topH2o = (racewayH2 * h2Util + 0.7f + blendedMoistureLoi * 0.45f + (mats.coke.moisturePct * cokeProxNorm) * 0.20f)
            .coerceIn(1.0f, 8.5f)
        val topN2 = (100f - topCo - topCo2 - topH2 - topH2o).coerceIn(25f, 65f)

        val topGas = GasComposition(
            coPct = topCo,
            co2Pct = topCo2,
            h2Pct = topH2,
            n2Pct = topN2,
            h2oPct = topH2o
        )

        val topGasFlow = effectiveBlastFlowNm3Min * (1.36f + o2EnrichAboveAir * 0.025f + inputs.pciRateKgPerTHM * 0.0004f)
        val targetTopGasTemp = (
            175f +
                (effectiveBlastFlowNm3Min - 3600f) * 0.020f -
                (effectiveOreToCoke - 3.85f) * 32f +
                (50f - etaCo) * 2.8f -
                blendedMoistureLoi * 4.5f
            ).coerceIn(60f, 450f)
        val topGasTempC = lerp(previous.topGasTempC, targetTopGasTemp, alphaThermal)

        // Deadman & Bosh Coke-Only Voidage (Ferrous has melted; Coke is the ONLY solid phase + liquid holdup)
        val degradedCokeEps = (epsCoke * 0.90f * (cokeDiamMm / 52.0f).pow(0.08f)).coerceIn(0.22f, 0.56f)
        val liquidHoldupPenalty = (
            0.075f * (52.0f / cokeDiamMm).pow(0.50f) * (slagRate / 280f).coerceIn(0.60f, 1.55f)
            ).coerceIn(0.02f, 0.24f)
        val deadmanVoidage = (degradedCokeEps * (1f - liquidHoldupPenalty)).coerceIn(0.14f, 0.50f)
        val dDeadmanEffM = dCokeEffM * 0.68f
        val kLowerCoke = ((deadmanVoidage.pow(3) * dDeadmanEffM * dDeadmanEffM) /
            (150f * (1f - deadmanVoidage).pow(2))).coerceAtLeast(1e-9f)

        // 10. Two-Region Darcy-Brinkman-Forchheimer Pressure Drop & Velocity Vectors
        val burdenShapeResistanceFactor = when (inputs.burdenShapeMode) {
            BurdenShapeMode.V_COKE_ENCLOSED -> 0.87f
            BurdenShapeMode.V_SHAPE -> 0.90f
            BurdenShapeMode.M_SHAPE -> 0.96f
            BurdenShapeMode.FLAT -> 1.06f
            BurdenShapeMode.W_SHAPE -> 1.18f
        } * (1.0f - (inputs.centerCokeRatioPct - 18f) * 0.0065f).coerceIn(0.84f, 1.16f) *
            (1.0f - (effectiveBatchTons - 45f) * 0.0022f).coerceIn(0.90f, 1.10f)

        val lowerShapeRootFactor = when (inputs.burdenShapeMode) {
            BurdenShapeMode.V_COKE_ENCLOSED -> 0.91f
            BurdenShapeMode.V_SHAPE -> 0.94f
            BurdenShapeMode.M_SHAPE -> 0.98f
            BurdenShapeMode.FLAT -> 1.04f
            BurdenShapeMode.W_SHAPE -> 1.12f
        }

        val tuyereRestrictionFactor = (1f + closedFraction * 0.42f + tuyereAsymmetryIndex * 0.24f)

        // Region A: Upper/Middle Stack (Alternating Ferrous + Coke Layers -> K_stack series)
        val stackHeightM = (czTop - STOCKLINE_HEIGHT_M).coerceIn(8.0f, 18.0f)
        val stackAreaM2 = PI.toFloat() * stackMeanRadiusM * stackMeanRadiusM
        val stackGasNm3Sec = if (activeTuyeres == 0) 0f else topGasFlow / 60f
        val uStackActual = if (activeTuyeres == 0) 0f else {
            (stackGasNm3Sec * (stackMeanTempK / 273.15f) * (101.325f / stackAbsPKPa)) / stackAreaM2
        }
        val brinkmanWallShearFactor = (1f + (2f * brinkmanWallBoundaryLayerM) / stackMeanRadiusM).coerceIn(1.02f, 1.35f)
        val stackGradPaPerM = if (activeTuyeres == 0) 0f else {
            (stackMuGas / kStackSeries) * uStackActual +
                (stackRhoGas * cfStackMean / kotlin.math.sqrt(kStackSeries)) * uStackActual * uStackActual
        }
        val targetUpperStackDeltaPKPa = if (activeTuyeres == 0) {
            0f
        } else {
            ((stackGradPaPerM * stackHeightM * brinkmanWallShearFactor * burdenShapeResistanceFactor) / 1000f)
                .coerceIn(5f, 220f)
        }

        // Region B: Lower Zone (Cohesive Zone Coke Slits + Bosh/Deadman Coke-Only Solid)
        val lowerMeanTempK = (((1250f + raftC) * 0.5f) + 273.15f).coerceIn(1350f, 2500f)
        val lowerAbsPKPa = (inputs.topPressureKPa + 101.325f + previous.totalPressureDropKPa * 0.72f)
            .coerceAtLeast(170f)
        val lowerMuGas = 1.72e-5f * (lowerMeanTempK / 273.15f).pow(0.68f)
        val lowerRhoGas = (lowerAbsPKPa * 1000f * 0.0292f) / (8.314f * lowerMeanTempK)
        val lowerAreaM2 = PI.toFloat() * 5.75f * 5.75f
        val uLowerActual = if (activeTuyeres == 0) 0f else {
            (stackGasNm3Sec * (lowerMeanTempK / 273.15f) * (101.325f / lowerAbsPKPa)) / lowerAreaM2
        }

        val cfCz = (1.75f / kotlin.math.sqrt(150f)) / cohesiveZoneVoidage.pow(1.5f)
        val czTortuosity = 2.45f
        val czGradPaPerM = if (activeTuyeres == 0) 0f else {
            ((lowerMuGas / kCohesiveCoke) * uLowerActual +
                (lowerRhoGas * cfCz / kotlin.math.sqrt(kCohesiveCoke)) * uLowerActual * uLowerActual) * czTortuosity
        }
        val dmHeightM = (TUYERE_ELEVATION_M - czBottom).coerceIn(1.5f, 7.5f)
        val cfDm = (1.75f / kotlin.math.sqrt(150f)) / deadmanVoidage.pow(1.5f)
        val dmGradPaPerM = if (activeTuyeres == 0) 0f else {
            ((lowerMuGas / kLowerCoke) * uLowerActual +
                (lowerRhoGas * cfDm / kotlin.math.sqrt(kLowerCoke)) * uLowerActual * uLowerActual) * 1.55f
        }
        val targetLowerZoneDeltaPKPa = if (activeTuyeres == 0) {
            0f
        } else {
            (((czGradPaPerM * czThicknessM + dmGradPaPerM * dmHeightM) *
                lowerShapeRootFactor * tuyereRestrictionFactor) / 1000f)
                .coerceIn(8f, 280f)
        }

        val upperStackDeltaPKPa = lerp(previous.upperStackDeltaPKPa, targetUpperStackDeltaPKPa, alphaFast)
        val lowerZoneDeltaPKPa = lerp(previous.lowerZoneDeltaPKPa, targetLowerZoneDeltaPKPa, alphaFast)
        val deltaPKPa = (upperStackDeltaPKPa + lowerZoneDeltaPKPa).coerceIn(0f, 450f)
        val blastPressureKPa = inputs.topPressureKPa + deltaPKPa

        // Relative Ergun ratios kept for axial pressure distribution weights
        val stackRefK = 4.1e-7f
        val czRefK = 2.5e-7f
        val dmRefK = 5.5e-7f
        val burdenErgRatio = (stackRefK / kStackSeries).coerceIn(0.45f, 3.4f)
        val czErgRatio = (czRefK / kCohesiveCoke).coerceIn(0.45f, 3.6f)
        val dmErgRatio = (dmRefK / kLowerCoke).coerceIn(0.50f, 3.0f)

        // Tuyere jet velocity (actual volumetric flow / active tuyere area) & raceway penetration into deadman
        val actualBlastM3PerSec = (effectiveBlastFlowNm3Min / 60f) *
            ((inputs.blastTempC + 273.15f) / 273.15f) *
            (101.325f / (blastPressureKPa + 101.325f))
        val racewayVelocityMs = if (totalTuyereAreaM2 <= 0.0001f) {
            0f
        } else {
            (actualBlastM3PerSec / totalTuyereAreaM2).coerceIn(40f, 520f)
        }
        val racewayPenetrationM = if (activeTuyeres == 0) {
            0f
        } else {
            (0.65f + 0.78f * (racewayVelocityMs / 214f).pow(0.75f) * (deadmanVoidage / 0.395f))
                .coerceIn(0.35f, 2.85f)
        }
        val permeabilityIndex = if (activeTuyeres == 0) 0f else (effectiveBlastFlowNm3Min / deltaPKPa.coerceAtLeast(25f)).coerceIn(8f, 80f)

        // 11. Build 24-node Axial Profile (Temperature, Pressure, Velocity, Gas %, Solid %)
        val axialNodes = ArrayList<AxialNode>(NODE_COUNT)
        var cumulativeDeltaP = 0f
        val rawWeights = FloatArray(NODE_COUNT)
        for (i in 0 until NODE_COUNT) {
            val h = (i.toFloat() / (NODE_COUNT - 1)) * TOTAL_HEIGHT_M
            val z = zoneForHeight(h, czTop, czBottom)
            rawWeights[i] = when (z) {
                ThermalZoneId.THROAT -> 0.35f * burdenErgRatio
                ThermalZoneId.UPPER_STACK -> 0.65f * burdenErgRatio
                ThermalZoneId.THERMAL_RESERVE -> 0.85f * burdenErgRatio
                ThermalZoneId.COHESIVE_ZONE -> 2.75f * czErgRatio
                ThermalZoneId.DRIPPING_RACEWAY -> 1.25f * dmErgRatio
                ThermalZoneId.HEARTH -> 0.15f * dmErgRatio
            }
        }
        val totalWeight = rawWeights.sum().coerceAtLeast(1f)

        var velocitySumShaft = 0f
        var shaftNodeCount = 0

        for (i in 0 until NODE_COUNT) {
            val frac = i.toFloat() / (NODE_COUNT - 1)
            val h = frac * TOTAL_HEIGHT_M
            val r = furnaceRadiusAt(h)
            val area = (PI * r * r).toFloat()
            val zone = zoneForHeight(h, czTop, czBottom)

            // Pressure at elevation h (accumulating downward from topPressure)
            val localP = inputs.topPressureKPa + cumulativeDeltaP
            cumulativeDeltaP += deltaPKPa * (rawWeights[i] / totalWeight)

            // Axial temperature profile (Core vs Mid vs Wall, shifted by central vs peripheral gas flow)
            val peripheralHeatBias = ((1.15f - centralGasFlowIndex) * 95f).coerceIn(-65f, 125f)
            val coreTemp = computeCoreTempAt(h, topGasTempC, czTop, czBottom, raftC, hmTempC) +
                ((centralGasFlowIndex - 1.15f) * 55f).coerceIn(-45f, 75f)
            val wallCoolingDrop = when (zone) {
                ThermalZoneId.THROAT -> 22f - peripheralHeatBias * 0.15f
                ThermalZoneId.UPPER_STACK -> 140f - peripheralHeatBias * 0.65f
                ThermalZoneId.THERMAL_RESERVE -> 210f - peripheralHeatBias * 0.85f
                ThermalZoneId.COHESIVE_ZONE -> 310f - peripheralHeatBias
                ThermalZoneId.DRIPPING_RACEWAY -> 420f - peripheralHeatBias * 0.5f
                ThermalZoneId.HEARTH -> 130f
            }.coerceAtLeast(18f)
            val midTemp = (coreTemp - wallCoolingDrop * 0.42f).coerceAtLeast(topGasTempC * 0.9f)
            val wallTemp = (coreTemp - wallCoolingDrop).coerceAtLeast(110f)

            // Superficial upward gas velocity in shaft & bosh (m/s)
            val gasNm3Sec = (topGasFlow / 60f) * (0.94f + 0.06f * (1f - frac))
            val tempK = (midTemp + 273.15f)
            val absPKPa = (localP + 101.325f)
            val superficialV = if (zone == ThermalZoneId.HEARTH || activeTuyeres == 0) {
                0.10f
            } else {
                val actualM3Sec = gasNm3Sec * (tempK / 273.15f) * (101.325f / absPKPa)
                // Divide by calculated zone voidage (burden, cohesive zone, or deadman/bosh)
                val voidage = when (zone) {
                    ThermalZoneId.COHESIVE_ZONE -> cohesiveZoneVoidage
                    ThermalZoneId.DRIPPING_RACEWAY -> deadmanVoidage
                    else -> burdenVoidage
                }
                (actualM3Sec / (area * voidage)).coerceIn(0.4f, 14.5f)
            }

            if (zone == ThermalZoneId.UPPER_STACK || zone == ThermalZoneId.THERMAL_RESERVE) {
                velocitySumShaft += superficialV
                shaftNodeCount++
            }

            val radialTilt = when (zone) {
                ThermalZoneId.DRIPPING_RACEWAY -> 0.55f // inward jetting from tuyeres
                ThermalZoneId.COHESIVE_ZONE -> -0.45f   // outward/slit deflection around inverted-V
                ThermalZoneId.UPPER_STACK -> 0.12f
                else -> 0.0f
            }

            // Gas species profile along height (frac=0 top -> frac=1 hearth/raceway)
            val nodeGas = if (h > TUYERE_ELEVATION_M) {
                racewayGas
            } else {
                val s = (h / TUYERE_ELEVATION_M).coerceIn(0f, 1f)
                val co = lerp(topGas.coPct, racewayGas.coPct, s.pow(1.25f))
                val co2 = lerp(topGas.co2Pct, racewayGas.co2Pct, s.pow(1.1f))
                val h2 = lerp(topGas.h2Pct, racewayGas.h2Pct, s)
                val h2o = lerp(topGas.h2oPct, racewayGas.h2oPct, s)
                val n2 = (100f - co - co2 - h2 - h2o).coerceAtLeast(35f)
                GasComposition(co, co2, h2, n2, h2o)
            }

            // Solid burden reduction profile
            val solid = computeSolidAt(h, czTop, czBottom)

            axialNodes.add(
                AxialNode(
                    index = i,
                    heightM = h,
                    radiusM = r,
                    zoneId = zone,
                    coreTempC = coreTemp,
                    midTempC = midTemp,
                    wallTempC = wallTemp,
                    pressureKPa = localP,
                    gasVelocityMs = superficialV,
                    radialTilt = radialTilt,
                    gasComposition = nodeGas,
                    solidComposition = solid
                )
            )
        }

        val shaftVelocityMs = if (shaftNodeCount > 0) velocitySumShaft / shaftNodeCount else 2.8f

        // 12. Zone Summaries
        val zoneSummaries = ThermalZoneId.entries.map { zId ->
            val nodes = axialNodes.filter { it.zoneId == zId }
            val avgT = if (nodes.isNotEmpty()) nodes.map { it.midTempC }.average().toFloat() else hmTempC
            val peakT = if (nodes.isNotEmpty()) nodes.maxOf { it.coreTempC } else hmTempC
            val avgP = if (nodes.isNotEmpty()) nodes.map { it.pressureKPa }.average().toFloat() else blastPressureKPa
            val avgV = if (zId == ThermalZoneId.DRIPPING_RACEWAY) {
                racewayVelocityMs * 0.18f // mean local jet/bosh speed
            } else if (nodes.isNotEmpty()) {
                nodes.map { it.gasVelocityMs }.average().toFloat()
            } else 0.1f

            val (domGas, keyRxn) = when (zId) {
                ThermalZoneId.THROAT -> "N₂ ${topGas.n2Pct.toInt()}% • CO ${topGas.coPct.toInt()}% • CO₂ ${topGas.co2Pct.toInt()}%" to "H₂O(l) → H₂O(g) + Preheating"
                ThermalZoneId.UPPER_STACK -> "CO / CO₂ Indirect Reduction" to "3Fe₂O₃ + CO → 2Fe₃O₄ + CO₂"
                ThermalZoneId.THERMAL_RESERVE -> "CO-CO₂-FeO Equilibrium" to "Fe₃O₄ + CO → 3FeO + CO₂"
                ThermalZoneId.COHESIVE_ZONE -> "CO + H₂ + Coke Slit Flow" to "FeO + C → Fe + CO (Direct)"
                ThermalZoneId.DRIPPING_RACEWAY -> "CO ${racewayGas.coPct.toInt()}% • N₂ ${racewayGas.n2Pct.toInt()}%" to "2C + O₂ → 2CO (Combustion)"
                ThermalZoneId.HEARTH -> "Molten Fe ${hotMetalComp.fePct.toInt()}% • Slag" to "SiO₂ + 2C → [Si] + 2CO"
            }

            ThermalZoneSummary(
                id = zId,
                avgTempC = avgT,
                peakTempC = peakT,
                avgPressureKPa = avgP,
                avgGasVelocityMs = avgV,
                dominantGasSpecies = domGas,
                keyReaction = keyRxn
            )
        }

        // 13. Chemical Reactions & Live Rates
        val ironMolPerHr = (hmTph * 1000f * (hmFe / 100f)) / 55.845f // kmol Fe / h
        val directRedFrac = (0.28f + (50f - etaCo) * 0.008f).coerceIn(0.18f, 0.45f)
        val indirectRedFrac = 1.0f - directRedFrac
        val h2Share = (racewayH2 / (racewayCo + racewayH2)).coerceIn(0.05f, 0.28f)

        val reactions = listOf(
            ChemicalReactionState(
                name = "Hematite Reduction",
                equation = "3Fe₂O₃ + CO → 2Fe₃O₄ + CO₂",
                zone = ThermalZoneId.UPPER_STACK,
                enthalpyKjPerMol = -48.5f,
                rateKmolPerHr = ironMolPerHr * 0.167f * indirectRedFrac,
                progressFraction = (0.86f + (etaCo - 45f) * 0.01f).coerceIn(0.65f, 0.99f)
            ),
            ChemicalReactionState(
                name = "Magnetite Reduction",
                equation = "Fe₃O₄ + CO → 3FeO + CO₂",
                zone = ThermalZoneId.UPPER_STACK,
                enthalpyKjPerMol = +36.2f,
                rateKmolPerHr = ironMolPerHr * 0.333f * indirectRedFrac,
                progressFraction = (0.80f + (etaCo - 45f) * 0.012f).coerceIn(0.60f, 0.97f)
            ),
            ChemicalReactionState(
                name = "Wüstite Indirect Reduction",
                equation = "FeO + CO → Fe + CO₂",
                zone = ThermalZoneId.THERMAL_RESERVE,
                enthalpyKjPerMol = -16.1f,
                rateKmolPerHr = ironMolPerHr * indirectRedFrac * (1f - h2Share),
                progressFraction = (etaCo / 62f).coerceIn(0.45f, 0.95f)
            ),
            ChemicalReactionState(
                name = "Hydrogen Reduction",
                equation = "FeO + H₂ → Fe + H₂O",
                zone = ThermalZoneId.THERMAL_RESERVE,
                enthalpyKjPerMol = +25.1f,
                rateKmolPerHr = ironMolPerHr * indirectRedFrac * h2Share,
                progressFraction = (0.35f + racewayH2 * 0.045f).coerceIn(0.25f, 0.92f)
            ),
            ChemicalReactionState(
                name = "Boudouard (Solution Loss)",
                equation = "C + CO₂ ⇌ 2CO",
                zone = ThermalZoneId.COHESIVE_ZONE,
                enthalpyKjPerMol = +172.5f,
                rateKmolPerHr = ironMolPerHr * directRedFrac * 0.72f,
                progressFraction = (0.45f + (raftC - 2000f) * 0.0008f).coerceIn(0.30f, 0.92f)
            ),
            ChemicalReactionState(
                name = "Direct Smelting Reduction",
                equation = "FeO + C → Fe + CO",
                zone = ThermalZoneId.COHESIVE_ZONE,
                enthalpyKjPerMol = +156.4f,
                rateKmolPerHr = ironMolPerHr * directRedFrac,
                progressFraction = (0.68f + (hmTempC - 1480f) * 0.003f).coerceIn(0.45f, 0.96f)
            ),
            ChemicalReactionState(
                name = "Raceway Coke/PCI Combustion",
                equation = "2C + O₂ → 2CO",
                zone = ThermalZoneId.DRIPPING_RACEWAY,
                enthalpyKjPerMol = -221.0f,
                rateKmolPerHr = (dryO2RateNm3Min * 60f / 22.414f) * 2f,
                progressFraction = (0.94f + inputs.oxygenEnrichmentPct * 0.005f).coerceIn(0.85f, 0.99f)
            ),
            ChemicalReactionState(
                name = "Hearth Silica & Desulfurization",
                equation = "SiO₂ + 2C → [Si] + 2CO  |  CaO + FeS + C → CaS + Fe + CO",
                zone = ThermalZoneId.HEARTH,
                enthalpyKjPerMol = +689.0f,
                rateKmolPerHr = (hmTph * 1000f * (hmSi / 100f)) / 28.085f,
                progressFraction = ((hmTempC - 1380f) / 210f).coerceIn(0.25f, 0.95f)
            )
        )

        // 14. Operational Status & Diagnostics
        val status = when {
            activeTuyeres == 0 -> FurnaceStatus(
                level = FurnaceAlertLevel.CRITICAL,
                headline = "All 26 Tuyeres Plugged",
                detail = "Zero active tuyeres — open tuyeres in Top-Down view to restore blast."
            )
            deltaPKPa >= 195f -> FurnaceStatus(
                level = FurnaceAlertLevel.CRITICAL,
                headline = "Hanging / Channeling Risk",
                detail = "ΔP (${deltaPKPa.toInt()} kPa) exceeds safe permeability limit. Check voidage or blast."
            )
            tuyereAsymmetryIndex >= 0.35f -> FurnaceStatus(
                level = FurnaceAlertLevel.CAUTION,
                headline = "Asymmetric Raceway ($activeTuyeres/26)",
                detail = "Uneven tuyere distribution skews deadman gas flow and lowers ηCO."
            )
            raftC < 1920f || hmTempC < 1445f -> FurnaceStatus(
                level = FurnaceAlertLevel.CRITICAL,
                headline = "Hearth Thermal Chill",
                detail = "Low RAFT (${raftC.toInt()}°C) cooling hearth metal. Increase blast temp or O₂ enrichment."
            )
            raftC > 2360f -> FurnaceStatus(
                level = FurnaceAlertLevel.CAUTION,
                headline = "High Raceway Heat",
                detail = "RAFT (${raftC.toInt()}°C) accelerates bosh wall wear. Increase PCI or moisture."
            )
            deltaPKPa >= 170f -> FurnaceStatus(
                level = FurnaceAlertLevel.CAUTION,
                headline = "Elevated ΔP",
                detail = "Burden resistance rising (${deltaPKPa.toInt()} kPa). Monitor cohesive zone voidage."
            )
            else -> FurnaceStatus(
                level = FurnaceAlertLevel.OPTIMAL,
                headline = "Steady Operation ($activeTuyeres/26 Tuyeres)",
                detail = "Permeability, gas utilization (${String.format("%.1f", etaCo)}%), and hearth heat balanced."
            )
        }

        val co2Intensity = ((effectiveCarbonKgPerTHM - hmC * 10f) * (44.01f / 12.011f))
            .coerceIn(600f, 2800f)

        val burdenDescentRateMPerHr = (hmTph / 38.5f).coerceIn(0f, 11.5f)
        val workingVol = workingVolumeM3()

        return SimulationSnapshot(
            simTimeMin = if (isInitial) 0f else previous.simTimeMin + dtSec * 0.5f,
            furnaceWorkingVolumeM3 = workingVol,
            activeTuyereCount = activeTuyeres,
            totalTuyereAreaM2 = totalTuyereAreaM2,
            tuyereAsymmetryIndex = tuyereAsymmetryIndex,
            racewayPenetrationM = racewayPenetrationM,
            burdenVoidage = burdenVoidage,
            cohesiveZoneVoidage = cohesiveZoneVoidage,
            deadmanVoidage = deadmanVoidage,
            ferrousAvgDiameterMm = ferrousDiamMm,
            cokeAvgDiameterMm = cokeDiamMm,
            stackFerrousPermeabilityE6 = kFerrous * 1_000_000f,
            stackCokePermeabilityE6 = kCoke * 1_000_000f,
            stackSeriesPermeabilityE6 = kStackSeries * 1_000_000f,
            cohesiveZoneCokePermeabilityE6 = kCohesiveCoke * 1_000_000f,
            lowerZoneCokePermeabilityE6 = kLowerCoke * 1_000_000f,
            upperStackDeltaPKPa = upperStackDeltaPKPa,
            lowerZoneDeltaPKPa = lowerZoneDeltaPKPa,
            brinkmanDarcyNumberE6 = brinkmanDarcyNumberE6,
            brinkmanWallBoundaryLayerM = brinkmanWallBoundaryLayerM,
            hotMetalProductionTph = hmTph,
            hotMetalDailyTpd = hmTph * 24f,
            slagRateKgPerTHM = slagRate,
            slagProductionTph = (hmTph * slagRate) / 1000f,
            topGasFlowNm3Min = topGasFlow,
            topGasTempC = topGasTempC,
            gasUtilizationEtaCo = etaCo,
            racewayAdiabaticFlameTempC = raftC,
            hotMetalTempC = hmTempC,
            totalPressureDropKPa = deltaPKPa,
            blastPressureKPa = blastPressureKPa,
            racewayGasVelocityMs = racewayVelocityMs,
            shaftGasVelocityMs = shaftVelocityMs,
            permeabilityIndex = permeabilityIndex,
            cohesiveZoneTopM = czTop,
            cohesiveZoneBottomM = czBottom,
            burdenShapeMode = inputs.burdenShapeMode,
            cohesiveZoneShape = czShape,
            centralGasFlowIndex = centralGasFlowIndex,
            cohesiveZoneApexHeightM = czApexHeightM,
            cohesiveZoneRootHeightM = czRootHeightM,
            burdenDescentRateMPerHr = burdenDescentRateMPerHr,
            radialBurdenProfile = radialBurdenProfile,
            fuelRateKgPerTHM = fuelRate,
            co2IntensityKgPerTHM = co2Intensity,
            status = status,
            topGasComp = topGas,
            racewayGasComp = racewayGas,
            oreComp = oreComp,
            cokeComp = cokeComp,
            slagComp = slagComp,
            hotMetalComp = hotMetalComp,
            axialProfile = axialNodes,
            zones = zoneSummaries,
            reactions = reactions
        )
    }

    /**
     * 1D Axisymmetric Darcy-Brinkman-Forchheimer Solver across radial burden rings (r = 0..R):
     *   -dP/dz = (mu_g / K(r)) * u(r) + (rho_g * C_F(r) / sqrt(K(r))) * u(r)^2
     *            - mu_eff * (1/r) * d/dr(r * du/dr)
     * where K(r) combines separate K_ferrous & K_coke alternating layers in series per local O/C(r).
     */
    private fun computeBrinkmanRadialProfile(
        inputs: BlastFurnaceInputs,
        effectiveOreToCoke: Float,
        baseBurdenVoidage: Float,
        kFerrous: Float,
        kCoke: Float,
        kMix: Float,
        deltaMix: Float,
        blendedBulkDensity: Float,
        cokeBulkDensity: Float,
        muGas: Float,
        rhoGas: Float,
        muEff: Float,
        u0: Float,
        stackRadiusM: Float,
        deltaBM: Float,
        meanTopTempC: Float
    ): List<RadialBurdenNode> {
        val bins = 13
        val chuteShift = ((inputs.chuteTiltAngleDeg - 38f) / 14f).coerceIn(-1f, 1f)
        val centerCokeFactor = (inputs.centerCokeRatioPct / 35f).coerceIn(0f, 1f)

        val rawOreCoke = FloatArray(bins)
        val stockline = FloatArray(bins)

        for (i in 0 until bins) {
            val r = i.toFloat() / (bins - 1) // 0.0 center .. 1.0 wall
            // Stockline physical depression/mound shape (positive = valley, negative = ridge)
            val sOffset = when (inputs.burdenShapeMode) {
                BurdenShapeMode.V_SHAPE -> {
                    1.25f * (1f - r).pow(1.4f) - 0.35f * r + chuteShift * 0.18f * (r - 0.5f)
                }
                BurdenShapeMode.V_COKE_ENCLOSED -> {
                    // Flat central coke terrace (r <= 0.20) + sloped V rising toward coke shoulder at wall
                    val rSlope = ((r - 0.18f) / 0.82f).coerceIn(0f, 1f)
                    1.18f * (1f - rSlope).pow(1.20f) - 0.32f * rSlope + chuteShift * 0.14f * (r - 0.5f)
                }
                BurdenShapeMode.M_SHAPE -> {
                    val ridge = -0.62f * exp(-((r - (0.54f + chuteShift * 0.12f)) / 0.22f).pow(2))
                    0.55f * (1f - r).pow(2) + ridge + 0.32f * r.pow(2)
                }
                BurdenShapeMode.FLAT -> {
                    0.08f * (1f - r) - 0.05f * r + chuteShift * 0.12f * (r - 0.5f)
                }
                BurdenShapeMode.W_SHAPE -> {
                    val centerMound = -0.85f * exp(-(r / 0.28f).pow(2))
                    val midValley = 0.72f * exp(-((r - (0.62f + chuteShift * 0.08f)) / 0.24f).pow(2))
                    centerMound + midValley - 0.25f * r.pow(3)
                }
            }
            stockline[i] = sOffset

            // Ore-to-coke radial distribution O/C(r)
            val oreFocusR = (0.68f + chuteShift * 0.16f).coerceIn(0.35f, 0.92f)
            val rawOC = when (inputs.burdenShapeMode) {
                BurdenShapeMode.V_SHAPE -> {
                    0.35f + 1.15f * r.pow(1.25f) + 0.28f * exp(-((r - oreFocusR) / 0.25f).pow(2))
                }
                BurdenShapeMode.V_COKE_ENCLOSED -> {
                    // Center coke column (r < 0.22) + wall coke layer (r > 0.88) enclosing ferrous lens in 0.22..0.88
                    val centerGate = 1f - exp(-((r / 0.25f).pow(2.6f)))
                    val wallGate = 1f - 0.90f * exp(-(((1f - r) / 0.11f).pow(2.4f)))
                    val lensPeak = 1.48f * exp(-(((r - (0.58f + chuteShift * 0.10f)) / 0.27f).pow(2)))
                    0.09f + (0.45f + lensPeak) * centerGate * wallGate
                }
                BurdenShapeMode.M_SHAPE -> {
                    0.55f + 0.95f * exp(-((r - oreFocusR) / 0.28f).pow(2)) + 0.25f * r
                }
                BurdenShapeMode.FLAT -> {
                    0.96f + 0.12f * r + chuteShift * 0.15f * (r - 0.5f)
                }
                BurdenShapeMode.W_SHAPE -> {
                    1.38f * exp(-(r / 0.36f).pow(2)) + 0.55f + 0.45f * (1f - r)
                }
            }
            // Center coke chimney suppresses O/C near center r < 0.32
            val centerSuppress = 1.0f - centerCokeFactor * 0.72f * exp(-(r / 0.24f).pow(2))
            rawOreCoke[i] = (rawOC * centerSuppress).coerceAtLeast(
                if (inputs.burdenShapeMode == BurdenShapeMode.V_COKE_ENCLOSED) 0.06f else 0.18f
            )
        }

        // Normalize area-weighted average to match effectiveOreToCoke
        var weightedSum = 0f
        var weightTotal = 0f
        for (i in 0 until bins) {
            val r = i.toFloat() / (bins - 1)
            val ringWeight = r.coerceAtLeast(0.08f)
            weightedSum += rawOreCoke[i] * ringWeight
            weightTotal += ringWeight
        }
        val scaleOC = effectiveOreToCoke / (weightedSum / weightTotal).coerceAtLeast(0.1f)

        val localOC = FloatArray(bins)
        val localVoidage = FloatArray(bins)
        val localK = FloatArray(bins)
        val localCf = FloatArray(bins)
        val u = FloatArray(bins)

        for (i in 0 until bins) {
            val r = i.toFloat() / (bins - 1)
            val minOcFloor = if (inputs.burdenShapeMode == BurdenShapeMode.V_COKE_ENCLOSED) 0.08f else 0.45f
            val oc = (rawOreCoke[i] * scaleOC).coerceIn(minOcFloor, 7.5f)
            localOC[i] = oc

            // Local alternating ferrous vs coke volume fraction
            val ratioFC = (oc / blendedBulkDensity) / (1f / cokeBulkDensity)
            val fFerrous = (ratioFC / (1f + ratioFC)).coerceIn(0.06f, 0.88f)
            val fCoke = 1f - fFerrous

            // Packed-bed near-wall channeling voidage bump (within ~1.5 particle diameters of stave)
            val wallVoidBump = 0.032f * exp(-((1f - r) / 0.08f).pow(2))
            val eps = (baseBurdenVoidage + (effectiveOreToCoke - oc) * 0.028f + wallVoidBump)
                .coerceIn(0.20f, 0.66f)
            localVoidage[i] = eps

            // Series permeability at radius r from separate K_ferrous and K_coke
            val mixShare = min(deltaMix, min(fFerrous, fCoke) * 0.9f)
            val invK = ((fFerrous - 0.5f * mixShare).coerceAtLeast(0.03f) / kFerrous) +
                ((fCoke - 0.5f * mixShare).coerceAtLeast(0.03f) / kCoke) +
                (mixShare / kMix)
            val wallBoost = 1f + wallVoidBump * 4.5f
            localK[i] = (wallBoost / invK.coerceAtLeast(1f)).coerceAtLeast(1e-9f)
            localCf[i] = (1.75f / kotlin.math.sqrt(150f)) / eps.pow(1.5f)
            u[i] = u0
        }

        // Solve 1D axisymmetric Darcy-Brinkman-Forchheimer via Gauss-Seidel relaxation
        val dr = stackRadiusM / (bins - 1)
        val drSq = dr * dr
        val meanK = localK.average().toFloat().coerceAtLeast(1e-8f)
        val drivingGradP = ((muGas / meanK) * u0 + (rhoGas * 0.48f / kotlin.math.sqrt(meanK)) * u0 * u0)
            .coerceAtLeast(50f)
        val wallSlipFactor = (0.38f + 0.34f * (deltaBM / 0.45f)).coerceIn(0.32f, 0.72f)

        repeat(18) {
            val drag0 = (muGas / localK[0]) + (rhoGas * localCf[0] / kotlin.math.sqrt(localK[0])) * u[0]
            val c0 = 4f * muEff / drSq
            u[0] = ((drivingGradP + c0 * u[1]) / (drag0 + c0)).coerceAtLeast(0.05f)

            for (i in 1 until bins - 1) {
                val rCoord = i * dr
                val rPlus = (i + 0.5f) * dr
                val rMinus = (i - 0.5f) * dr
                val aPlus = (muEff * rPlus) / (rCoord * drSq)
                val aMinus = (muEff * rMinus) / (rCoord * drSq)
                val drag = (muGas / localK[i]) + (rhoGas * localCf[i] / kotlin.math.sqrt(localK[i])) * u[i]
                u[i] = ((drivingGradP + aPlus * u[i + 1] + aMinus * u[i - 1]) / (drag + aPlus + aMinus))
                    .coerceAtLeast(0.05f)
            }

            // Brinkman wall boundary shear layer damping at r = R
            val dragWall = (muGas / localK[bins - 1]) +
                (rhoGas * localCf[bins - 1] / kotlin.math.sqrt(localK[bins - 1])) * u[bins - 1]
            val cWall = muEff / drSq
            val uFreeWall = ((drivingGradP + cWall * u[bins - 2]) / (dragWall + cWall)).coerceAtLeast(0.05f)
            u[bins - 1] = (uFreeWall * wallSlipFactor + u[bins - 2] * 0.35f) * 0.75f
        }

        var uWeighted = 0f
        var areaWeight = 0f
        for (i in 0 until bins) {
            val r = i.toFloat() / (bins - 1)
            val w = r.coerceAtLeast(0.08f)
            uWeighted += u[i] * w
            areaWeight += w
        }
        val meanU = (uWeighted / areaWeight).coerceAtLeast(0.01f)

        val nodes = ArrayList<RadialBurdenNode>(bins)
        val ferrousBatchScale = (inputs.ferrousBatchTons / 35.7f).coerceIn(0.35f, 2.6f)
        val cokeBatchScale = (inputs.cokeBatchTons / 9.3f).coerceIn(0.35f, 2.6f)
        for (i in 0 until bins) {
            val r = i.toFloat() / (bins - 1)
            val oc = localOC[i]
            val voidage = localVoidage[i]
            val gasRatio = (u[i] / meanU).coerceIn(0.35f, 2.55f)
            val cokeThick = (
                500f * cokeBatchScale *
                    (effectiveOreToCoke.coerceAtLeast(0.5f) / oc.coerceAtLeast(0.18f)).pow(0.28f)
                ).coerceIn(180f, 1500f)
            val oreThick = if (inputs.burdenShapeMode == BurdenShapeMode.V_COKE_ENCLOSED) {
                val centerTaper = (1f - exp(-((r / 0.22f).pow(3.2f))))
                val wallTaper = (1f - 0.94f * exp(-(((1f - r) / 0.10f).pow(3.2f))))
                (520f * ferrousBatchScale * (oc / effectiveOreToCoke.coerceAtLeast(0.5f)).pow(0.70f) *
                    centerTaper * wallTaper).coerceIn(15f, 1400f)
            } else {
                (520f * ferrousBatchScale * (oc / effectiveOreToCoke.coerceAtLeast(0.5f)).pow(0.75f))
                    .coerceIn(120f, 1400f)
            }
            val radialTopTemp = (meanTopTempC * (0.62f + 0.55f * gasRatio) - r * 32f).coerceIn(85f, 640f)

            nodes.add(
                RadialBurdenNode(
                    normalizedRadius = r,
                    stocklineOffsetM = stockline[i],
                    localOreToCoke = oc,
                    oreLayerThicknessMm = oreThick,
                    cokeLayerThicknessMm = cokeThick,
                    voidage = voidage,
                    gasVelocityRatio = gasRatio,
                    topGasTempRadialC = radialTopTemp
                )
            )
        }
        return nodes
    }

    private fun computeCoreTempAt(
        h: Float,
        topTempC: Float,
        czTop: Float,
        czBottom: Float,
        raftC: Float,
        hmTempC: Float
    ): Float {
        return when {
            h < 3.0f -> lerp(topTempC, 420f, h / 3.0f)
            h < 10.5f -> lerp(420f, 920f, (h - 3.0f) / 7.5f)
            h < czTop -> lerp(920f, 1080f, (h - 10.5f) / (czTop - 10.5f).coerceAtLeast(1f))
            h <= czBottom -> lerp(1080f, 1430f, (h - czTop) / (czBottom - czTop).coerceAtLeast(1f))
            h < TUYERE_ELEVATION_M -> {
                val t = (h - czBottom) / (TUYERE_ELEVATION_M - czBottom).coerceAtLeast(1f)
                lerp(1430f, raftC, t.pow(0.85f))
            }
            else -> {
                val t = (h - TUYERE_ELEVATION_M) / (TOTAL_HEIGHT_M - TUYERE_ELEVATION_M)
                lerp(raftC, hmTempC, sin((t * PI * 0.5).toFloat()).coerceIn(0f, 1f))
            }
        }
    }

    private fun computeSolidAt(
        h: Float,
        czTop: Float,
        czBottom: Float
    ): SolidBurdenComposition {
        val fe2o3 = (64f * exp(-((h / 6.4f).pow(2)))).coerceIn(0f, 64f)
        val fe3o4 = (42f * exp(-(((h - 6.0f) / 3.8f).pow(2)))).coerceIn(0f, 45f)
        val feo = (48f * exp(-(((h - 13.5f) / 4.5f).pow(2)))).coerceIn(0f, 52f)
        val metallicFe = if (h < 9.5f) {
            (h / 9.5f) * 8f
        } else if (h <= czBottom) {
            lerp(8f, 66f, ((h - 9.5f) / (czBottom - 9.5f).coerceAtLeast(1f)))
        } else if (h < TUYERE_ELEVATION_M) {
            lerp(66f, 82f, (h - czBottom) / (TUYERE_ELEVATION_M - czBottom).coerceAtLeast(1f))
        } else {
            92f
        }
        val coke = when {
            h < czBottom -> 22f
            h < TUYERE_ELEVATION_M -> 26f
            else -> 5f // hearth coke deadman & liquid iron
        }
        val slagFlux = if (h > TUYERE_ELEVATION_M) 3f else 10f
        val sum = (fe2o3 + fe3o4 + feo + metallicFe + coke + slagFlux).coerceAtLeast(1f)
        return SolidBurdenComposition(
            fe2o3Pct = fe2o3 / sum * 100f,
            fe3o4Pct = fe3o4 / sum * 100f,
            feoPct = feo / sum * 100f,
            metallicFePct = metallicFe / sum * 100f,
            cokeCarbonPct = coke / sum * 100f,
            slagFluxPct = slagFlux / sum * 100f
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)
}
