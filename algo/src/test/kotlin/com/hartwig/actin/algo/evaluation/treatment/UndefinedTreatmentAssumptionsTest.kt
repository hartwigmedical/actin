package com.hartwig.actin.algo.evaluation.treatment

import com.hartwig.actin.algo.doid.DoidConstants
import com.hartwig.actin.algo.evaluation.tumor.TumorTestFactory
import com.hartwig.actin.datamodel.PatientRecord
import com.hartwig.actin.datamodel.clinical.TreatmentTestFactory
import com.hartwig.actin.datamodel.clinical.treatment.DrugTreatment
import com.hartwig.actin.datamodel.clinical.treatment.DrugType
import com.hartwig.actin.datamodel.clinical.treatment.StandardDrug
import com.hartwig.actin.datamodel.clinical.treatment.Treatment
import com.hartwig.actin.datamodel.clinical.treatment.TreatmentCategory
import com.hartwig.actin.datamodel.clinical.treatment.history.TreatmentHistoryEntry
import com.hartwig.actin.doid.TestDoidModelFactory
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class UndefinedTreatmentAssumptionsTest {

    private val doidModel = TestDoidModelFactory.createWithChildToParentMap(
        mapOf(DoidConstants.LUNG_ADENOCARCINOMA_DOID to DoidConstants.LUNG_NON_SMALL_CELL_CARCINOMA_DOID)
    )
    private val nsclc = DoidConstants.LUNG_ADENOCARCINOMA_DOID
    private val other = DoidConstants.COLORECTAL_CANCER_DOID

    private val checkpointInhibitorMessage = UndefinedTreatmentAssumptions.CHECKPOINT_INHIBITOR_MESSAGE
    private val platinumMessage = UndefinedTreatmentAssumptions.PLATINUM_MESSAGE

    private val undefinedImmunotherapy =
        listOf(entryOf(TreatmentTestFactory.drugTreatment("IMMUNOTHERAPY", TreatmentCategory.IMMUNOTHERAPY)))
    private val undefinedChemoImmunotherapy = listOf(
        entryOf(
            DrugTreatment(
                "CHEMOTHERAPY+IMMUNOTHERAPY",
                setOf(
                    StandardDrug(
                        name = "UNKNOWN_CHEMOTHERAPY_DRUG",
                        category = TreatmentCategory.CHEMOTHERAPY,
                        drugTypes = emptySet()
                    ),
                    StandardDrug(
                        name = "UNKNOWN_IMMUNOTHERAPY_DRUG",
                        category = TreatmentCategory.IMMUNOTHERAPY,
                        drugTypes = emptySet()
                    )
                )
            )
        )
    )
    private val undefinedChemotherapy =
        listOf(entryOf(TreatmentTestFactory.drugTreatment("CHEMOTHERAPY", TreatmentCategory.CHEMOTHERAPY)))
    private val undefinedChemoradiation = listOf(
        TreatmentTestFactory.treatmentHistoryEntry(
            treatments = setOf(
                TreatmentTestFactory.drugTreatment("CHEMOTHERAPY", TreatmentCategory.CHEMOTHERAPY),
                TreatmentTestFactory.treatment("RADIOTHERAPY", false)
            )
        )
    )

    private fun entryOf(treatment: Treatment) =
        TreatmentTestFactory.treatmentHistoryEntry(treatments = setOf(treatment))

    private fun recordWith(doid: String, oncologicalHistory: List<TreatmentHistoryEntry>): PatientRecord =
        TumorTestFactory.withDoids(setOf(doid)).copy(oncologicalHistory = oncologicalHistory)

    private fun assume(
        doid: String,
        history: List<TreatmentHistoryEntry>,
        checkpointInhibitor: Boolean = true,
        platinum: Boolean = true
    ) = UndefinedTreatmentAssumptions.assumeDrugTypes(
        recordWith(doid, history),
        doidModel,
        checkpointInhibitor,
        platinum
    )

    @Test
    fun `Should assume immune checkpoint inhibitor for undefined immunotherapy in NSCLC`() {
        val result = assume(nsclc, undefinedImmunotherapy)
        assertThat(result.record.oncologicalHistory.single().isOfType(DrugType.IMMUNE_CHECKPOINT_INHIBITOR)).isTrue()
        assertThat(result.messages).containsExactly(checkpointInhibitorMessage)
    }

    @Test
    fun `Should assume checkpoint inhibitor and platinum in place for undefined chemo-immunotherapy in NSCLC`() {
        val result = assume(nsclc, undefinedChemoImmunotherapy)
        val entry = result.record.oncologicalHistory.single()
        assertThat(entry.treatments).hasSize(1)
        assertThat(entry.categories()).contains(TreatmentCategory.IMMUNOTHERAPY, TreatmentCategory.CHEMOTHERAPY)
        assertThat(entry.isOfType(DrugType.IMMUNE_CHECKPOINT_INHIBITOR)).isTrue()
        assertThat(entry.isOfType(DrugType.PLATINUM_COMPOUND)).isTrue()
        assertThat(result.messages).containsExactly(checkpointInhibitorMessage, platinumMessage)
    }

    @Test
    fun `Should assume platinum for chemotherapy part of undefined chemoradiation in NSCLC`() {
        val result = assume(nsclc, undefinedChemoradiation)
        assertThat(result.record.oncologicalHistory.single().isOfType(DrugType.PLATINUM_COMPOUND)).isTrue()
        assertThat(result.messages).containsExactly(platinumMessage)
    }

    @Test
    fun `Should only assume requested drug types`() {
        val onlyCheckpointInhibitor =
            assume(nsclc, undefinedChemoImmunotherapy, checkpointInhibitor = true, platinum = false)
        assertThat(
            onlyCheckpointInhibitor.record.oncologicalHistory.single().isOfType(DrugType.PLATINUM_COMPOUND)
        ).isNotEqualTo(true)
        assertThat(onlyCheckpointInhibitor.messages).containsExactly(checkpointInhibitorMessage)

        val onlyPlatinum = assume(nsclc, undefinedChemoImmunotherapy, checkpointInhibitor = false, platinum = true)
        assertThat(
            onlyPlatinum.record.oncologicalHistory.single().isOfType(DrugType.IMMUNE_CHECKPOINT_INHIBITOR)
        ).isNotEqualTo(true)
        assertThat(onlyPlatinum.record.oncologicalHistory.single().isOfType(DrugType.PLATINUM_COMPOUND)).isTrue()
        assertThat(onlyPlatinum.messages).containsExactly(platinumMessage)
    }

    @Test
    fun `Should not assume platinum for undefined immunotherapy or plain undefined chemotherapy in NSCLC`() {
        listOf(undefinedImmunotherapy, undefinedChemotherapy).forEach {
            val record = recordWith(nsclc, it)
            val result = UndefinedTreatmentAssumptions.assumeDrugTypes(
                record,
                doidModel,
                assumeCheckpointInhibitor = false,
                assumePlatinum = true
            )
            assertThat(result.record).isSameAs(record)
            assertThat(result.messages).isEmpty()
        }
    }

    @Test
    fun `Should not assume checkpoint inhibitor for plain undefined chemotherapy in NSCLC`() {
        val record = recordWith(nsclc, undefinedChemotherapy)
        val result = UndefinedTreatmentAssumptions.assumeDrugTypes(
            record,
            doidModel,
            assumeCheckpointInhibitor = true,
            assumePlatinum = true
        )
        assertThat(result.record).isSameAs(record)
        assertThat(result.messages).isEmpty()
    }

    @Test
    fun `Should not change anything when tumor is not NSCLC`() {
        listOf(undefinedImmunotherapy, undefinedChemoImmunotherapy, undefinedChemoradiation).forEach {
            val record = recordWith(other, it)
            val result = assume(other, it)
            assertThat(result.record).isEqualTo(record)
            assertThat(result.messages).isEmpty()
        }
    }

    @Test
    fun `Should not change immunotherapy with known drug types in NSCLC`() {
        val defined = listOf(
            entryOf(
                TreatmentTestFactory.drugTreatment(
                    "Pembrolizumab",
                    TreatmentCategory.IMMUNOTHERAPY,
                    setOf(DrugType.ANTI_PD_1)
                )
            )
        )
        val record = recordWith(nsclc, defined)
        val result = UndefinedTreatmentAssumptions.assumeDrugTypes(
            record,
            doidModel,
            assumeCheckpointInhibitor = true,
            assumePlatinum = true
        )
        assertThat(result.record).isSameAs(record)
        assertThat(result.messages).isEmpty()
    }
}
