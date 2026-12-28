package com.hartwig.actin.algo.evaluation.treatment

import com.hartwig.actin.algo.doid.DoidConstants
import com.hartwig.actin.algo.evaluation.EvaluationFactory
import com.hartwig.actin.algo.evaluation.EvaluationFunction
import com.hartwig.actin.algo.evaluation.tumor.DoidEvaluationFunctions
import com.hartwig.actin.datamodel.PatientRecord
import com.hartwig.actin.datamodel.algo.Evaluation
import com.hartwig.actin.doid.DoidModel

class HasReceivedPlatinumBasedDoublet(private val doidModel: DoidModel) : EvaluationFunction {

    override fun evaluate(record: PatientRecord): Evaluation {
        val message = "platinum based doublet chemotherapy in provided treatments"
        val treatmentHistoryAnalysis = TreatmentHistoryAnalysis.create(record)
        val isNsclc = DoidEvaluationFunctions.isNsclc(doidModel, record.tumor.doids)
        val isGynaecologicalCancer =
            DoidEvaluationFunctions.isOfDoidType(doidModel, record.tumor.doids, DoidConstants.FEMALE_REPRODUCTIVE_ORGAN_CANCER_DOID)
        val undefinedPlatinumInCancerMessage = UndefinedTreatments::assumedPlatinumMessage

        return when {
            treatmentHistoryAnalysis.receivedPlatinumDoublet() -> {
                EvaluationFactory.pass(message)
            }

            isNsclc && treatmentHistoryAnalysis.receivedUndefinedChemoradiation() -> {
                EvaluationFactory.pass(undefinedPlatinumInCancerMessage("chemoradiation", "NSCLC"))
            }

            isNsclc && treatmentHistoryAnalysis.receivedUndefinedChemoImmunotherapy() -> {
                EvaluationFactory.pass(undefinedPlatinumInCancerMessage("chemo-immunotherapy", "NSCLC"))
            }

            isGynaecologicalCancer && treatmentHistoryAnalysis.receivedUndefinedChemotherapy() -> {
                EvaluationFactory.pass(undefinedPlatinumInCancerMessage("chemotherapy", "gynaecological cancer"))
            }

            treatmentHistoryAnalysis.receivedPlatinumTripletOrAbove() -> {
                EvaluationFactory.warn("Platinum chemotherapy combination in provided treatments but not in doublet (more than 2 drugs combined)")
            }

            else -> {
                EvaluationFactory.fail("No $message")
            }
        }
    }
}
