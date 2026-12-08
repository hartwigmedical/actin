package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.characteristics.CupPrediction
import com.hartwig.actin.datamodel.molecular.characteristics.CuppaMode
import com.hartwig.actin.datamodel.molecular.characteristics.HomologousRecombinationType
import com.hartwig.findings.datamodel.FindingRecordBuilder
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

    private val prediction = TestFindingFactory.predictedTumorOriginPredictionBuilder()
        .cancerType("Melanoma")
        .likelihood(0.9)
        .snvPairwiseClassifier(0.1)
        .genomicPositionClassifier(0.2)
        .featureClassifier(0.3)
        .altSjCohortClassifier(0.4)
        .expressionPairwiseClassifier(0.5)
        .build()

    private val hrdPrediction = TestFindingFactory.homologousRecombinationPredictionBuilder()
        .status(HomologousRecombination.Status.HR_DEFICIENT)
        .hrdProbability(ThresholdValue(0.95, 0.5))
        .hrdType(HomologousRecombination.HrdType.BRACA2_TYPE)
        .brca1Probability(0.05)
        .brca2Probability(0.9)
        .build()

    @Test
    fun `Should extract purity and ploidy`() {
        val characteristics = extract {
            purityPloidyFit(TestFindingFactory.purityPloidyFitBuilder().purity(0.98).ploidy(3.1).build())
        }
        assertThat(characteristics.purity).isEqualTo(0.98)
        assertThat(characteristics.ploidy).isEqualTo(3.1)
    }

    @Test
    fun `Should extract predicted tumor origin`() {
        val characteristics = extract { predictedTumorOrigin(item(createPredictedTumorOrigin(PredictedTumorOrigin.CuppaMode.WGS))) }
        assertThat(characteristics.predictedTumorOrigin?.predictions).containsExactly(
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
        val characteristics = extract { predictedTumorOrigin(item(createPredictedTumorOrigin(PredictedTumorOrigin.CuppaMode.WGTS))) }
        assertThat(characteristics.predictedTumorOrigin?.predictions?.single()?.cuppaMode).isEqualTo(CuppaMode.WGTS)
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
            assertThatIllegalStateException().isThrownBy { extract { predictedTumorOrigin(item(origin)) } }
        }
    }

    @Test
    fun `Should not extract characteristics that are not available`() {
        val characteristics = extract {
            predictedTumorOrigin(item<PredictedTumorOrigin>(null))
            microsatelliteStability(item<MicrosatelliteStability>(null))
            homologousRecombination(item<HomologousRecombination>(null))
            tumorMutationalBurden(item<TumorMutationalBurden>(null))
            tumorMutationalLoad(item<TumorMutationalLoad>(null))
        }
        assertThat(characteristics.predictedTumorOrigin).isNull()
        assertThat(characteristics.microsatelliteStability).isNull()
        assertThat(characteristics.homologousRecombination).isNull()
        assertThat(characteristics.tumorMutationalBurden).isNull()
        assertThat(characteristics.tumorMutationalLoad).isNull()
    }

    @Test
    fun `Should interpret all microsatellite stability states`() {
        val unstable = TestFindingFactory.microsatelliteStabilityBuilder()
            .status(MicrosatelliteStability.Status.MSI)
            .indelsPerMb(ThresholdValue(4.5, 4.0))
            .build()
        val unstableCharacteristics = extract { microsatelliteStability(item(unstable)) }
        assertThat(unstableCharacteristics.microsatelliteStability?.isUnstable).isTrue
        assertThat(unstableCharacteristics.microsatelliteStability?.microsatelliteIndelsPerMb).isEqualTo(4.5)

        val stable = unstable.copy(status = MicrosatelliteStability.Status.MSS)
        assertThat(extract { microsatelliteStability(item(stable)) }.microsatelliteStability?.isUnstable).isFalse
    }

    @Test
    fun `Should interpret deficient homologous recombination`() {
        val homologousRecombination = extract { homologousRecombination(item(createHomologousRecombination(hrdPrediction))) }
            .homologousRecombination!!
        assertThat(homologousRecombination.isDeficient).isTrue
        assertThat(homologousRecombination.score).isEqualTo(0.95)
        assertThat(homologousRecombination.type).isEqualTo(HomologousRecombinationType.BRCA2_TYPE)
        assertThat(homologousRecombination.brca1Value).isEqualTo(0.05)
        assertThat(homologousRecombination.brca2Value).isEqualTo(0.9)
    }

    @Test
    fun `Should interpret proficient homologous recombination`() {
        val proficient = hrdPrediction.copy(status = HomologousRecombination.Status.HR_PROFICIENT)
        val characteristics = extract { homologousRecombination(item(createHomologousRecombination(proficient))) }
        assertThat(characteristics.homologousRecombination?.isDeficient).isFalse
    }

    @Test
    fun `Should not extract homologous recombination for undetermined status`() {
        val undetermined = hrdPrediction.copy(status = HomologousRecombination.Status.UNDETERMINED)
        assertThat(extract { homologousRecombination(item(createHomologousRecombination(undetermined))) }.homologousRecombination).isNull()
    }

    @Test
    fun `Should not extract homologous recombination without pan-cancer prediction`() {
        val breastPrediction = hrdPrediction.copy(cancerType = HomologousRecombination.HrdCancerType.BREAST)
        val breastOnly = TestFindingFactory.homologousRecombinationBuilder()
            .predictions(sortedMapOf(HomologousRecombination.HrdCancerType.BREAST to breastPrediction))
            .build()
        assertThat(extract { homologousRecombination(item(breastOnly)) }.homologousRecombination).isNull()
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
            val characteristics = extract { homologousRecombination(item(createHomologousRecombination(hrdPrediction.copy(hrdType = hrdType)))) }
            assertThat(characteristics.homologousRecombination?.type).isEqualTo(type)
        }
    }

    @Test
    fun `Should interpret all tumor mutational burden states`() {
        val high = TestFindingFactory.tumorMutationalBurdenBuilder()
            .status(TumorMutationalBurden.Status.HIGH)
            .burdenPerMb(ThresholdValue(14.3, 10.0))
            .build()
        val highCharacteristics = extract { tumorMutationalBurden(item(high)) }
        assertThat(highCharacteristics.tumorMutationalBurden?.isHigh).isTrue
        assertThat(highCharacteristics.tumorMutationalBurden?.score).isEqualTo(14.3)

        val low = high.copy(status = TumorMutationalBurden.Status.LOW)
        assertThat(extract { tumorMutationalBurden(item(low)) }.tumorMutationalBurden?.isHigh).isFalse
    }

    @Test
    fun `Should interpret all tumor mutational load states`() {
        val high = TestFindingFactory.tumorMutationalLoadBuilder()
            .status(TumorMutationalLoad.Status.HIGH)
            .load(ThresholdValue(192.0, 140.0))
            .build()
        val highCharacteristics = extract { tumorMutationalLoad(item(high)) }
        assertThat(highCharacteristics.tumorMutationalLoad?.isHigh).isTrue
        assertThat(highCharacteristics.tumorMutationalLoad?.score).isEqualTo(192)

        val low = high.copy(status = TumorMutationalLoad.Status.LOW)
        assertThat(extract { tumorMutationalLoad(item(low)) }.tumorMutationalLoad?.isHigh).isFalse
    }

    private fun extract(configure: FindingRecordBuilder.() -> Unit) =
        CharacteristicsExtraction.extract(TestFindingsFactory.minimalFindingRecordBuilder().apply(configure).build())

    private fun <T> item(finding: T?) = TestFindingFactory.buildFindingItem(FindingStatus.Status.OK, finding)

    private fun createPredictedTumorOrigin(mode: PredictedTumorOrigin.CuppaMode): PredictedTumorOrigin {
        return TestFindingFactory.predictedTumorOriginBuilder().mode(mode).predictions(listOf(prediction)).build()
    }

    private fun createHomologousRecombination(prediction: HomologousRecombination.Prediction): HomologousRecombination {
        return TestFindingFactory.homologousRecombinationBuilder()
            .predictions(sortedMapOf(HomologousRecombination.HrdCancerType.PAN_CANCER to prediction))
            .build()
    }
}