package com.example

import com.example.simulation.BlastFurnaceInputs
import com.example.simulation.BlastFurnacePhysicsEngine
import com.example.simulation.BurdenShapeMode
import com.example.simulation.CohesiveZoneShape
import com.example.simulation.InputGasComposition
import com.example.simulation.MaterialInputs
import com.example.simulation.SimulationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlastFurnacePhysicsTest {

    @Test
    fun `gas slag hot metal ore and coke percentages sum to 100`() {
        val snap = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(),
            dtSec = 0.25f,
            isInitial = true
        )

        val topGasSum = snap.topGasComp.run { coPct + co2Pct + h2Pct + n2Pct + h2oPct }
        assertEquals(100f, topGasSum, 0.2f)

        val racewayGasSum = snap.racewayGasComp.run { coPct + co2Pct + h2Pct + n2Pct + h2oPct }
        assertEquals(100f, racewayGasSum, 0.2f)

        val slagSum = snap.slagComp.run { caoPct + sio2Pct + al2o3Pct + mgoPct + feoPct + mnoPct + sulfurPct }
        assertEquals(100f, slagSum, 0.2f)

        val hmSum = snap.hotMetalComp.run { fePct + cPct + siPct + mnPct + pPct + sPct }
        assertEquals(100f, hmSum, 0.2f)

        val oreSum = snap.oreComp.run { fe2o3Pct + fe3o4Pct + feoPct + sio2Pct + al2o3Pct + gangueCaOMgOPct + moistureLoiPct }
        assertEquals(100f, oreSum, 0.2f)

        val cokeSum = snap.cokeComp.run { fixedCarbonPct + ashSio2Al2o3Pct + volatileMatterPct + moisturePct + sulfurPct }
        assertEquals(100f, cokeSum, 0.2f)
    }

    @Test
    fun `higher blast temperature and oxygen enrichment increases RAFT and hot metal output`() {
        val base = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(),
            dtSec = 0.25f,
            isInitial = true
        )
        val boosted = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(
                blastTempC = 1280f,
                oxygenEnrichmentPct = 7.0f,
                materials = MaterialInputs(
                    inputGas = InputGasComposition().withField(o2 = 28.0f)
                )
            ),
            dtSec = 0.25f,
            isInitial = true
        )

        assertTrue(boosted.racewayAdiabaticFlameTempC > base.racewayAdiabaticFlameTempC)
        assertTrue(boosted.hotMetalProductionTph > base.hotMetalProductionTph)
        assertEquals(24, boosted.axialProfile.size)
        assertEquals(6, boosted.zones.size)
        assertEquals(8, boosted.reactions.size)
    }

    @Test
    fun `v-shape center coke promotes stronger central gas flow and lower deltaP than w-shape`() {
        val vShape = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(
                burdenShapeMode = BurdenShapeMode.V_SHAPE,
                centerCokeRatioPct = 25f
            ),
            dtSec = 0.25f,
            isInitial = true
        )
        val wShape = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(
                burdenShapeMode = BurdenShapeMode.W_SHAPE,
                centerCokeRatioPct = 4f
            ),
            dtSec = 0.25f,
            isInitial = true
        )

        assertEquals(13, vShape.radialBurdenProfile.size)
        assertTrue(vShape.centralGasFlowIndex > wShape.centralGasFlowIndex)
        assertTrue(vShape.totalPressureDropKPa < wShape.totalPressureDropKPa)
        assertEquals(CohesiveZoneShape.INVERTED_V, vShape.cohesiveZoneShape)
        assertEquals(CohesiveZoneShape.W_ARCH, wShape.cohesiveZoneShape)
    }

    @Test
    fun `mn ore fe-mn ore and 100-pct coke ash drive calculated slag basicity and outputs`() {
        val baseInputs = BlastFurnaceInputs()
        val base = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs,
            dtSec = 0.25f,
            isInitial = true
        )

        // Increase Mn Ore & Fe-Mn Ore share + increase Sinter CaO -> Mn & B2 must rise
        val highMnHighCaoMaterials = baseInputs.materials
            .withBlendShare(mnOre = 10f)
            .withBlendShare(feMnOre = 12f)
            .copy(
                sinter = baseInputs.materials.sinter.withField(cao = 18.0f),
                coke = baseInputs.materials.coke
                    .withProximate(ash = 14.0f, sulfur = 1.25f)
                    .withAshOxide(ashSiO2 = 55.0f, ashAl2O3 = 32.0f),
                inputGas = baseInputs.materials.inputGas.withField(ch4Aux = 3.0f)
            )

        val highMnModified = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs.copy(materials = highMnHighCaoMaterials),
            dtSec = 0.25f,
            isInitial = true
        )

        // Higher Mn ore & Fe-Mn ore increases hot metal Mn and slag MnO
        assertTrue(highMnModified.hotMetalComp.mnPct > base.hotMetalComp.mnPct)
        assertTrue(highMnModified.slagComp.mnoPct > base.slagComp.mnoPct)
        // Higher coke sulfur increases hot metal sulfur
        assertTrue(highMnModified.hotMetalComp.sPct > base.hotMetalComp.sPct)
        // Higher CH4 enriches H2 in raceway & top gas
        assertTrue(highMnModified.racewayGasComp.h2Pct > base.racewayGasComp.h2Pct)
        assertTrue(highMnModified.topGasComp.h2Pct > base.topGasComp.h2Pct)

        // Increasing coke ash SiO2 (with CaO unchanged) lowers calculated slag basicity B2
        val acidicCokeMaterials = baseInputs.materials.copy(
            coke = baseInputs.materials.coke
                .withProximate(ash = 18.0f)
                .withAshOxide(ashSiO2 = 68.0f, ashCaO = 1.0f)
        )
        val acidicSnap = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs.copy(materials = acidicCokeMaterials),
            dtSec = 0.25f,
            isInitial = true
        )
        assertTrue(
            "acidic B2=${acidicSnap.slagComp.basicityB2} (CaO=${acidicSnap.slagComp.caoPct}, SiO2=${acidicSnap.slagComp.sio2Pct}, Si=${acidicSnap.hotMetalComp.siPct}, T=${acidicSnap.hotMetalTempC}) vs base B2=${base.slagComp.basicityB2} (CaO=${base.slagComp.caoPct}, SiO2=${base.slagComp.sio2Pct})",
            acidicSnap.slagComp.basicityB2 < base.slagComp.basicityB2
        )

        // Direct Fe input & Other remainder invariants
        val ore = baseInputs.materials.ironOre.withField(fe = 64.0f)
        assertEquals(64.0f, ore.fePct, 0.01f)
        assertTrue(ore.otherPct > 20f)
        assertEquals(5.3f, baseInputs.materials.coke.otherAshPct, 0.1f)
    }

    @Test
    fun `furnace working volume is 2000 m3 and 26 tuyeres plus diameter affect jet velocity and deltaP`() {
        val vol = BlastFurnacePhysicsEngine.workingVolumeM3()
        assertEquals(2000f, vol, 15f)

        val base = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(),
            dtSec = 0.25f,
            isInitial = true
        )
        assertEquals(26, base.activeTuyereCount)
        assertEquals(0f, base.tuyereAsymmetryIndex, 0.01f)

        // Smaller tuyere diameter raises jet velocity & deepens raceway penetration
        val narrowTuyere = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(tuyereDiameterMm = 95f),
            dtSec = 0.25f,
            isInitial = true
        )
        assertTrue(narrowTuyere.racewayGasVelocityMs > base.racewayGasVelocityMs)
        assertTrue(narrowTuyere.totalTuyereAreaM2 < base.totalTuyereAreaM2)
        assertTrue(narrowTuyere.racewayPenetrationM > base.racewayPenetrationM)

        // Plugging one side (8 contiguous tuyeres) introduces asymmetry, lowers etaCO, and raises deltaP
        val asymmetricStates = List(26) { idx -> idx !in 0..7 }
        val asymSnap = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(tuyereStates = asymmetricStates),
            dtSec = 0.25f,
            isInitial = true
        )
        assertEquals(18, asymSnap.activeTuyereCount)
        assertTrue(asymSnap.tuyereAsymmetryIndex > 0.30f)
        assertTrue(asymSnap.gasUtilizationEtaCo < base.gasUtilizationEtaCo)
        assertTrue(asymSnap.totalPressureDropKPa > base.totalPressureDropKPa)
    }

    @Test
    fun `particle diameter and densities drive burden cohesive zone and deadman voidages`() {
        val baseInputs = BlastFurnaceInputs()
        val base = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs,
            dtSec = 0.25f,
            isInitial = true
        )

        // Finer ore & smaller, denser coke -> lower voidages in Burden, CZ, and Deadman -> higher deltaP
        val denseFineMaterials = baseInputs.materials.copy(
            ironOre = baseInputs.materials.ironOre.withPhysical(
                avgDiameterMm = 8.0f,
                bulkDensityKgM3 = 2750f
            ),
            sinter = baseInputs.materials.sinter.withPhysical(
                avgDiameterMm = 9.5f,
                bulkDensityKgM3 = 2400f
            ),
            coke = baseInputs.materials.coke.withPhysical(
                avgDiameterMm = 28.0f,
                bulkDensityKgM3 = 680f
            )
        )
        val denseFineSnap = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs.copy(materials = denseFineMaterials),
            dtSec = 0.25f,
            isInitial = true
        )

        assertTrue(denseFineSnap.burdenVoidage < base.burdenVoidage)
        assertTrue(denseFineSnap.cohesiveZoneVoidage < base.cohesiveZoneVoidage)
        assertTrue(denseFineSnap.deadmanVoidage < base.deadmanVoidage)
        assertTrue(denseFineSnap.totalPressureDropKPa > base.totalPressureDropKPa)
    }

    @Test
    fun `separate ferrous and coke sizing drives alternating stack vs coke-only lower zone and Brinkman flow`() {
        val baseInputs = BlastFurnaceInputs()
        val base = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs,
            dtSec = 0.25f,
            isInitial = true
        )

        assertTrue(base.brinkmanWallBoundaryLayerM > 0.05f)
        assertTrue(base.brinkmanDarcyNumberE6 > 0f)
        assertEquals(
            base.upperStackDeltaPKPa + base.lowerZoneDeltaPKPa,
            base.totalPressureDropKPa,
            0.2f
        )

        // 1. Reduce ONLY Ferrous average diameter: upper/middle alternating stack drops K_stack & raises ΔP_upper,
        //    while molten lower zone (coke-only solid) keeps CZ/deadman voidages & K_coke invariant.
        val fineFerrousOnly = baseInputs.materials.withFerrousAverageDiameter(9.0f)
        val fineFerrousSnap = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs.copy(materials = fineFerrousOnly),
            dtSec = 0.25f,
            isInitial = true
        )

        assertTrue(fineFerrousSnap.ferrousAvgDiameterMm < base.ferrousAvgDiameterMm)
        assertEquals(base.cokeAvgDiameterMm, fineFerrousSnap.cokeAvgDiameterMm, 0.01f)
        assertTrue(fineFerrousSnap.stackFerrousPermeabilityE6 < base.stackFerrousPermeabilityE6)
        assertTrue(fineFerrousSnap.stackSeriesPermeabilityE6 < base.stackSeriesPermeabilityE6)
        assertTrue(fineFerrousSnap.upperStackDeltaPKPa > base.upperStackDeltaPKPa)
        assertEquals(base.cohesiveZoneVoidage, fineFerrousSnap.cohesiveZoneVoidage, 0.001f)
        assertEquals(base.deadmanVoidage, fineFerrousSnap.deadmanVoidage, 0.001f)
        assertEquals(base.cohesiveZoneCokePermeabilityE6, fineFerrousSnap.cohesiveZoneCokePermeabilityE6, 0.001f)
        assertEquals(base.lowerZoneCokePermeabilityE6, fineFerrousSnap.lowerZoneCokePermeabilityE6, 0.001f)

        // 2. Reduce ONLY Coke average diameter: affects BOTH stack coke layers AND lower-zone coke-only solid!
        val fineCokeOnly = baseInputs.materials.copy(
            coke = baseInputs.materials.coke.withPhysical(avgDiameterMm = 28.0f)
        )
        val fineCokeSnap = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = baseInputs.copy(materials = fineCokeOnly),
            dtSec = 0.25f,
            isInitial = true
        )

        assertTrue(fineCokeSnap.stackCokePermeabilityE6 < base.stackCokePermeabilityE6)
        assertTrue(fineCokeSnap.stackSeriesPermeabilityE6 < base.stackSeriesPermeabilityE6)
        assertTrue(fineCokeSnap.cohesiveZoneCokePermeabilityE6 < base.cohesiveZoneCokePermeabilityE6)
        assertTrue(fineCokeSnap.lowerZoneCokePermeabilityE6 < base.lowerZoneCokePermeabilityE6)
        assertTrue(fineCokeSnap.lowerZoneDeltaPKPa > base.lowerZoneDeltaPKPa)
    }

    @Test
    fun `unlinked sliders preserve all other fields and flag errors when item or total exceeds 100 percent`() {
        val baseMats = MaterialInputs()

        // Default presets & materials must not be in >100% error state
        assertTrue(!baseMats.isBlendOver100Pct)
        assertTrue(!baseMats.ironOre.isOver100Pct)
        assertTrue(!baseMats.coke.isOver100Pct)
        assertTrue(!baseMats.pci.isOver100Pct)
        assertTrue(!baseMats.inputGas.isOver100Pct)

        // 1. Ferrous blend share is unlinked & flags total > 100%
        val customBlend = baseMats.withBlendShare(sinter = 80f)
        assertEquals(80f, customBlend.sinterSharePct, 0.01f)
        assertEquals(baseMats.oreSharePct, customBlend.oreSharePct, 0.01f)
        assertEquals(baseMats.pelletSharePct, customBlend.pelletSharePct, 0.01f)
        assertTrue(customBlend.isBlendOver100Pct)
        assertTrue(!customBlend.hasBlendItemOver100Pct)

        // 2. Single ferrous item > 100% preserves custom value, doesn't alter others, flags error
        val oreOver100Item = baseMats.ironOre.withField(fe = 105f)
        assertEquals(105f, oreOver100Item.fePct, 0.01f)
        assertEquals(baseMats.ironOre.sio2Pct, oreOver100Item.sio2Pct, 0.01f)
        assertTrue(oreOver100Item.hasItemOver100Pct)
        assertTrue(oreOver100Item.isOver100Pct)

        // 3. Coke proximate & ash are unlinked & flag > 100%
        val cokeUnlinked = baseMats.coke
            .withProximate(ash = 25f)
            .withAshOxide(ashSiO2 = 70f)
        assertEquals(baseMats.coke.fixedCarbonPct, cokeUnlinked.fixedCarbonPct, 0.01f)
        assertEquals(baseMats.coke.ashAl2O3Pct, cokeUnlinked.ashAl2O3Pct, 0.01f)
        assertTrue(cokeUnlinked.isProximateOver100Pct)
        assertTrue(cokeUnlinked.isAshOver100Pct)

        // 4. PCI proximate & ash are unlinked & flag > 100%
        val pciUnlinked = baseMats.pci
            .withProximate(fixedCarbon = 95f)
            .withAshOxide(ashAl2O3 = 60f)
        assertEquals(baseMats.pci.ashPct, pciUnlinked.ashPct, 0.01f)
        assertEquals(baseMats.pci.ashSiO2Pct, pciUnlinked.ashSiO2Pct, 0.01f)
        assertTrue(pciUnlinked.isProximateOver100Pct)
        assertTrue(pciUnlinked.isAshOver100Pct)

        // 5. Input gas is unlinked (O2 edit does not shrink N2) & flags > 100%
        val gasUnlinked = baseMats.inputGas.withField(o2 = 45f)
        assertEquals(45f, gasUnlinked.o2Pct, 0.01f)
        assertEquals(baseMats.inputGas.n2Pct, gasUnlinked.n2Pct, 0.01f)
        assertTrue(gasUnlinked.isOver100Pct)

        // 6. Physics engine remains bounded & outputs sum to 100% even with >100% user inputs
        val over100Snap = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(
                materials = customBlend.copy(
                    ironOre = oreOver100Item,
                    coke = cokeUnlinked,
                    pci = pciUnlinked,
                    inputGas = gasUnlinked
                )
            ),
            dtSec = 0.25f,
            isInitial = true
        )
        val topGasSum = over100Snap.topGasComp.run { coPct + co2Pct + h2Pct + n2Pct + h2oPct }
        val slagSum = over100Snap.slagComp.run { caoPct + sio2Pct + al2o3Pct + mgoPct + feoPct + mnoPct + sulfurPct }
        val hmSum = over100Snap.hotMetalComp.run { fePct + cPct + siPct + mnPct + pPct + sPct }
        val cokeOutSum = over100Snap.cokeComp.run { fixedCarbonPct + ashSio2Al2o3Pct + volatileMatterPct + moisturePct + sulfurPct }
        assertEquals(100f, topGasSum, 0.2f)
        assertEquals(100f, slagSum, 0.2f)
        assertEquals(100f, hmSum, 0.2f)
        assertEquals(100f, cokeOutSum, 0.2f)
    }

    @Test
    fun `v-coke-enclosed surrounds ferrous lens with coke at center and wall and separate batches scale layer thickness`() {
        val enclosed = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(burdenShapeMode = BurdenShapeMode.V_COKE_ENCLOSED),
            dtSec = 0.25f,
            isInitial = true
        )

        val radial = enclosed.radialBurdenProfile
        assertEquals(13, radial.size)
        val centerNode = radial.first()
        val midLensNode = radial[radial.size / 2]
        val wallNode = radial.last()

        // V-shape stockline: center is deeper (higher positive offset) than wall
        assertTrue(centerNode.stocklineOffsetM > wallNode.stocklineOffsetM)
        // Ferrous lens peaks in mid-annulus while both center AND wall remain coke-rich (low O/C & thin ore)
        assertTrue(midLensNode.localOreToCoke > centerNode.localOreToCoke * 2f)
        assertTrue(midLensNode.localOreToCoke > wallNode.localOreToCoke * 2f)
        assertTrue(midLensNode.oreLayerThicknessMm > centerNode.oreLayerThicknessMm * 3f)
        assertTrue(midLensNode.oreLayerThicknessMm > wallNode.oreLayerThicknessMm * 3f)
        assertEquals(CohesiveZoneShape.INVERTED_V, enclosed.cohesiveZoneShape)

        // Separate Ferrous vs Coke Charge Batches scale their own layer thicknesses
        val heavyFerrous = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(ferrousBatchTons = 60.0f, cokeBatchTons = 9.3f),
            dtSec = 0.25f,
            isInitial = true
        )
        val heavyCoke = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(ferrousBatchTons = 35.7f, cokeBatchTons = 18.0f),
            dtSec = 0.25f,
            isInitial = true
        )
        val base = BlastFurnacePhysicsEngine.step(
            previous = SimulationSnapshot(),
            inputs = BlastFurnaceInputs(),
            dtSec = 0.25f,
            isInitial = true
        )

        val midIdx = 6
        assertTrue(heavyFerrous.radialBurdenProfile[midIdx].oreLayerThicknessMm > base.radialBurdenProfile[midIdx].oreLayerThicknessMm)
        assertTrue(heavyCoke.radialBurdenProfile[midIdx].cokeLayerThicknessMm > base.radialBurdenProfile[midIdx].cokeLayerThicknessMm)
        val heavyInputs = BlastFurnaceInputs(ferrousBatchTons = 60.0f, cokeBatchTons = 9.3f)
        assertEquals(69.3f, heavyInputs.totalChargeBatchTons, 0.01f)
        assertEquals(60.0f / 9.3f, heavyInputs.batchOreToCokeRatio, 0.01f)
    }
}



