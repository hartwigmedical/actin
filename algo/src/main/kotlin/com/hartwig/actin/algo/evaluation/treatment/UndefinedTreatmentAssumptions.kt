package com.hartwig.actin.algo.evaluation.treatment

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
    val PLATINUM_MESSAGE = UndefinedTreatments.assumedPlatinumMessage("chemo-immunotherapy or chemoradiation", "NSCLC")

    data class AssumedRecord(val record: PatientRecord, val messages: List<String>)

    fun assumeDrugTypes(
        record: PatientRecord, doidModel: DoidModel, assumeCheckpointInhibitor: Boolean, assumePlatinum: Boolean
    ): AssumedRecord {
        if (!DoidEvaluationFunctions.isNsclc(doidModel, record.tumor.doids)) {
            return AssumedRecord(record, emptyList())
        }

        var history = record.oncologicalHistory
        val messages = mutableListOf<String>()

        if (assumeCheckpointInhibitor) {
            val assumedHistory = history.mapDrugTreatments { _, treatment ->
                if (treatment.name in setOf(UndefinedTreatments.IMMUNOTHERAPY, UndefinedTreatments.CHEMO_IMMUNOTHERAPY)) {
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
                    treatment.name == UndefinedTreatments.CHEMOTHERAPY && UndefinedTreatments.isUndefinedChemoradiation(entry)
                if (treatment.name == UndefinedTreatments.CHEMO_IMMUNOTHERAPY || isUndefinedChemoradiation) {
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
