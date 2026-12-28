package com.hartwig.actin.algo.evaluation.treatment

import com.hartwig.actin.algo.evaluation.EvaluationFunction
import com.hartwig.actin.datamodel.PatientRecord
import com.hartwig.actin.datamodel.algo.Evaluation
import com.hartwig.actin.datamodel.algo.EvaluationResult
import com.hartwig.actin.datamodel.algo.StaticMessage
import com.hartwig.actin.datamodel.clinical.treatment.DrugType
import com.hartwig.actin.datamodel.trial.EligibilityFunction
import com.hartwig.actin.datamodel.trial.ManyTreatmentTypesParameter
import com.hartwig.actin.datamodel.trial.TreatmentCategoryOrTypeParameter
import com.hartwig.actin.datamodel.trial.TreatmentTypeParameter
import com.hartwig.actin.doid.DoidModel

class AssumeDrugTypesForUndefinedTreatments(
    private val function: EvaluationFunction,
    private val doidModel: DoidModel,
    private val assumeImmuneCheckpointInhibitor: Boolean,
    private val assumePlatinum: Boolean
) : EvaluationFunction {

    override fun evaluate(record: PatientRecord): Evaluation {
        val (assumedRecord, messages) =
            UndefinedTreatmentAssumptions.assumeDrugTypes(
                record,
                doidModel,
                assumeImmuneCheckpointInhibitor,
                assumePlatinum
            )
        if (messages.isEmpty()) {
            return function.evaluate(record)
        }

        val evaluation = function.evaluate(assumedRecord)
        val extraMessages = messages.map(::StaticMessage)
        return when (evaluation.result) {
            EvaluationResult.PASS -> evaluation.copy(passMessages = evaluation.passMessages + extraMessages)
            EvaluationResult.WARN -> evaluation.copy(warnMessages = evaluation.warnMessages + extraMessages)
            EvaluationResult.UNDETERMINED -> evaluation.copy(undeterminedMessages = evaluation.undeterminedMessages + extraMessages)
            EvaluationResult.FAIL -> evaluation.copy(failMessages = evaluation.failMessages + extraMessages)
            else -> evaluation
        }
    }

    companion object {
        fun wrapIfApplicable(
            evaluationFunction: EvaluationFunction,
            function: EligibilityFunction,
            doidModel: DoidModel
        ): EvaluationFunction {
            val checkpointInhibitor = requestsDrugType(function, DrugType.IMMUNE_CHECKPOINT_INHIBITOR)
            val platinum = requestsDrugType(function, DrugType.PLATINUM_COMPOUND)
            return if (checkpointInhibitor || platinum) {
                AssumeDrugTypesForUndefinedTreatments(evaluationFunction, doidModel, checkpointInhibitor, platinum)
            } else evaluationFunction
        }

        fun requestsDrugType(function: EligibilityFunction, target: DrugType): Boolean {
            return function.parameters.any { parameter ->
                when (parameter) {
                    is ManyTreatmentTypesParameter -> target in parameter.value
                    is TreatmentTypeParameter -> parameter.value == target
                    is TreatmentCategoryOrTypeParameter -> parameter.value.type == target
                    else -> false
                }
            }
        }
    }
}
