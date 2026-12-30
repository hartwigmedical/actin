package com.hartwig.actin.molecular.findings

import com.hartwig.findings.datamodel.Breakend
import com.hartwig.findings.datamodel.Disruption
import com.hartwig.findings.datamodel.FindingRecord
import com.hartwig.findings.datamodel.Fusion
import com.hartwig.findings.datamodel.GainDeletion
import com.hartwig.findings.datamodel.HlaAllele
import com.hartwig.findings.datamodel.HomologousRecombination
import com.hartwig.findings.datamodel.MicrosatelliteStability
import com.hartwig.findings.datamodel.PharmacoGenotype
import com.hartwig.findings.datamodel.PredictedTumorOrigin
import com.hartwig.findings.datamodel.SmallVariant
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.TestFindingRecordFactory
import com.hartwig.findings.datamodel.TumorMutationalBurden
import com.hartwig.findings.datamodel.TumorMutationalLoad
import com.hartwig.findings.datamodel.Virus
import com.hartwig.findings.datamodel.driver.DriverFields
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.DriverSource
import com.hartwig.findings.datamodel.driver.ReportedStatus
import com.hartwig.findings.datamodel.finding.FindingStatus

object TestFindingsFactory {

    fun createMinimalFindingRecord(): FindingRecord {
        val dpydGenotype = createMinimalPharmacoGenotype().copy(
            gene = "DPYD",
            allele = "*1",
            alleleCount = 2,
            function = "Normal Function"
        )

        return TestFindingRecordFactory.createMinimalTestFindingRecord().copy(
            germlineSmallVariants = TestFindingFactory.buildDriverFindingsList(FindingStatus.Status.OK, emptyList<SmallVariant>()),
            germlineGainDeletions = TestFindingFactory.buildDriverFindingsList(FindingStatus.Status.OK, emptyList<GainDeletion>()),
            germlineDisruptions = TestFindingFactory.buildDriverFindingsList(FindingStatus.Status.OK, emptyList<Disruption>()),
            pharmacoGenotypes = TestFindingFactory.buildFindingsList(FindingStatus.Status.OK, listOf(dpydGenotype))
        )
    }

    fun createMinimalSmallVariant(): SmallVariant = TestFindingFactory.smallVariantBuilder().build()

    fun createMinimalTranscriptImpact(): SmallVariant.TranscriptImpact = TestFindingFactory.transcriptImpactBuilder().build()

    fun createMinimalGainDeletion(): GainDeletion = TestFindingFactory.gainDeletionBuilder().build()

    fun createMinimalDisruption(): Disruption = TestFindingFactory.disruptionBuilder().build()

    fun createMinimalBreakend(): Breakend = TestFindingFactory.breakendBuilder().build()

    fun createMinimalFusion(): Fusion = TestFindingFactory.fusionBuilder().build()

    fun createMinimalVirus(): Virus = TestFindingFactory.virusBuilder(true, DriverInterpretation.HIGH).build()

    fun createMinimalHlaAllele(): HlaAllele = TestFindingFactory.hlaAlleleBuilder().build()

    fun createMinimalPharmacoGenotype(): PharmacoGenotype = TestFindingFactory.pharmacoGenotypeBuilder().build()

    fun createMinimalPredictedTumorOrigin(): PredictedTumorOrigin = TestFindingFactory.predictedTumorOriginBuilder().build()

    fun createMinimalPredictedTumorOriginPrediction(): PredictedTumorOrigin.Prediction =
        TestFindingFactory.predictedTumorOriginPredictionBuilder().build()

    fun createMinimalHomologousRecombination(): HomologousRecombination = TestFindingFactory.homologousRecombinationBuilder().build()

    fun createMinimalHomologousRecombinationPrediction(): HomologousRecombination.Prediction =
        TestFindingFactory.homologousRecombinationPredictionBuilder().build()

    fun createMinimalMicrosatelliteStability(): MicrosatelliteStability = TestFindingFactory.microsatelliteStabilityBuilder().build()

    fun createMinimalTumorMutationalBurden(): TumorMutationalBurden = TestFindingFactory.tumorMutationalBurdenBuilder().build()

    fun createMinimalTumorMutationalLoad(): TumorMutationalLoad = TestFindingFactory.tumorMutationalLoadBuilder().build()

    fun driverFields(reportedStatus: ReportedStatus, driverInterpretation: DriverInterpretation = DriverInterpretation.HIGH): DriverFields {
        return DriverFields(
            findingKey = "",
            driverSource = DriverSource.SOMATIC,
            reportedStatus = reportedStatus,
            driverInterpretation = driverInterpretation,
            driverLikelihood = 0.0
        )
    }
}
