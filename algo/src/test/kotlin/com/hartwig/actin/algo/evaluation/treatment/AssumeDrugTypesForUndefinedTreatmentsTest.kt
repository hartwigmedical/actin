package com.hartwig.actin.algo.evaluation.treatment

import com.hartwig.actin.algo.doid.DoidConstants
import com.hartwig.actin.algo.evaluation.EvaluationFunction
import com.hartwig.actin.algo.evaluation.tumor.TumorTestFactory
import com.hartwig.actin.datamodel.PatientRecord
import com.hartwig.actin.datamodel.algo.Evaluation
import com.hartwig.actin.datamodel.algo.EvaluationResult
import com.hartwig.actin.datamodel.clinical.TreatmentTestFactory
import com.hartwig.actin.datamodel.clinical.treatment.DrugTreatment
import com.hartwig.actin.datamodel.clinical.treatment.DrugType
import com.hartwig.actin.datamodel.clinical.treatment.StandardDrug
import com.hartwig.actin.datamodel.clinical.treatment.Treatment
import com.hartwig.actin.datamodel.clinical.treatment.TreatmentCategory
import com.hartwig.actin.doid.TestDoidModelFactory
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class AssumeDrugTypesForUndefinedTreatmentsTest {

    private val doidModel = TestDoidModelFactory.createWithChildToParentMap(
        mapOf(DoidConstants.LUNG_ADENOCARCINOMA_DOID to DoidConstants.LUNG_NON_SMALL_CELL_CARCINOMA_DOID)
    )
    private val checkpointInhibitorMessage = UndefinedTreatmentAssumptions.CHECKPOINT_INHIBITOR_MESSAGE
    private val platinumMessage = UndefinedTreatmentAssumptions.PLATINUM_MESSAGE

    private val undefinedImmunotherapy = record(DoidConstants.LUNG_ADENOCARCINOMA_DOID, "IMMUNOTHERAPY", TreatmentCategory.IMMUNOTHERAPY)
    private val undefinedChemoImmunotherapy =
        record(DoidConstants.LUNG_ADENOCARCINOMA_DOID, chemoImmunotherapy())
    private val undefinedChemotherapy = record(DoidConstants.LUNG_ADENOCARCINOMA_DOID, "CHEMOTHERAPY", TreatmentCategory.CHEMOTHERAPY)
    private val undefinedChemoImmunotherapyOtherTumor =
        record(DoidConstants.COLORECTAL_CANCER_DOID, chemoImmunotherapy())

    private val checkpointInhibitorRule = HasHadSomeTreatmentsWithCategoryOfTypes(
        TreatmentCategory.IMMUNOTHERAPY, setOf(DrugType.IMMUNE_CHECKPOINT_INHIBITOR), 1
    )
    private val platinumRule = HasHadSomeTreatmentsWithCategoryOfTypes(
        TreatmentCategory.CHEMOTHERAPY, setOf(DrugType.PLATINUM_COMPOUND), 1
    )
    private val platinumAndCheckpointInhibitorRule = HasHadCategoryAndTypesCombinedWithOtherCategoryAndTypes(
        TreatmentCategory.CHEMOTHERAPY, setOf(DrugType.PLATINUM_COMPOUND),
        TreatmentCategory.IMMUNOTHERAPY, setOf(DrugType.IMMUNE_CHECKPOINT_INHIBITOR)
    )

    private fun wrap(function: EvaluationFunction, checkpointInhibitor: Boolean, platinum: Boolean) =
        AssumeDrugTypesForUndefinedTreatments(function, doidModel, checkpointInhibitor, platinum)

    private fun record(doid: String, treatment: Treatment): PatientRecord {
        return TumorTestFactory.withDoids(setOf(doid)).copy(
            oncologicalHistory = listOf(TreatmentTestFactory.treatmentHistoryEntry(treatments = setOf(treatment)))
        )
    }

    private fun record(doid: String, treatmentName: String, category: TreatmentCategory): PatientRecord {
        return record(doid, TreatmentTestFactory.drugTreatment(treatmentName, category, emptySet()))
    }

    private fun chemoImmunotherapy() = DrugTreatment(
        "CHEMOTHERAPY+IMMUNOTHERAPY",
        setOf(
            StandardDrug(name = "UNKNOWN_CHEMOTHERAPY_DRUG", category = TreatmentCategory.CHEMOTHERAPY, drugTypes = emptySet()),
            StandardDrug(name = "UNKNOWN_IMMUNOTHERAPY_DRUG", category = TreatmentCategory.IMMUNOTHERAPY, drugTypes = emptySet())
        )
    )

    private fun allMessages(evaluation: Evaluation) =
        (evaluation.passMessages + evaluation.warnMessages + evaluation.failMessages + evaluation.undeterminedMessages).map(Any::toString)


    @Test
    fun `Should pass checkpoint inhibitor rule with assumed message for undefined immunotherapy in NSCLC`() {
        val evaluation = wrap(checkpointInhibitorRule, true, false).evaluate(undefinedImmunotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.PASS)
        assertThat(evaluation.passMessages.map(Any::toString)).contains(checkpointInhibitorMessage)
    }

    @Test
    fun `Should pass checkpoint inhibitor rule with assumed message for undefined chemo-immunotherapy in NSCLC`() {
        val evaluation = wrap(checkpointInhibitorRule, true, false).evaluate(undefinedChemoImmunotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.PASS)
        assertThat(evaluation.passMessages.map(Any::toString)).contains(checkpointInhibitorMessage)
    }

    @Test
    fun `Should pass platinum with checkpoint inhibitor combination for undefined chemo-immunotherapy in NSCLC`() {
        val evaluation = wrap(platinumAndCheckpointInhibitorRule, true, true).evaluate(undefinedChemoImmunotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.PASS)
        assertThat(evaluation.passMessages.map(Any::toString)).contains(checkpointInhibitorMessage, platinumMessage)
    }

    @Test
    fun `Should not assume anything when tumor is not NSCLC`() {
        val evaluation = wrap(platinumAndCheckpointInhibitorRule, true, true).evaluate(undefinedChemoImmunotherapyOtherTumor)
        assertThat(evaluation.result).isNotEqualTo(EvaluationResult.PASS)
        assertThat((evaluation.passMessages + evaluation.failMessages + evaluation.undeterminedMessages).map(Any::toString))
            .doesNotContain(checkpointInhibitorMessage, platinumMessage)
    }

    @Test
    fun `Should pass platinum rule with assumed message for undefined chemo-immunotherapy in NSCLC`() {
        val evaluation = wrap(platinumRule, false, true).evaluate(undefinedChemoImmunotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.PASS)
        assertThat(evaluation.passMessages.map(Any::toString)).contains(platinumMessage)
        assertThat(allMessages(evaluation)).doesNotContain(checkpointInhibitorMessage)
    }

    @Test
    fun `Should fail platinum with checkpoint inhibitor combination for undefined immunotherapy in NSCLC without chemotherapy`() {
        val evaluation = wrap(platinumAndCheckpointInhibitorRule, true, true).evaluate(undefinedImmunotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.FAIL)
        assertThat(evaluation.failMessages.map(Any::toString)).contains(checkpointInhibitorMessage)
        assertThat(allMessages(evaluation)).doesNotContain(platinumMessage)
    }

    @Test
    fun `Should fail platinum rule for undefined immunotherapy in NSCLC and not assume platinum`() {
        val evaluation = wrap(platinumRule, false, true).evaluate(undefinedImmunotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.FAIL)
        assertThat(allMessages(evaluation)).doesNotContain(checkpointInhibitorMessage, platinumMessage)
    }

    @Test
    fun `Should fail platinum with checkpoint inhibitor combination for undefined chemotherapy in NSCLC and not assume anything`() {
        val evaluation = wrap(platinumAndCheckpointInhibitorRule, true, true).evaluate(undefinedChemotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.FAIL)
        assertThat(allMessages(evaluation)).doesNotContain(checkpointInhibitorMessage, platinumMessage)
    }

    @Test
    fun `Should fail checkpoint inhibitor rule for undefined chemotherapy in NSCLC and not assume anything`() {
        val evaluation = wrap(checkpointInhibitorRule, true, false).evaluate(undefinedChemotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.FAIL)
        assertThat(allMessages(evaluation)).doesNotContain(checkpointInhibitorMessage, platinumMessage)
    }

    @Test
    fun `Should resolve platinum rule to undetermined for undefined chemotherapy in NSCLC and not assume platinum`() {
        val evaluation = wrap(platinumRule, false, true).evaluate(undefinedChemotherapy)
        assertThat(evaluation.result).isEqualTo(EvaluationResult.UNDETERMINED)
        assertThat(allMessages(evaluation)).doesNotContain(platinumMessage)
    }
}
