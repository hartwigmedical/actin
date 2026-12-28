package com.hartwig.actin.algo.evaluation.treatment

import com.hartwig.actin.algo.doid.DoidConstants
import com.hartwig.actin.algo.evaluation.tumor.DoidEvaluationFunctions
import com.hartwig.actin.datamodel.PatientRecord
import com.hartwig.actin.datamodel.clinical.treatment.DrugTreatment
import com.hartwig.actin.datamodel.clinical.treatment.DrugType
import com.hartwig.actin.datamodel.clinical.treatment.TreatmentCategory
import com.hartwig.actin.datamodel.clinical.treatment.history.TreatmentHistoryEntry
import com.hartwig.actin.doid.DoidModel

object UndefinedTreatmentAssumptions {

    const val CHECKPOINT_INHIBITOR_MESSAGE =
        "Undefined immunotherapy or chemo-immunotherapy for NSCLC based on provided treatments - assumed immune checkpoint inhibitor"
    const val PLATINUM_MESSAGE =
        "Undefined chemo-immunotherapy or chemoradiation for NSCLC based on provided treatments - assumed platinum-based"

    private const val UNDEFINED_IMMUNOTHERAPY_NAME = "IMMUNOTHERAPY"
    private const val UNDEFINED_CHEMO_IMMUNOTHERAPY_NAME = "CHEMOTHERAPY+IMMUNOTHERAPY"
    private const val UNDEFINED_CHEMO_NAME = "CHEMOTHERAPY"
    private const val UNDEFINED_RADIOTHERAPY_NAME = "RADIOTHERAPY"

    data class AssumedRecord(val record: PatientRecord, val messages: List<String>)

    fun assumeDrugTypes(
        record: PatientRecord, doidModel: DoidModel, assumeCheckpointInhibitor: Boolean, assumePlatinum: Boolean
    ): AssumedRecord {
        if (!DoidEvaluationFunctions.isOfDoidType(
                doidModel,
                record.tumor.doids,
                DoidConstants.LUNG_NON_SMALL_CELL_CARCINOMA_DOID
            )
        ) {
            return AssumedRecord(record, emptyList())
        }

        var history = record.oncologicalHistory
        val messages = mutableListOf<String>()

        if (assumeCheckpointInhibitor) {
            val assumedHistory = history.mapDrugTreatments { _, treatment ->
                if (treatment.name in setOf(UNDEFINED_IMMUNOTHERAPY_NAME, UNDEFINED_CHEMO_IMMUNOTHERAPY_NAME)) {
                    treatment.withDrugType(TreatmentCategory.IMMUNOTHERAPY, DrugType.IMMUNE_CHECKPOINT_INHIBITOR)
                } else treatment
            }
            if (assumedHistory != history) {
                history = assumedHistory
                messages.add(CHECKPOINT_INHIBITOR_MESSAGE)
            }
        }

        if (assumePlatinum) {
            val assumedHistory = history.mapDrugTreatments { entry, treatment ->
                val isUndefinedChemoradiation =
                    treatment.name == UNDEFINED_CHEMO_NAME && entry.treatments.any { it.name == UNDEFINED_RADIOTHERAPY_NAME }
                if (treatment.name == UNDEFINED_CHEMO_IMMUNOTHERAPY_NAME || isUndefinedChemoradiation) {
                    treatment.withDrugType(TreatmentCategory.CHEMOTHERAPY, DrugType.PLATINUM_COMPOUND)
                } else treatment
            }
            if (assumedHistory != history) {
                history = assumedHistory
                messages.add(PLATINUM_MESSAGE)
            }
        }

        return if (messages.isEmpty()) AssumedRecord(record, emptyList()) else AssumedRecord(
            record.copy(
                oncologicalHistory = history
            ), messages
        )
    }

    private fun List<TreatmentHistoryEntry>.mapDrugTreatments(
        transform: (TreatmentHistoryEntry, DrugTreatment) -> DrugTreatment
    ): List<TreatmentHistoryEntry> {
        return map { entry ->
            entry.copy(treatments = entry.treatments.map { treatment ->
                if (treatment is DrugTreatment) transform(entry, treatment) else treatment
            }.toSet())
        }
    }

    private fun DrugTreatment.withDrugType(category: TreatmentCategory, type: DrugType): DrugTreatment {
        return copy(drugs = drugs.map { drug ->
            if (drug.category == category && type !in drug.drugTypes) drug.copy(drugTypes = drug.drugTypes + type)
            else drug
        }.toSet())
    }
}
