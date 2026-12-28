package com.hartwig.actin.algo.evaluation.treatment

import com.hartwig.actin.algo.doid.DoidConstants
import com.hartwig.actin.algo.evaluation.tumor.DoidEvaluationFunctions
import com.hartwig.actin.datamodel.PatientRecord
import com.hartwig.actin.datamodel.clinical.treatment.Treatment
import com.hartwig.actin.datamodel.clinical.treatment.history.TreatmentHistoryEntry
import com.hartwig.actin.doid.DoidModel

object UndefinedTreatments {

    const val CHEMOTHERAPY = "CHEMOTHERAPY"
    const val RADIOTHERAPY = "RADIOTHERAPY"
    const val IMMUNOTHERAPY = "IMMUNOTHERAPY"
    const val CHEMO_IMMUNOTHERAPY = "CHEMOTHERAPY+IMMUNOTHERAPY"

    fun isUndefinedChemoradiation(entry: TreatmentHistoryEntry): Boolean = hasAllTreatments(entry, setOf(CHEMOTHERAPY, RADIOTHERAPY))

    fun hasAllTreatments(entry: TreatmentHistoryEntry, treatmentNames: Set<String>): Boolean =
        entry.treatments.map(Treatment::name).containsAll(treatmentNames)

    fun isNsclc(record: PatientRecord, doidModel: DoidModel): Boolean =
        DoidEvaluationFunctions.isOfDoidType(doidModel, record.tumor.doids, DoidConstants.LUNG_NON_SMALL_CELL_CARCINOMA_DOID)

    fun assumedPlatinumMessage(treatmentType: String, cancerType: String): String =
        "Undefined $treatmentType for $cancerType based on provided treatments - assumed platinum-based"
}
