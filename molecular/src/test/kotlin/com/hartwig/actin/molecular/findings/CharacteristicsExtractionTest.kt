package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.characteristics.CupPrediction
import com.hartwig.actin.datamodel.molecular.characteristics.CuppaMode
import com.hartwig.actin.datamodel.molecular.characteristics.HomologousRecombinationType
import com.hartwig.findings.datamodel.HomologousRecombination
import com.hartwig.findings.datamodel.MicrosatelliteStability
import com.hartwig.findings.datamodel.PredictedTumorOrigin
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.ThresholdValue
import com.hartwig.findings.datamodel.TumorMutationalBurden
import com.hartwig.findings.datamodel.TumorMutationalLoad
import com.hartwig.findings.datamodel.finding.FindingStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

class CharacteristicsExtractionTest {

    private val minimalRecord = TestFindingsFactory.createMinimalFindingRecord()

    private val prediction = TestFindingsFactory.createMinimalPredictedTumorOriginPrediction().copy(
        cancerType = "Melanoma",
        likelihood = 0.9,
        snvPairwiseClassifier = 0.1,
        genomicPositionClassifier = 0.2,
        featureClassifier = 0.3,
        altSjCohortClassifier = 0.4,
        expressionPairwiseClassifier = 0.5
    )

    private val hrdPrediction = TestFindingsFactory.createMinimalHomologousRecombinationPrediction().copy(
        status = HomologousRecombination.Status.HR_DEFICIENT,
        hrdProbability = ThresholdValue(0.95, 0.5),
        hrdType = HomologousRecombination.HrdType.BRACA2_TYPE,
        brca1Probability = 0.05,
        brca2Probability = 0.9
    )

    @Test
    fun `Should extract purity and ploidy`() {
        val record = minimalRecord.copy(purityPloidyFit = minimalRecord.purityPloidyFit.copy(purity = 0.98, ploidy = 3.1))
        val characteristics = CharacteristicsExtraction.extract(record)
        assertThat(characteristics.purity).isEqualTo(0.98)
        assertThat(characteristics.ploidy).isEqualTo(3.1)
    }

    @Test
    fun `Should extract predicted tumor origin`() {
        val record = minimalRecord.copy(predictedTumorOrigin = item(createPredictedTumorOrigin(PredictedTumorOrigin.CuppaMode.WGS)))
        assertThat(CharacteristicsExtraction.extract(record).predictedTumorOrigin?.predictions).containsExactly(
            CupPrediction(
                cancerType = "Melanoma",
                likelihood = 0.9,
                snvPairwiseClassifier = 0.1,
                genomicPositionClassifier = 0.2,
                featureClassifier = 0.3,
                expressionPairWiseClassifier = 0.5,
                altSjCohortClassifier = 0.4,
                cuppaMode = CuppaMode.WGS
            )
        )
    }

    @Test
    fun `Should extract predicted tumor origin in WGTS mode`() {
        val record = minimalRecord.copy(predictedTumorOrigin = item(createPredictedTumorOrigin(PredictedTumorOrigin.CuppaMode.WGTS)))
        val predictions = CharacteristicsExtraction.extract(record).predictedTumorOrigin?.predictions
        assertThat(predictions?.single()?.cuppaMode).isEqualTo(CuppaMode.WGTS)
    }

    @Test
    fun `Should throw exception when a required CUPPA classifier is missing`() {
        val incompletePredictions = listOf(
            prediction.copy(snvPairwiseClassifier = null),
            prediction.copy(genomicPositionClassifier = null),
            prediction.copy(featureClassifier = null)
        )
        incompletePredictions.forEach { incompletePrediction ->
            val origin = createPredictedTumorOrigin(PredictedTumorOrigin.CuppaMode.WGS).copy(predictions = listOf(incompletePrediction))
            val record = minimalRecord.copy(predictedTumorOrigin = item(origin))
            assertThatIllegalStateException().isThrownBy { CharacteristicsExtraction.extract(record) }
        }
    }

    @Test
    fun `Should not extract characteristics that are not available`() {
        val record = minimalRecord.copy(
            predictedTumorOrigin = item<PredictedTumorOrigin>(null),
            microsatelliteStability = item<MicrosatelliteStability>(null),
            homologousRecombination = item<HomologousRecombination>(null),
            tumorMutationalBurden = item<TumorMutationalBurden>(null),
            tumorMutationalLoad = item<TumorMutationalLoad>(null)
        )
        val characteristics = CharacteristicsExtraction.extract(record)
        assertThat(characteristics.predictedTumorOrigin).isNull()
        assertThat(characteristics.microsatelliteStability).isNull()
        assertThat(characteristics.homologousRecombination).isNull()
        assertThat(characteristics.tumorMutationalBurden).isNull()
        assertThat(characteristics.tumorMutationalLoad).isNull()
    }

    @Test
    fun `Should interpret all microsatellite stability states`() {
        val unstable = TestFindingsFactory.createMinimalMicrosatelliteStability().copy(
            status = MicrosatelliteStability.Status.MSI,
            indelsPerMb = ThresholdValue(4.5, 4.0)
        )
        val unstableCharacteristics = CharacteristicsExtraction.extract(minimalRecord.copy(microsatelliteStability = item(unstable)))
        assertThat(unstableCharacteristics.microsatelliteStability?.isUnstable).isTrue
        assertThat(unstableCharacteristics.microsatelliteStability?.microsatelliteIndelsPerMb).isEqualTo(4.5)

        val stable = unstable.copy(status = MicrosatelliteStability.Status.MSS)
        val stableCharacteristics = CharacteristicsExtraction.extract(minimalRecord.copy(microsatelliteStability = item(stable)))
        assertThat(stableCharacteristics.microsatelliteStability?.isUnstable).isFalse
    }

    @Test
    fun `Should interpret deficient homologous recombination`() {
        val record = minimalRecord.copy(homologousRecombination = item(createHomologousRecombination(hrdPrediction)))
        val homologousRecombination = CharacteristicsExtraction.extract(record).homologousRecombination!!
        assertThat(homologousRecombination.isDeficient).isTrue
        assertThat(homologousRecombination.score).isEqualTo(0.95)
        assertThat(homologousRecombination.type).isEqualTo(HomologousRecombinationType.BRCA2_TYPE)
        assertThat(homologousRecombination.brca1Value).isEqualTo(0.05)
        assertThat(homologousRecombination.brca2Value).isEqualTo(0.9)
    }

    @Test
    fun `Should interpret proficient homologous recombination`() {
        val proficient = hrdPrediction.copy(status = HomologousRecombination.Status.HR_PROFICIENT)
        val record = minimalRecord.copy(homologousRecombination = item(createHomologousRecombination(proficient)))
        assertThat(CharacteristicsExtraction.extract(record).homologousRecombination?.isDeficient).isFalse
    }

    @Test
    fun `Should not extract homologous recombination for undetermined status`() {
        val undetermined = hrdPrediction.copy(status = HomologousRecombination.Status.UNDETERMINED)
        val record = minimalRecord.copy(homologousRecombination = item(createHomologousRecombination(undetermined)))
        assertThat(CharacteristicsExtraction.extract(record).homologousRecombination).isNull()
    }

    @Test
    fun `Should not extract homologous recombination without pan-cancer prediction`() {
        val breastPrediction = hrdPrediction.copy(cancerType = HomologousRecombination.HrdCancerType.BREAST)
        val breastOnly = TestFindingsFactory.createMinimalHomologousRecombination()
            .copy(predictions = sortedMapOf(HomologousRecombination.HrdCancerType.BREAST to breastPrediction))
        val record = minimalRecord.copy(homologousRecombination = item(breastOnly))
        assertThat(CharacteristicsExtraction.extract(record).homologousRecombination).isNull()
    }

    @Test
    fun `Should determine homologous recombination type for all HRD types`() {
        val expected = mapOf(
            HomologousRecombination.HrdType.BRACA1_TYPE to HomologousRecombinationType.BRCA1_TYPE,
            HomologousRecombination.HrdType.BRACA2_TYPE to HomologousRecombinationType.BRCA2_TYPE,
            HomologousRecombination.HrdType.CANNOT_BE_DETERMINED to HomologousRecombinationType.CANNOT_BE_DETERMINED,
            null to HomologousRecombinationType.NONE
        )
        expected.forEach { (hrdType, type) ->
            val homologousRecombination = createHomologousRecombination(hrdPrediction.copy(hrdType = hrdType))
            val record = minimalRecord.copy(homologousRecombination = item(homologousRecombination))
            assertThat(CharacteristicsExtraction.extract(record).homologousRecombination?.type).isEqualTo(type)
        }
    }

    @Test
    fun `Should interpret all tumor mutational burden states`() {
        val high = TestFindingsFactory.createMinimalTumorMutationalBurden().copy(
            status = TumorMutationalBurden.Status.HIGH,
            burdenPerMb = ThresholdValue(14.3, 10.0)
        )
        val highCharacteristics = CharacteristicsExtraction.extract(minimalRecord.copy(tumorMutationalBurden = item(high)))
        assertThat(highCharacteristics.tumorMutationalBurden?.isHigh).isTrue
        assertThat(highCharacteristics.tumorMutationalBurden?.score).isEqualTo(14.3)

        val low = high.copy(status = TumorMutationalBurden.Status.LOW)
        val lowCharacteristics = CharacteristicsExtraction.extract(minimalRecord.copy(tumorMutationalBurden = item(low)))
        assertThat(lowCharacteristics.tumorMutationalBurden?.isHigh).isFalse
    }

    @Test
    fun `Should interpret all tumor mutational load states`() {
        val high = TestFindingsFactory.createMinimalTumorMutationalLoad().copy(
            status = TumorMutationalLoad.Status.HIGH,
            load = ThresholdValue(192.0, 140.0)
        )
        val highCharacteristics = CharacteristicsExtraction.extract(minimalRecord.copy(tumorMutationalLoad = item(high)))
        assertThat(highCharacteristics.tumorMutationalLoad?.isHigh).isTrue
        assertThat(highCharacteristics.tumorMutationalLoad?.score).isEqualTo(192)

        val low = high.copy(status = TumorMutationalLoad.Status.LOW)
        val lowCharacteristics = CharacteristicsExtraction.extract(minimalRecord.copy(tumorMutationalLoad = item(low)))
        assertThat(lowCharacteristics.tumorMutationalLoad?.isHigh).isFalse
    }

    private fun <T> item(finding: T?) = TestFindingFactory.buildFindingItem(FindingStatus.Status.OK, finding)

    private fun createPredictedTumorOrigin(mode: PredictedTumorOrigin.CuppaMode): PredictedTumorOrigin {
        return TestFindingsFactory.createMinimalPredictedTumorOrigin().copy(mode = mode, predictions = listOf(prediction))
    }

    private fun createHomologousRecombination(prediction: HomologousRecombination.Prediction): HomologousRecombination {
        return TestFindingsFactory.createMinimalHomologousRecombination()
            .copy(predictions = sortedMapOf(HomologousRecombination.HrdCancerType.PAN_CANCER to prediction))
    }
}
