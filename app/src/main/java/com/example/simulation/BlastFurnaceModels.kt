package com.example.simulation

enum class ThermalZoneId(
    val title: String,
    val shortTitle: String,
    val elevationRangeM: String,
    val description: String
) {
    THROAT(
        title = "Throat & Top Burden",
        shortTitle = "Throat",
        elevationRangeM = "0–3 m",
        description = "Burden charging, moisture evaporation, and top gas extraction."
    ),
    UPPER_STACK(
        title = "Upper Shaft (Stack)",
        shortTitle = "Stack",
        elevationRangeM = "3–10.5 m",
        description = "Preheating of ore/coke and indirect reduction of Fe2O3 to Fe3O4 & FeO."
    ),
    THERMAL_RESERVE(
        title = "Thermal Reserve Zone",
        shortTitle = "Reserve",
        elevationRangeM = "10.5–16.5 m",
        description = "Near-isothermal ~950°C wüstite reduction & Boudouard reaction onset."
    ),
    COHESIVE_ZONE(
        title = "Cohesive Zone",
        shortTitle = "Cohesive",
        elevationRangeM = "16.5–21 m",
        description = "Softening-melting ore layers forming inverted-V gas-permeable coke slits."
    ),
    DRIPPING_RACEWAY(
        title = "Bosh & Tuyere Raceway",
        shortTitle = "Raceway",
        elevationRangeM = "21–24.5 m",
        description = "Supersonic hot blast combustion with coke & PCI forming white-hot CO/H2."
    ),
    HEARTH(
        title = "Hearth (Slag & Hot Metal)",
        shortTitle = "Hearth",
        elevationRangeM = "24.5–28 m",
        description = "Liquid iron carburization, desulfurization, and slag-metal separation."
    )
}

enum class FurnaceAlertLevel {
    OPTIMAL,
    CAUTION,
    CRITICAL
}

data class FurnaceStatus(
    val level: FurnaceAlertLevel,
    val headline: String,
    val detail: String
)

enum class BurdenShapeMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    V_SHAPE(
        label = "V-Shape (Center Coke)",
        shortLabel = "V-Shape",
        description = "Deep central coke valley; drives strong central gas flow & inverted-V cohesive zone."
    ),
    V_COKE_ENCLOSED(
        label = "V-Shape (Coke-Surrounded)",
        shortLabel = "V-Coke Wrap",
        description = "V-shaped ferrous burden lenses enclosed by coke at center, wall, above, and below."
    ),
    M_SHAPE(
        label = "M-Shape (Balanced)",
        shortLabel = "M-Shape",
        description = "Mid-annulus burden ridge; balances gas utilization ηCO and shaft permeability."
    ),
    FLAT(
        label = "Flat (Uniform)",
        shortLabel = "Flat",
        description = "Level stockline layers across radius; uniform ore/coke distribution."
    ),
    W_SHAPE(
        label = "W-Shape (Wall Flow)",
        shortLabel = "W-Shape",
        description = "Central ore mound pushes gas toward walls; widens W-shaped cohesive zone."
    )
}

enum class CohesiveZoneShape(val label: String) {
    INVERTED_V("Inverted-V Dome"),
    DOUBLE_PEAK_M("M-Arch"),
    FLAT_ARCH("Flat Arch"),
    W_ARCH("W-Shaped Root")
}

data class RadialBurdenNode(
    val normalizedRadius: Float, // 0.0 = Center, 1.0 = Wall
    val stocklineOffsetM: Float, // Positive = deeper valley, negative = raised ridge (m)
    val localOreToCoke: Float,
    val oreLayerThicknessMm: Float,
    val cokeLayerThicknessMm: Float,
    val voidage: Float,
    val gasVelocityRatio: Float, // Relative local gas velocity (1.0 = mean)
    val topGasTempRadialC: Float
)

data class FerrousMaterialComposition(
    val fePct: Float,
    val feoPct: Float,
    val sio2Pct: Float,
    val al2o3Pct: Float,
    val caoPct: Float,
    val mgoPct: Float,
    val mnoPct: Float,
    val p2o5Pct: Float,
    val moistureLoiPct: Float,
    val avgDiameterMm: Float = 18.0f,
    val particleDensityKgM3: Float = 3800f,
    val bulkDensityKgM3: Float = 2000f
) {
    val enteredSumPct: Float
        get() = fePct + sio2Pct + al2o3Pct + caoPct + mgoPct + mnoPct + p2o5Pct + moistureLoiPct

    /** Remaining % (Bound oxygen in Fe/Mn oxides & unmeasured trace elements) */
    val otherPct: Float
        get() = (100f - enteredSumPct).coerceAtLeast(0f)

    val hasItemOver100Pct: Boolean
        get() = fePct > 100.001f || feoPct > 100.001f || sio2Pct > 100.001f ||
            al2o3Pct > 100.001f || caoPct > 100.001f || mgoPct > 100.001f ||
            mnoPct > 100.001f || p2o5Pct > 100.001f || moistureLoiPct > 100.001f

    val isOver100Pct: Boolean
        get() = enteredSumPct > 100.05f || hasItemOver100Pct

    /** Packed bed void fraction ε = 1 - (ρ_bulk / ρ_particle) */
    val materialVoidage: Float
        get() = (1f - (bulkDensityKgM3 / particleDensityKgM3.coerceAtLeast(1f))).coerceIn(0.12f, 0.72f)

    val derivedFe2O3Pct: Float
        get() {
            val feFromFeO = feoPct * 0.7773f
            val feInFe2O3 = (fePct - feFromFeO).coerceAtLeast(0f)
            return feInFe2O3 / 0.6994f
        }

    fun withPhysical(
        avgDiameterMm: Float? = null,
        particleDensityKgM3: Float? = null,
        bulkDensityKgM3: Float? = null
    ): FerrousMaterialComposition {
        val nextDiam = (avgDiameterMm ?: this.avgDiameterMm).coerceIn(1.5f, 90f)
        val nextParticle = (particleDensityKgM3 ?: this.particleDensityKgM3).coerceIn(1200f, 5600f)
        val rawBulk = (bulkDensityKgM3 ?: this.bulkDensityKgM3).coerceIn(500f, 3800f)
        val nextBulk = rawBulk.coerceAtMost(nextParticle * 0.88f)
        return copy(
            avgDiameterMm = nextDiam,
            particleDensityKgM3 = nextParticle,
            bulkDensityKgM3 = nextBulk
        )
    }

    /** Unlinked update: changes only the specified field(s) without modifying any other parameter. */
    fun withField(
        fe: Float? = null,
        feo: Float? = null,
        sio2: Float? = null,
        al2o3: Float? = null,
        cao: Float? = null,
        mgo: Float? = null,
        mno: Float? = null,
        p2o5: Float? = null,
        moistureLoi: Float? = null
    ): FerrousMaterialComposition {
        return copy(
            fePct = (fe ?: fePct).coerceIn(0f, 500f),
            feoPct = (feo ?: feoPct).coerceIn(0f, 500f),
            sio2Pct = (sio2 ?: sio2Pct).coerceIn(0f, 500f),
            al2o3Pct = (al2o3 ?: al2o3Pct).coerceIn(0f, 500f),
            caoPct = (cao ?: caoPct).coerceIn(0f, 500f),
            mgoPct = (mgo ?: mgoPct).coerceIn(0f, 500f),
            mnoPct = (mno ?: mnoPct).coerceIn(0f, 500f),
            p2o5Pct = (p2o5 ?: p2o5Pct).coerceIn(0f, 500f),
            moistureLoiPct = (moistureLoi ?: moistureLoiPct).coerceIn(0f, 500f)
        )
    }
}

data class CokeMaterialInput(
    // Proximate analysis (% wt of Coke; remainder = Other)
    val fixedCarbonPct: Float = 85.2f,
    val ashPct: Float = 11.0f,
    val volatileMatterPct: Float = 1.2f,
    val moisturePct: Float = 1.8f,
    val sulfurPct: Float = 0.60f,
    // Ash chemical analysis (% wt of the Ash itself = 100%; remainder = Other Ash Oxides)
    val ashSiO2Pct: Float = 50.0f,
    val ashAl2O3Pct: Float = 30.0f,
    val ashCaOPct: Float = 5.0f,
    val ashMgOPct: Float = 2.2f,
    val ashFe2O3Pct: Float = 7.5f,
    // Physical particle sizing & density for voidage calculation
    val avgDiameterMm: Float = 52.0f,
    val particleDensityKgM3: Float = 1050f,
    val bulkDensityKgM3: Float = 510f
) {
    val totalProximatePct: Float
        get() = fixedCarbonPct + ashPct + volatileMatterPct + moisturePct + sulfurPct

    val otherCokePct: Float
        get() = (100f - totalProximatePct).coerceAtLeast(0f)

    val hasProximateItemOver100Pct: Boolean
        get() = fixedCarbonPct > 100.001f || ashPct > 100.001f || volatileMatterPct > 100.001f ||
            moisturePct > 100.001f || sulfurPct > 100.001f

    val isProximateOver100Pct: Boolean
        get() = totalProximatePct > 100.05f || hasProximateItemOver100Pct

    val totalAshPct: Float
        get() = ashSiO2Pct + ashAl2O3Pct + ashCaOPct + ashMgOPct + ashFe2O3Pct

    val otherAshPct: Float
        get() = (100f - totalAshPct).coerceAtLeast(0f)

    val hasAshItemOver100Pct: Boolean
        get() = ashSiO2Pct > 100.001f || ashAl2O3Pct > 100.001f || ashCaOPct > 100.001f ||
            ashMgOPct > 100.001f || ashFe2O3Pct > 100.001f

    val isAshOver100Pct: Boolean
        get() = totalAshPct > 100.05f || hasAshItemOver100Pct

    val isOver100Pct: Boolean
        get() = isProximateOver100Pct || isAshOver100Pct

    /** Packed coke bed voidage ε = 1 - (ρ_bulk / ρ_particle) */
    val materialVoidage: Float
        get() = (1f - (bulkDensityKgM3 / particleDensityKgM3.coerceAtLeast(1f))).coerceIn(0.18f, 0.72f)

    fun withPhysical(
        avgDiameterMm: Float? = null,
        particleDensityKgM3: Float? = null,
        bulkDensityKgM3: Float? = null
    ): CokeMaterialInput {
        val nextDiam = (avgDiameterMm ?: this.avgDiameterMm).coerceIn(10f, 130f)
        val nextParticle = (particleDensityKgM3 ?: this.particleDensityKgM3).coerceIn(550f, 1800f)
        val rawBulk = (bulkDensityKgM3 ?: this.bulkDensityKgM3).coerceIn(220f, 1100f)
        val nextBulk = rawBulk.coerceAtMost(nextParticle * 0.85f)
        return copy(
            avgDiameterMm = nextDiam,
            particleDensityKgM3 = nextParticle,
            bulkDensityKgM3 = nextBulk
        )
    }

    /** Unlinked update: changes only the specified proximate field(s). */
    fun withProximate(
        fixedCarbon: Float? = null,
        ash: Float? = null,
        volatileMatter: Float? = null,
        moisture: Float? = null,
        sulfur: Float? = null
    ): CokeMaterialInput {
        return copy(
            fixedCarbonPct = (fixedCarbon ?: fixedCarbonPct).coerceIn(0f, 500f),
            ashPct = (ash ?: ashPct).coerceIn(0f, 500f),
            volatileMatterPct = (volatileMatter ?: volatileMatterPct).coerceIn(0f, 500f),
            moisturePct = (moisture ?: moisturePct).coerceIn(0f, 500f),
            sulfurPct = (sulfur ?: sulfurPct).coerceIn(0f, 500f)
        )
    }

    /** Unlinked update: changes only the specified ash oxide field(s). */
    fun withAshOxide(
        ashSiO2: Float? = null,
        ashAl2O3: Float? = null,
        ashCaO: Float? = null,
        ashMgO: Float? = null,
        ashFe2O3: Float? = null
    ): CokeMaterialInput {
        return copy(
            ashSiO2Pct = (ashSiO2 ?: ashSiO2Pct).coerceIn(0f, 500f),
            ashAl2O3Pct = (ashAl2O3 ?: ashAl2O3Pct).coerceIn(0f, 500f),
            ashCaOPct = (ashCaO ?: ashCaOPct).coerceIn(0f, 500f),
            ashMgOPct = (ashMgO ?: ashMgOPct).coerceIn(0f, 500f),
            ashFe2O3Pct = (ashFe2O3 ?: ashFe2O3Pct).coerceIn(0f, 500f)
        )
    }
}

data class PciMaterialInput(
    // Proximate analysis (% wt of PCI; remainder = Other H/N/O)
    val fixedCarbonPct: Float = 68.0f,
    val volatileMatterPct: Float = 19.0f,
    val ashPct: Float = 9.8f,
    val moisturePct: Float = 2.0f,
    val sulfurPct: Float = 0.70f,
    // Ash chemical analysis (% wt of Ash = 100%; remainder = Other Ash Oxides)
    val ashSiO2Pct: Float = 52.0f,
    val ashAl2O3Pct: Float = 29.0f,
    val ashCaOPct: Float = 5.5f,
    val ashMgOPct: Float = 2.0f,
    val ashFe2O3Pct: Float = 6.5f
) {
    val totalProximatePct: Float
        get() = fixedCarbonPct + volatileMatterPct + ashPct + moisturePct + sulfurPct

    val otherPciPct: Float
        get() = (100f - totalProximatePct).coerceAtLeast(0f)

    val hasProximateItemOver100Pct: Boolean
        get() = fixedCarbonPct > 100.001f || volatileMatterPct > 100.001f || ashPct > 100.001f ||
            moisturePct > 100.001f || sulfurPct > 100.001f

    val isProximateOver100Pct: Boolean
        get() = totalProximatePct > 100.05f || hasProximateItemOver100Pct

    val totalAshPct: Float
        get() = ashSiO2Pct + ashAl2O3Pct + ashCaOPct + ashMgOPct + ashFe2O3Pct

    val otherAshPct: Float
        get() = (100f - totalAshPct).coerceAtLeast(0f)

    val hasAshItemOver100Pct: Boolean
        get() = ashSiO2Pct > 100.001f || ashAl2O3Pct > 100.001f || ashCaOPct > 100.001f ||
            ashMgOPct > 100.001f || ashFe2O3Pct > 100.001f

    val isAshOver100Pct: Boolean
        get() = totalAshPct > 100.05f || hasAshItemOver100Pct

    val isOver100Pct: Boolean
        get() = isProximateOver100Pct || isAshOver100Pct

    /** Unlinked update: changes only the specified PCI proximate field(s). */
    fun withProximate(
        fixedCarbon: Float? = null,
        volatileMatter: Float? = null,
        ash: Float? = null,
        moisture: Float? = null,
        sulfur: Float? = null
    ): PciMaterialInput {
        return copy(
            fixedCarbonPct = (fixedCarbon ?: fixedCarbonPct).coerceIn(0f, 500f),
            volatileMatterPct = (volatileMatter ?: volatileMatterPct).coerceIn(0f, 500f),
            ashPct = (ash ?: ashPct).coerceIn(0f, 500f),
            moisturePct = (moisture ?: moisturePct).coerceIn(0f, 500f),
            sulfurPct = (sulfur ?: sulfurPct).coerceIn(0f, 500f)
        )
    }

    /** Unlinked update: changes only the specified PCI ash oxide field(s). */
    fun withAshOxide(
        ashSiO2: Float? = null,
        ashAl2O3: Float? = null,
        ashCaO: Float? = null,
        ashMgO: Float? = null,
        ashFe2O3: Float? = null
    ): PciMaterialInput {
        return copy(
            ashSiO2Pct = (ashSiO2 ?: ashSiO2Pct).coerceIn(0f, 500f),
            ashAl2O3Pct = (ashAl2O3 ?: ashAl2O3Pct).coerceIn(0f, 500f),
            ashCaOPct = (ashCaO ?: ashCaOPct).coerceIn(0f, 500f),
            ashMgOPct = (ashMgO ?: ashMgOPct).coerceIn(0f, 500f),
            ashFe2O3Pct = (ashFe2O3 ?: ashFe2O3Pct).coerceIn(0f, 500f)
        )
    }
}

data class InputGasComposition(
    val o2Pct: Float = 24.5f,
    val n2Pct: Float = 72.2f,
    val h2oPct: Float = 1.75f,
    val ch4AuxPct: Float = 0.50f,
    val co2AuxPct: Float = 0.25f
) {
    val totalGasPct: Float
        get() = o2Pct + n2Pct + h2oPct + ch4AuxPct + co2AuxPct

    /** Remainder gas species (e.g. Ar / trace inert gas) */
    val otherPct: Float
        get() = (100f - totalGasPct).coerceAtLeast(0f)

    val hasItemOver100Pct: Boolean
        get() = o2Pct > 100.001f || n2Pct > 100.001f || h2oPct > 100.001f ||
            ch4AuxPct > 100.001f || co2AuxPct > 100.001f

    val isOver100Pct: Boolean
        get() = totalGasPct > 100.05f || hasItemOver100Pct

    /** Unlinked update: changes only the specified gas species without modifying N2 or other gases. */
    fun withField(
        o2: Float? = null,
        n2: Float? = null,
        h2o: Float? = null,
        ch4Aux: Float? = null,
        co2Aux: Float? = null
    ): InputGasComposition {
        return InputGasComposition(
            o2Pct = (o2 ?: o2Pct).coerceIn(0f, 500f),
            n2Pct = (n2 ?: n2Pct).coerceIn(0f, 500f),
            h2oPct = (h2o ?: h2oPct).coerceIn(0f, 500f),
            ch4AuxPct = (ch4Aux ?: ch4AuxPct).coerceIn(0f, 500f),
            co2AuxPct = (co2Aux ?: co2AuxPct).coerceIn(0f, 500f)
        )
    }
}

data class MaterialInputs(
    val oreSharePct: Float = 18f,
    val sinterSharePct: Float = 55f,
    val pelletSharePct: Float = 23f,
    val mnOreSharePct: Float = 1f,
    val feMnOreSharePct: Float = 3f,
    val ironOre: FerrousMaterialComposition = FerrousMaterialComposition(
        fePct = 62.5f,
        feoPct = 1.2f,
        sio2Pct = 5.2f,
        al2o3Pct = 2.4f,
        caoPct = 0.6f,
        mgoPct = 0.3f,
        mnoPct = 0.40f,
        p2o5Pct = 0.14f,
        moistureLoiPct = 2.20f,
        avgDiameterMm = 18.0f,
        particleDensityKgM3 = 4100f,
        bulkDensityKgM3 = 2150f
    ),
    val sinter: FerrousMaterialComposition = FerrousMaterialComposition(
        fePct = 57.0f,
        feoPct = 9.5f,
        sio2Pct = 5.2f,
        al2o3Pct = 1.8f,
        caoPct = 11.4f,
        mgoPct = 1.9f,
        mnoPct = 0.55f,
        p2o5Pct = 0.12f,
        moistureLoiPct = 0.15f,
        avgDiameterMm = 20.0f,
        particleDensityKgM3 = 3550f,
        bulkDensityKgM3 = 1820f
    ),
    val pellet: FerrousMaterialComposition = FerrousMaterialComposition(
        fePct = 65.2f,
        feoPct = 1.5f,
        sio2Pct = 3.7f,
        al2o3Pct = 0.85f,
        caoPct = 1.3f,
        mgoPct = 0.65f,
        mnoPct = 0.15f,
        p2o5Pct = 0.06f,
        moistureLoiPct = 0.40f,
        avgDiameterMm = 12.5f,
        particleDensityKgM3 = 3800f,
        bulkDensityKgM3 = 2180f
    ),
    val mnOre: FerrousMaterialComposition = FerrousMaterialComposition(
        fePct = 7.5f,
        feoPct = 0.5f,
        sio2Pct = 10.5f,
        al2o3Pct = 4.2f,
        caoPct = 2.2f,
        mgoPct = 1.1f,
        mnoPct = 54.0f,
        p2o5Pct = 0.22f,
        moistureLoiPct = 6.20f,
        avgDiameterMm = 24.0f,
        particleDensityKgM3 = 3700f,
        bulkDensityKgM3 = 1950f
    ),
    val feMnOre: FerrousMaterialComposition = FerrousMaterialComposition(
        fePct = 43.0f,
        feoPct = 2.0f,
        sio2Pct = 7.4f,
        al2o3Pct = 3.1f,
        caoPct = 1.1f,
        mgoPct = 0.7f,
        mnoPct = 18.5f,
        p2o5Pct = 0.16f,
        moistureLoiPct = 3.80f,
        avgDiameterMm = 20.0f,
        particleDensityKgM3 = 3900f,
        bulkDensityKgM3 = 2050f
    ),
    val coke: CokeMaterialInput = CokeMaterialInput(),
    val pci: PciMaterialInput = PciMaterialInput(),
    val inputGas: InputGasComposition = InputGasComposition()
) {
    val totalBlendSharePct: Float
        get() = oreSharePct + sinterSharePct + pelletSharePct + mnOreSharePct + feMnOreSharePct

    val hasBlendItemOver100Pct: Boolean
        get() = oreSharePct > 100.001f || sinterSharePct > 100.001f || pelletSharePct > 100.001f ||
            mnOreSharePct > 100.001f || feMnOreSharePct > 100.001f

    val isBlendOver100Pct: Boolean
        get() = totalBlendSharePct > 100.05f || hasBlendItemOver100Pct

    /** Unlinked blend share update: changes only the edited burden share without shifting others. */
    fun withBlendShare(
        ore: Float? = null,
        sinter: Float? = null,
        pellet: Float? = null,
        mnOre: Float? = null,
        feMnOre: Float? = null
    ): MaterialInputs {
        return copy(
            oreSharePct = (ore ?: oreSharePct).coerceIn(0f, 500f),
            sinterSharePct = (sinter ?: sinterSharePct).coerceIn(0f, 500f),
            pelletSharePct = (pellet ?: pelletSharePct).coerceIn(0f, 500f),
            mnOreSharePct = (mnOre ?: mnOreSharePct).coerceIn(0f, 500f),
            feMnOreSharePct = (feMnOre ?: feMnOreSharePct).coerceIn(0f, 500f)
        )
    }

    /** Sauter harmonic-mean diameter of the blended ferrous burden (separate from Coke) */
    val blendedFerrousDiameterMm: Float
        get() {
            val sum = (oreSharePct + sinterSharePct + pelletSharePct + mnOreSharePct + feMnOreSharePct)
                .coerceAtLeast(1f)
            val inv = (oreSharePct / sum) / ironOre.avgDiameterMm.coerceAtLeast(1.5f) +
                (sinterSharePct / sum) / sinter.avgDiameterMm.coerceAtLeast(1.5f) +
                (pelletSharePct / sum) / pellet.avgDiameterMm.coerceAtLeast(1.5f) +
                (mnOreSharePct / sum) / mnOre.avgDiameterMm.coerceAtLeast(1.5f) +
                (feMnOreSharePct / sum) / feMnOre.avgDiameterMm.coerceAtLeast(1.5f)
            return (1f / inv.coerceAtLeast(1e-4f)).coerceIn(2f, 80f)
        }

    /** Adjusts ferrous burden particle sizes proportionally to match a desired blended ferrous size */
    fun withFerrousAverageDiameter(targetDiameterMm: Float): MaterialInputs {
        val current = blendedFerrousDiameterMm.coerceAtLeast(1.5f)
        val clampedTarget = targetDiameterMm.coerceIn(2f, 80f)
        val scale = clampedTarget / current
        return copy(
            ironOre = ironOre.withPhysical(avgDiameterMm = ironOre.avgDiameterMm * scale),
            sinter = sinter.withPhysical(avgDiameterMm = sinter.avgDiameterMm * scale),
            pellet = pellet.withPhysical(avgDiameterMm = pellet.avgDiameterMm * scale),
            mnOre = mnOre.withPhysical(avgDiameterMm = mnOre.avgDiameterMm * scale),
            feMnOre = feMnOre.withPhysical(avgDiameterMm = feMnOre.avgDiameterMm * scale)
        )
    }
}

enum class FurnacePreset(
    val label: String,
    val summary: String,
    val inputs: BlastFurnaceInputs
) {
    STANDARD(
        label = "Standard",
        summary = "Balanced 2,000 m³ industrial campaign (26 tuyeres)",
        inputs = BlastFurnaceInputs()
    ),
    HIGH_PCI_O2(
        label = "High PCI + O₂",
        summary = "Intense coal injection, O₂ enrichment & center coke",
        inputs = BlastFurnaceInputs(
            blastRateNm3Min = 3950f,
            blastTempC = 1240f,
            oxygenEnrichmentPct = 6.8f,
            blastMoistureGPerNm3 = 10f,
            pciRateKgPerTHM = 195f,
            cokeRateKgPerTHM = 285f,
            oreToCokeRatio = 4.35f,
            topPressureKPa = 235f,
            burdenShapeMode = BurdenShapeMode.V_SHAPE,
            chuteTiltAngleDeg = 41f,
            centerCokeRatioPct = 24f,
            ferrousBatchTons = 40.65f,
            cokeBatchTons = 9.35f,
            batchWeightTons = 50f,
            tuyereDiameterMm = 125f,
            materials = MaterialInputs(
                oreSharePct = 14f,
                sinterSharePct = 55f,
                pelletSharePct = 28f,
                mnOreSharePct = 1f,
                feMnOreSharePct = 2f,
                inputGas = InputGasComposition().withField(o2 = 27.8f, n2 = 68.7f, h2o = 1.25f, ch4Aux = 1.2f)
            )
        )
    ),
    HIGH_DP_RISK(
        label = "High ΔP Risk",
        summary = "Tight central ore mound & elevated wall pressure drop",
        inputs = BlastFurnaceInputs(
            blastRateNm3Min = 4450f,
            blastTempC = 1120f,
            oxygenEnrichmentPct = 2.0f,
            blastMoistureGPerNm3 = 16f,
            pciRateKgPerTHM = 110f,
            cokeRateKgPerTHM = 310f,
            oreToCokeRatio = 4.75f,
            topPressureKPa = 165f,
            burdenShapeMode = BurdenShapeMode.W_SHAPE,
            chuteTiltAngleDeg = 31f,
            centerCokeRatioPct = 5f,
            ferrousBatchTons = 31.39f,
            cokeBatchTons = 6.61f,
            batchWeightTons = 38f,
            tuyereDiameterMm = 115f,
            materials = MaterialInputs(
                oreSharePct = 38f,
                sinterSharePct = 42f,
                pelletSharePct = 14f,
                mnOreSharePct = 2f,
                feMnOreSharePct = 4f,
                inputGas = InputGasComposition().withField(o2 = 23.0f, n2 = 73.75f, h2o = 2.0f, ch4Aux = 0.2f)
            )
        )
    ),
    THERMAL_CHILL(
        label = "Thermal Chill",
        summary = "Low blast heat & high moisture cooling hearth",
        inputs = BlastFurnaceInputs(
            blastRateNm3Min = 3050f,
            blastTempC = 960f,
            oxygenEnrichmentPct = 0.8f,
            blastMoistureGPerNm3 = 32f,
            pciRateKgPerTHM = 75f,
            cokeRateKgPerTHM = 435f,
            oreToCokeRatio = 3.10f,
            topPressureKPa = 185f,
            burdenShapeMode = BurdenShapeMode.M_SHAPE,
            chuteTiltAngleDeg = 37f,
            centerCokeRatioPct = 14f,
            ferrousBatchTons = 31.76f,
            cokeBatchTons = 10.24f,
            batchWeightTons = 42f,
            tuyereDiameterMm = 125f,
            materials = MaterialInputs(
                inputGas = InputGasComposition().withField(o2 = 21.8f, n2 = 73.17f, h2o = 3.98f, ch4Aux = 0.0f)
            )
        )
    )
}

data class BlastFurnaceInputs(
    val blastRateNm3Min: Float = 3600f,
    val blastTempC: Float = 1180f,
    val oxygenEnrichmentPct: Float = 3.5f,
    val blastMoistureGPerNm3: Float = 14f,
    val pciRateKgPerTHM: Float = 145f,
    val cokeRateKgPerTHM: Float = 335f,
    val oreToCokeRatio: Float = 3.85f,
    val topPressureKPa: Float = 210f,
    val burdenShapeMode: BurdenShapeMode = BurdenShapeMode.V_SHAPE,
    val chuteTiltAngleDeg: Float = 38f,
    val centerCokeRatioPct: Float = 18f,
    val ferrousBatchTons: Float = 35.7f,
    val cokeBatchTons: Float = 9.3f,
    val batchWeightTons: Float = ferrousBatchTons + cokeBatchTons,
    val tuyereDiameterMm: Float = 125f,
    val tuyereStates: List<Boolean> = List(26) { true },
    val materials: MaterialInputs = MaterialInputs()
) {
    val totalChargeBatchTons: Float
        get() = (ferrousBatchTons + cokeBatchTons).coerceAtLeast(1f)

    val batchOreToCokeRatio: Float
        get() = (ferrousBatchTons / cokeBatchTons.coerceAtLeast(0.5f)).coerceIn(0.4f, 12f)
}

data class GasComposition(
    val coPct: Float,
    val co2Pct: Float,
    val h2Pct: Float,
    val n2Pct: Float,
    val h2oPct: Float
)

data class IronOreComposition(
    val fe2o3Pct: Float,
    val fe3o4Pct: Float,
    val feoPct: Float,
    val sio2Pct: Float,
    val al2o3Pct: Float,
    val gangueCaOMgOPct: Float,
    val moistureLoiPct: Float
)

data class CokeComposition(
    val fixedCarbonPct: Float,
    val ashSio2Al2o3Pct: Float,
    val volatileMatterPct: Float,
    val moisturePct: Float,
    val sulfurPct: Float
)

data class SlagComposition(
    val caoPct: Float,
    val sio2Pct: Float,
    val al2o3Pct: Float,
    val mgoPct: Float,
    val feoPct: Float,
    val mnoPct: Float,
    val sulfurPct: Float,
    val basicityB2: Float
)

data class HotMetalComposition(
    val fePct: Float,
    val cPct: Float,
    val siPct: Float,
    val mnPct: Float,
    val pPct: Float,
    val sPct: Float
)

data class SolidBurdenComposition(
    val fe2o3Pct: Float,
    val fe3o4Pct: Float,
    val feoPct: Float,
    val metallicFePct: Float,
    val cokeCarbonPct: Float,
    val slagFluxPct: Float
)

data class AxialNode(
    val index: Int,
    val heightM: Float,
    val radiusM: Float,
    val zoneId: ThermalZoneId,
    val coreTempC: Float,
    val midTempC: Float,
    val wallTempC: Float,
    val pressureKPa: Float,
    val gasVelocityMs: Float,
    val radialTilt: Float,
    val gasComposition: GasComposition,
    val solidComposition: SolidBurdenComposition
)

data class ThermalZoneSummary(
    val id: ThermalZoneId,
    val avgTempC: Float,
    val peakTempC: Float,
    val avgPressureKPa: Float,
    val avgGasVelocityMs: Float,
    val dominantGasSpecies: String,
    val keyReaction: String
)

data class ChemicalReactionState(
    val name: String,
    val equation: String,
    val zone: ThermalZoneId,
    val enthalpyKjPerMol: Float,
    val rateKmolPerHr: Float,
    val progressFraction: Float
)

data class SimulationSnapshot(
    val simTimeMin: Float = 0f,
    val furnaceWorkingVolumeM3: Float = 2000f,
    val activeTuyereCount: Int = 26,
    val totalTuyereAreaM2: Float = 0.319f,
    val tuyereAsymmetryIndex: Float = 0.0f,
    val racewayPenetrationM: Float = 1.42f,
    val burdenVoidage: Float = 0.445f,
    val cohesiveZoneVoidage: Float = 0.245f,
    val deadmanVoidage: Float = 0.395f,
    val ferrousAvgDiameterMm: Float = 17.2f,
    val cokeAvgDiameterMm: Float = 52.0f,
    val stackFerrousPermeabilityE6: Float = 0.25f,
    val stackCokePermeabilityE6: Float = 2.84f,
    val stackSeriesPermeabilityE6: Float = 0.43f,
    val cohesiveZoneCokePermeabilityE6: Float = 0.34f,
    val lowerZoneCokePermeabilityE6: Float = 0.62f,
    val upperStackDeltaPKPa: Float = 46f,
    val lowerZoneDeltaPKPa: Float = 96f,
    val brinkmanDarcyNumberE6: Float = 0.017f,
    val brinkmanWallBoundaryLayerM: Float = 0.28f,
    val hotMetalProductionTph: Float = 225f,
    val hotMetalDailyTpd: Float = 5400f,
    val slagRateKgPerTHM: Float = 278f,
    val slagProductionTph: Float = 62.6f,
    val topGasFlowNm3Min: Float = 5150f,
    val topGasTempC: Float = 176f,
    val gasUtilizationEtaCo: Float = 48.6f,
    val racewayAdiabaticFlameTempC: Float = 2154f,
    val hotMetalTempC: Float = 1505f,
    val totalPressureDropKPa: Float = 142f,
    val blastPressureKPa: Float = 352f,
    val racewayGasVelocityMs: Float = 214f,
    val shaftGasVelocityMs: Float = 2.65f,
    val permeabilityIndex: Float = 25.4f,
    val cohesiveZoneTopM: Float = 16.8f,
    val cohesiveZoneBottomM: Float = 20.6f,
    val burdenShapeMode: BurdenShapeMode = BurdenShapeMode.V_SHAPE,
    val cohesiveZoneShape: CohesiveZoneShape = CohesiveZoneShape.INVERTED_V,
    val centralGasFlowIndex: Float = 1.28f,
    val cohesiveZoneApexHeightM: Float = 15.6f,
    val cohesiveZoneRootHeightM: Float = 21.0f,
    val burdenDescentRateMPerHr: Float = 5.8f,
    val radialBurdenProfile: List<RadialBurdenNode> = emptyList(),
    val fuelRateKgPerTHM: Float = 480f,
    val co2IntensityKgPerTHM: Float = 1320f,
    val status: FurnaceStatus = FurnaceStatus(
        level = FurnaceAlertLevel.OPTIMAL,
        headline = "Steady Operation",
        detail = "Cohesive zone and permeability are within target envelope."
    ),
    val topGasComp: GasComposition = GasComposition(22.4f, 21.2f, 4.1f, 49.8f, 2.5f),
    val racewayGasComp: GasComposition = GasComposition(34.6f, 0.2f, 6.2f, 58.6f, 0.4f),
    val oreComp: IronOreComposition = IronOreComposition(83.2f, 6.1f, 1.4f, 4.6f, 2.1f, 1.1f, 1.5f),
    val cokeComp: CokeComposition = CokeComposition(86.4f, 9.8f, 1.1f, 2.1f, 0.6f),
    val slagComp: SlagComposition = SlagComposition(41.2f, 34.9f, 12.8f, 7.6f, 0.7f, 0.9f, 1.9f, 1.18f),
    val hotMetalComp: HotMetalComposition = HotMetalComposition(94.15f, 4.58f, 0.48f, 0.64f, 0.11f, 0.04f),
    val axialProfile: List<AxialNode> = emptyList(),
    val zones: List<ThermalZoneSummary> = emptyList(),
    val reactions: List<ChemicalReactionState> = emptyList()
)

data class TelemetryHistoryPoint(
    val timeMin: Float,
    val hotMetalTph: Float,
    val raftTempC: Float,
    val topGasTempC: Float,
    val deltaPKPa: Float,
    val etaCoPct: Float,
    val coPct: Float,
    val co2Pct: Float,
    val h2Pct: Float,
    val hotMetalTempC: Float
)
