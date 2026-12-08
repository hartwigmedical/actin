package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CopyNumberType
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.TestCopyNumberFactory
import com.hartwig.actin.datamodel.molecular.driver.TestFusionFactory
import com.hartwig.actin.datamodel.molecular.driver.TestTranscriptCopyNumberImpactFactory
import com.hartwig.actin.datamodel.molecular.driver.TestVariantFactory
import com.hartwig.actin.datamodel.molecular.driver.TestVirusFactory
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.ReportedStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class DriverExtractorTest {

    private val extractor = DriverExtractor.create(TestGeneFilterFactory.createAlwaysValid())

    @Test
    fun `Should extract from minimal test data`() {
        val drivers = extractor.extract(TestFindingsFactory.minimalFindingRecord())
        assertThat(drivers.variants).hasSize(1)
        assertThat(drivers.copyNumbers).hasSize(1)
        assertThat(drivers.homozygousDisruptions).isEmpty()
        assertThat(drivers.disruptions).isEmpty()
        assertThat(drivers.fusions).hasSize(1)
        assertThat(drivers.viruses).hasSize(1)
    }

    @Test
    fun `Should consider reported and candidate drivers reportable`() {
        listOf(ReportedStatus.REPORTED, ReportedStatus.CANDIDATE).forEach { status ->
            assertThat(isReportable(TestFindingFactory.fusionBuilder().driver(TestFindingsFactory.driverFields(status)).build())).isTrue
        }
    }

    @Test
    fun `Should not consider unreported drivers reportable`() {
        listOf(ReportedStatus.NOT_REPORTED, ReportedStatus.NON_DRIVER_GENE).forEach { status ->
            assertThat(isReportable(TestFindingFactory.fusionBuilder().driver(TestFindingsFactory.driverFields(status)).build())).isFalse
        }
    }

    @Test
    fun `Should determine driver likelihood for all driver interpretations`() {
        val expected = mapOf(
            DriverInterpretation.HIGH to DriverLikelihood.HIGH,
            DriverInterpretation.MEDIUM to DriverLikelihood.MEDIUM,
            DriverInterpretation.LOW to DriverLikelihood.LOW,
            DriverInterpretation.UNKNOWN to null
        )
        assertThat(DriverInterpretation.entries.associateWith(::determineDriverLikelihood)).isEqualTo(expected)
    }

    @Test
    fun `Should determine reportable lost genes`() {
        val copyNumbers = listOf(
            TestCopyNumberFactory.createMinimal().copy(
                gene = "gene 1",
                canonicalImpact = TestTranscriptCopyNumberImpactFactory.createTranscriptCopyNumberImpact(CopyNumberType.PARTIAL_DEL),
                isReportable = true
            ),
            TestCopyNumberFactory.createMinimal().copy(
                gene = "gene 2",
                canonicalImpact = TestTranscriptCopyNumberImpactFactory.createTranscriptCopyNumberImpact(CopyNumberType.FULL_GAIN),
                isReportable = true
            ),
            TestCopyNumberFactory.createMinimal().copy(
                gene = "gene 3",
                canonicalImpact = TestTranscriptCopyNumberImpactFactory.createTranscriptCopyNumberImpact(CopyNumberType.FULL_DEL),
                isReportable = false
            ),
            TestCopyNumberFactory.createMinimal().copy(
                gene = "gene 4",
                canonicalImpact = TestTranscriptCopyNumberImpactFactory.createTranscriptCopyNumberImpact(CopyNumberType.NONE),
                otherImpacts = setOf(TestTranscriptCopyNumberImpactFactory.createTranscriptCopyNumberImpact(CopyNumberType.FULL_DEL)),
                isReportable = true
            )
        )
        assertThat(extractor.reportableLostGenes(copyNumbers)).containsExactlyInAnyOrder("gene 1", "gene 4")
    }

    @Test
    fun `Should count reportable drivers`() {
        val drivers = listOf(
            TestVariantFactory.createMinimal().copy(isReportable = true),
            TestCopyNumberFactory.createMinimal().copy(isReportable = false),
            TestFusionFactory.createMinimal().copy(isReportable = true),
            TestVirusFactory.createMinimal().copy(isReportable = false)
        )
        assertThat(extractor.reportableCount(drivers)).isEqualTo(2)
        assertThat(extractor.reportableCount(emptyList())).isEqualTo(0)
    }
}
