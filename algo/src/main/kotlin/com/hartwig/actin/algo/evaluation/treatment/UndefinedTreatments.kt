package com.hartwig.actin.algo.evaluation.treatment

import com.hartwig.actin.datamodel.clinical.treatment.Treatment
import com.hartwig.actin.datamodel.clinical.treatment.history.TreatmentHistoryEntry

object UndefinedTreatments {

    const val CHEMOTHERAPY = "CHEMOTHERAPY"
    const val RADIOTHERAPY = "RADIOTHERAPY"
    const val IMMUNOTHERAPY = "IMMUNOTHERAPY"
    const val CHEMO_IMMUNOTHERAPY = "CHEMOTHERAPY+IMMUNOTHERAPY"

    fun isUndefinedChemoradiation(entry: TreatmentHistoryEntry): Boolean = hasAllTreatments(entry, setOf(CHEMOTHERAPY, RADIOTHERAPY))

    fun hasAllTreatments(entry: TreatmentHistoryEntry, treatmentNames: Set<String>): Boolean =
        entry.treatments.map(Treatment::name).containsAll(treatmentNames)

    fun assumedPlatinumMessage(treatmentType: String, cancerType: String): String =
        "Undefined $treatmentType for $cancerType based on provided treatments - assumed platinum-based"
}
