package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.characteristics.CupPrediction
import com.hartwig.actin.datamodel.molecular.characteristics.CuppaMode
import com.hartwig.actin.datamodel.molecular.characteristics.HomologousRecombination
import com.hartwig.actin.datamodel.molecular.characteristics.HomologousRecombinationType
import com.hartwig.actin.datamodel.molecular.characteristics.MicrosatelliteStability
import com.hartwig.actin.datamodel.molecular.characteristics.MolecularCharacteristics
import com.hartwig.actin.datamodel.molecular.characteristics.PredictedTumorOrigin
import com.hartwig.actin.datamodel.molecular.characteristics.TumorMutationalBurden
import com.hartwig.actin.datamodel.molecular.characteristics.TumorMutationalLoad
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.FindingRecord
import kotlin.math.roundToInt
import com.hartwig.findings.datamodel.HomologousRecombination as FindingsHomologousRecombination
import com.hartwig.findings.datamodel.MicrosatelliteStability as FindingsMicrosatelliteStability
import com.hartwig.findings.datamodel.PredictedTumorOrigin as FindingsPredictedTumorOrigin
import com.hartwig.findings.datamodel.TumorMutationalBurden as FindingsTumorMutationalBurden
import com.hartwig.findings.datamodel.TumorMutationalLoad as FindingsTumorMutationalLoad

object CharacteristicsExtraction {

    fun extract(record: FindingRecord): MolecularCharacteristics {
        return MolecularCharacteristics(
            purity = record.purityPloidyFit.purity,
            ploidy = record.purityPloidyFit.ploidy,
            predictedTumorOrigin = record.predictedTumorOrigin.finding?.let(::determinePredictedTumorOrigin),
            microsatelliteStability = record.microsatelliteStability.finding?.let(::determineMicrosatelliteStability),
            homologousRecombination = record.homologousRecombination.finding?.let(::determineHomologousRecombination),
            tumorMutationalBurden = record.tumorMutationalBurden.finding?.let(::determineTumorMutationalBurden),
            tumorMutationalLoad = record.tumorMutationalLoad.finding?.let(::determineTumorMutationalLoad)
        )
    }

    private fun determinePredictedTumorOrigin(predictedTumorOrigin: FindingsPredictedTumorOrigin): PredictedTumorOrigin {
        val cuppaMode = when (predictedTumorOrigin.mode) {
            FindingsPredictedTumorOrigin.CuppaMode.WGS -> CuppaMode.WGS
            FindingsPredictedTumorOrigin.CuppaMode.WGTS -> CuppaMode.WGTS
        }
        return PredictedTumorOrigin(predictions = predictedTumorOrigin.predictions.map { determineCupPrediction(it, cuppaMode) })
    }

    private fun determineCupPrediction(prediction: FindingsPredictedTumorOrigin.Prediction, cuppaMode: CuppaMode): CupPrediction {
        return CupPrediction(
            cancerType = prediction.cancerType,
            likelihood = prediction.likelihood,
            snvPairwiseClassifier = prediction.snvPairwiseClassifier ?: throw missingClassifierException(prediction),
            genomicPositionClassifier = prediction.genomicPositionClassifier ?: throw missingClassifierException(prediction),
            featureClassifier = prediction.featureClassifier ?: throw missingClassifierException(prediction),
            expressionPairWiseClassifier = prediction.expressionPairwiseClassifier,
            altSjCohortClassifier = prediction.altSjCohortClassifier,
            cuppaMode = cuppaMode
        )
    }

    private fun missingClassifierException(prediction: FindingsPredictedTumorOrigin.Prediction): IllegalStateException {
        return IllegalStateException("CUPPA classifiers are not supposed to be missing at this point in cuppa prediction: $prediction")
    }

    private fun determineMicrosatelliteStability(microsatelliteStability: FindingsMicrosatelliteStability): MicrosatelliteStability {
        return MicrosatelliteStability(
            microsatelliteIndelsPerMb = microsatelliteStability.indelsPerMb.value,
            isUnstable = when (microsatelliteStability.status) {
                FindingsMicrosatelliteStability.Status.MSI -> true
                FindingsMicrosatelliteStability.Status.MSS -> false
            },
            evidence = ExtractionUtil.noEvidence()
        )
    }

    private fun determineHomologousRecombination(homologousRecombination: FindingsHomologousRecombination): HomologousRecombination? {
        val prediction = homologousRecombination.predictions[FindingsHomologousRecombination.HrdCancerType.PAN_CANCER] ?: return null
        val isDeficient = when (prediction.status) {
            FindingsHomologousRecombination.Status.HR_DEFICIENT -> true
            FindingsHomologousRecombination.Status.HR_PROFICIENT -> false
            FindingsHomologousRecombination.Status.UNDETERMINED -> return null
        }

        return HomologousRecombination(
            isDeficient = isDeficient,
            score = prediction.hrdProbability.value,
            type = determineHomologousRecombinationType(prediction.hrdType),
            brca1Value = prediction.brca1Probability,
            brca2Value = prediction.brca2Probability,
            evidence = ExtractionUtil.noEvidence()
        )
    }

    private fun determineHomologousRecombinationType(hrdType: FindingsHomologousRecombination.HrdType?): HomologousRecombinationType {
        return when (hrdType) {
            FindingsHomologousRecombination.HrdType.BRACA1_TYPE -> HomologousRecombinationType.BRCA1_TYPE
            FindingsHomologousRecombination.HrdType.BRACA2_TYPE -> HomologousRecombinationType.BRCA2_TYPE
            FindingsHomologousRecombination.HrdType.CANNOT_BE_DETERMINED -> HomologousRecombinationType.CANNOT_BE_DETERMINED
            null -> HomologousRecombinationType.NONE
        }
    }

    private fun determineTumorMutationalBurden(tumorMutationalBurden: FindingsTumorMutationalBurden): TumorMutationalBurden {
        return TumorMutationalBurden(
            score = tumorMutationalBurden.burdenPerMb.value,
            isHigh = when (tumorMutationalBurden.status) {
                FindingsTumorMutationalBurden.Status.HIGH -> true
                FindingsTumorMutationalBurden.Status.LOW -> false
            },
            evidence = ExtractionUtil.noEvidence()
        )
    }

    private fun determineTumorMutationalLoad(tumorMutationalLoad: FindingsTumorMutationalLoad): TumorMutationalLoad {
        return TumorMutationalLoad(
            score = tumorMutationalLoad.load.value.roundToInt(),
            isHigh = when (tumorMutationalLoad.status) {
                FindingsTumorMutationalLoad.Status.HIGH -> true
                FindingsTumorMutationalLoad.Status.LOW -> false
            },
            evidence = ExtractionUtil.noEvidence()
        )
    }
}
