package com.example.simulation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    FURNACE_3D("3D View"),
    MATERIALS("Materials"),
    GRAPHS("Graphs"),
    CHEMISTRY("Chemistry"),
    PARAMETERS("Controls")
}

data class BlastFurnaceUiState(
    val inputs: BlastFurnaceInputs = BlastFurnaceInputs(),
    val activePreset: FurnacePreset? = FurnacePreset.STANDARD,
    val snapshot: SimulationSnapshot = BlastFurnacePhysicsEngine.step(
        previous = SimulationSnapshot(),
        inputs = BlastFurnaceInputs(),
        dtSec = 0.25f,
        isInitial = true
    ),
    val history: List<TelemetryHistoryPoint> = emptyList(),
    val isRunning: Boolean = true,
    val simSpeedMultiplier: Int = 1,
    val destination: AppDestination = AppDestination.FURNACE_3D,
    val selectedZone: ThermalZoneId = ThermalZoneId.COHESIVE_ZONE,
    val cutawayEnabled: Boolean = true,
    val showFlowVectors: Boolean = true,
    val showThermalZones: Boolean = true,
    val showBurdenLayers: Boolean = true,
    val autoRotate3D: Boolean = false,
    val darkTheme: Boolean = true
)

class BlastFurnaceViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<BlastFurnaceUiState> = _uiState.asStateFlow()

    init {
        startSimulationLoop()
    }

    private fun createInitialState(): BlastFurnaceUiState {
        val initialInputs = BlastFurnaceInputs()
        var snap = SimulationSnapshot()
        val initialHistory = mutableListOf<TelemetryHistoryPoint>()
        // Seed 28 initial samples so real-time graphs look alive immediately on launch
        for (i in 0 until 28) {
            snap = BlastFurnacePhysicsEngine.step(
                previous = snap,
                inputs = initialInputs,
                dtSec = 0.25f,
                isInitial = i == 0
            )
            initialHistory.add(snap.toHistoryPoint())
        }
        return BlastFurnaceUiState(
            inputs = initialInputs,
            activePreset = FurnacePreset.STANDARD,
            snapshot = snap,
            history = initialHistory
        )
    }

    private fun startSimulationLoop() {
        viewModelScope.launch {
            while (true) {
                delay(180L)
                _uiState.update { state ->
                    if (!state.isRunning) {
                        state
                    } else {
                        val dt = 0.18f * state.simSpeedMultiplier
                        val nextSnap = BlastFurnacePhysicsEngine.step(
                            previous = state.snapshot,
                            inputs = state.inputs,
                            dtSec = dt,
                            isInitial = false
                        )
                        val updatedHistory = (state.history + nextSnap.toHistoryPoint())
                            .takeLast(90)
                        state.copy(
                            snapshot = nextSnap,
                            history = updatedHistory
                        )
                    }
                }
            }
        }
    }

    fun selectDestination(destination: AppDestination) {
        _uiState.update { it.copy(destination = destination) }
    }

    fun selectZone(zone: ThermalZoneId) {
        _uiState.update { it.copy(selectedZone = zone) }
    }

    fun toggleRunning() {
        _uiState.update { it.copy(isRunning = !it.isRunning) }
    }

    fun cycleSimSpeed() {
        _uiState.update { state ->
            val next = when (state.simSpeedMultiplier) {
                1 -> 2
                2 -> 5
                else -> 1
            }
            state.copy(simSpeedMultiplier = next)
        }
    }

    fun toggleCutaway() {
        _uiState.update { it.copy(cutawayEnabled = !it.cutawayEnabled) }
    }

    fun toggleFlowVectors() {
        _uiState.update { it.copy(showFlowVectors = !it.showFlowVectors) }
    }

    fun toggleThermalZones() {
        _uiState.update { it.copy(showThermalZones = !it.showThermalZones) }
    }

    fun toggleBurdenLayers() {
        _uiState.update { it.copy(showBurdenLayers = !it.showBurdenLayers) }
    }

    fun toggleAutoRotate3D() {
        _uiState.update { it.copy(autoRotate3D = !it.autoRotate3D) }
    }

    fun toggleTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun toggleTuyere(index: Int) {
        if (index !in 0 until BlastFurnacePhysicsEngine.TUYERE_COUNT) return
        updateInputs { current ->
            val list = List(BlastFurnacePhysicsEngine.TUYERE_COUNT) { i ->
                val cur = current.tuyereStates.getOrElse(i) { true }
                if (i == index) !cur else cur
            }
            current.copy(tuyereStates = list)
        }
    }

    fun setTuyereStates(states: List<Boolean>) {
        val normalized = List(BlastFurnacePhysicsEngine.TUYERE_COUNT) { i ->
            states.getOrElse(i) { true }
        }
        updateInputs { it.copy(tuyereStates = normalized) }
    }

    fun applyPreset(preset: FurnacePreset) {
        _uiState.update { state ->
            state.copy(
                inputs = preset.inputs,
                activePreset = preset
            )
        }
    }

    fun updateInputs(transform: (BlastFurnaceInputs) -> BlastFurnaceInputs) {
        _uiState.update { state ->
            val rawNext = transform(state.inputs)
            // Keep Parameters O2/moisture synced with Materials.inputGas and vice versa
            val oldGas = state.inputs.materials.inputGas
            val newGas = rawNext.materials.inputGas
            val gasSynced = when {
                rawNext.oxygenEnrichmentPct != state.inputs.oxygenEnrichmentPct ||
                    rawNext.blastMoistureGPerNm3 != state.inputs.blastMoistureGPerNm3 -> {
                    val nextO2 = (21.0f + rawNext.oxygenEnrichmentPct).coerceIn(15f, 60f)
                    val nextH2o = (rawNext.blastMoistureGPerNm3 / 8.04f).coerceIn(0.0f, 15f)
                    val nextN2 = (100f - nextO2 - nextH2o - newGas.ch4AuxPct - newGas.co2AuxPct - 0.8f)
                        .coerceIn(10f, 90f)
                    rawNext.copy(
                        materials = rawNext.materials.copy(
                            inputGas = newGas.withField(
                                o2 = nextO2,
                                n2 = nextN2,
                                h2o = nextH2o
                            )
                        )
                    )
                }
                newGas != oldGas -> {
                    rawNext.copy(
                        oxygenEnrichmentPct = (newGas.o2Pct - 21.0f).coerceIn(0f, 35f),
                        blastMoistureGPerNm3 = (newGas.h2oPct * 8.04f).coerceIn(0f, 100f)
                    )
                }
                else -> rawNext
            }

            // Keep separate Ferrous & Coke batch inputs unlinked from each other while syncing total batch & O/C
            val synced = when {
                gasSynced.ferrousBatchTons != state.inputs.ferrousBatchTons ||
                    gasSynced.cokeBatchTons != state.inputs.cokeBatchTons -> {
                    val fBatch = gasSynced.ferrousBatchTons.coerceIn(1f, 300f)
                    val cBatch = gasSynced.cokeBatchTons.coerceIn(0.5f, 120f)
                    gasSynced.copy(
                        ferrousBatchTons = fBatch,
                        cokeBatchTons = cBatch,
                        batchWeightTons = fBatch + cBatch,
                        oreToCokeRatio = (fBatch / cBatch).coerceIn(0.4f, 12f)
                    )
                }
                gasSynced.oreToCokeRatio != state.inputs.oreToCokeRatio -> {
                    val total = (state.inputs.ferrousBatchTons + state.inputs.cokeBatchTons).coerceAtLeast(5f)
                    val ratio = gasSynced.oreToCokeRatio.coerceIn(0.4f, 12f)
                    val cBatch = total / (1f + ratio)
                    val fBatch = total - cBatch
                    gasSynced.copy(
                        ferrousBatchTons = fBatch,
                        cokeBatchTons = cBatch,
                        batchWeightTons = total
                    )
                }
                else -> gasSynced
            }

            state.copy(
                inputs = synced,
                activePreset = null
            )
        }
    }

    fun resetToDefault() {
        val defaults = BlastFurnaceInputs()
        _uiState.update { state ->
            val resetSnap = BlastFurnacePhysicsEngine.step(
                previous = state.snapshot,
                inputs = defaults,
                dtSec = 0.25f,
                isInitial = true
            )
            state.copy(
                inputs = defaults,
                activePreset = FurnacePreset.STANDARD,
                snapshot = resetSnap
            )
        }
    }

    private fun SimulationSnapshot.toHistoryPoint(): TelemetryHistoryPoint {
        return TelemetryHistoryPoint(
            timeMin = simTimeMin,
            hotMetalTph = hotMetalProductionTph,
            raftTempC = racewayAdiabaticFlameTempC,
            topGasTempC = topGasTempC,
            deltaPKPa = totalPressureDropKPa,
            etaCoPct = gasUtilizationEtaCo,
            coPct = topGasComp.coPct,
            co2Pct = topGasComp.co2Pct,
            h2Pct = topGasComp.h2Pct,
            hotMetalTempC = hotMetalTempC
        )
    }
}
