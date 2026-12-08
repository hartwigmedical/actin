package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CodingContext
import com.hartwig.actin.datamodel.molecular.driver.DisruptionType
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.RegionType
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.findings.datamodel.Breakend
import com.hartwig.findings.datamodel.Disruption
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.driver.ReportedStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

class DisruptionExtractorTest {

    private val extractor = DisruptionExtractor(TestGeneFilterFactory.createAlwaysValid())

    private val breakend = TestFindingFactory.breakendBuilder()
        .svId(1)
        .disruptive(true)
        .regionType(Breakend.TranscriptRegionType.EXONIC)
        .codingType(Breakend.TranscriptCodingType.CODING)
        .junctionCopyNumber(0.2)
        .build()

    private val disruption = TestFindingFactory.disruptionBuilder()
        .driver(TestFindingsFactory.driverFields(ReportedStatus.REPORTED))
        .gene("gene 1")
        .isCanonical(true)
        .type(Disruption.Type.DISRUPTION)
        .breakendType(Disruption.BreakendType.DUP)
        .undisruptedCopyNumber(1.6)
        .clusterId(5)
        .breakendUp(breakend)
        .breakendDown(null)
        .build()

    private val unreportedDisruption = disruption.copy(driver = TestFindingsFactory.driverFields(ReportedStatus.NOT_REPORTED))

    @Test
    fun `Should extract breakends`() {
        val extracted = extractor.extract(listOf(disruption), emptySet()).single()
        assertThat(extracted.gene).isEqualTo("gene 1")
        assertThat(extracted.isReportable).isTrue
        assertThat(extracted.event).isEqualTo("gene 1 disruption")
        assertThat(extracted.driverLikelihood).isEqualTo(DriverLikelihood.LOW)
        assertThat(extracted.type).isEqualTo(DisruptionType.DUP)
        assertThat(extracted.junctionCopyNumber).isEqualTo(0.2)
        assertThat(extracted.undisruptedCopyNumber).isEqualTo(1.6)
        assertThat(extracted.regionType).isEqualTo(RegionType.EXONIC)
        assertThat(extracted.codingContext).isEqualTo(CodingContext.CODING)
        assertThat(extracted.clusterGroup).isEqualTo(5)
    }

    @Test
    fun `Should extract one disruption per breakend`() {
        val disruptionWithBothBreakends = disruption.copy(breakendDown = breakend.copy(id = 2, regionType = Breakend.TranscriptRegionType.INTRONIC))
        val extracted = extractor.extract(listOf(disruptionWithBothBreakends), emptySet())
        assertThat(extracted.map { it.regionType }).containsExactlyInAnyOrder(RegionType.EXONIC, RegionType.INTRONIC)
    }

    @Test
    fun `Should extract disruptions on non-canonical transcripts if not present on canonical transcript`() {
        val canonical = disruption.copy(breakendUp = breakend.copy(svId = 2))
        val nonCanonical = disruption.copy(gene = "gene 2", isCanonical = false)
        assertThat(extractor.extract(listOf(nonCanonical, canonical), emptySet())).hasSize(2)
    }

    @Test
    fun `Should only extract disruption on canonical transcript if present on both canonical and non-canonical transcript`() {
        val nonCanonical = disruption.copy(isCanonical = false, transcript = "other transcript")
        val extracted = extractor.extract(listOf(nonCanonical, disruption), emptySet())
        assertThat(extracted).hasSize(1)
    }

    @Test
    fun `Should extract disruption on non-canonical transcript if disruption on canonical transcript is not reportable`() {
        val nonCanonical = disruption.copy(isCanonical = false, transcript = "other transcript")
        assertThat(extractor.extract(listOf(nonCanonical, unreportedDisruption), emptySet())).hasSize(2)
    }

    @Test
    fun `Should extract only disruptive breakends`() {
        val nonDisruptive = disruption.copy(breakendUp = breakend.copy(disruptive = false))
        assertThat(extractor.extract(listOf(nonDisruptive), emptySet())).isEmpty()
    }

    @Test
    fun `Should throw exception when filtering reported disruption`() {
        val extractor = DisruptionExtractor(TestGeneFilterFactory.createNeverValid())
        assertThatIllegalStateException().isThrownBy { extractor.extract(listOf(disruption), emptySet()) }
    }

    @Test
    fun `Should exclude unreported disruption of gene that is not included`() {
        val extractor = DisruptionExtractor(TestGeneFilterFactory.createNeverValid())
        assertThat(extractor.extract(listOf(unreportedDisruption), emptySet())).isEmpty()
    }

    @Test
    fun `Should filter deletion breakends in lost genes`() {
        val deletion = disruption.copy(breakendType = Disruption.BreakendType.DEL)
        assertThat(extractor.extract(listOf(deletion), setOf("gene 1"))).isEmpty()
    }

    @Test
    fun `Should not filter deletion breakends in genes that are not lost`() {
        val deletion = disruption.copy(breakendType = Disruption.BreakendType.DEL)
        assertThat(extractor.extract(listOf(deletion), setOf("gene 2"))).hasSize(1)
    }

    @Test
    fun `Should not filter breakends other than deletions in lost genes`() {
        assertThat(extractor.extract(listOf(disruption), setOf("gene 1"))).hasSize(1)
    }

    @Test
    fun `Should correct undisrupted copy number for duplications in genes with homozygous duplication disruption`() {
        val homozygousDuplication = disruption.copy(type = Disruption.Type.HOM_DUP_DISRUPTION)
        assertThat(extractor.extract(listOf(homozygousDuplication), emptySet()).single().undisruptedCopyNumber).isEqualTo(1.4)
    }

    @Test
    fun `Should not correct undisrupted copy number to below zero`() {
        val homozygousDuplication = disruption.copy(type = Disruption.Type.HOM_DUP_DISRUPTION, undisruptedCopyNumber = 0.1)
        assertThat(extractor.extract(listOf(homozygousDuplication), emptySet()).single().undisruptedCopyNumber).isEqualTo(0.0)
    }

    @Test
    fun `Should not correct undisrupted copy number for breakends other than duplications`() {
        val homozygousDuplication = disruption.copy(type = Disruption.Type.HOM_DUP_DISRUPTION, breakendType = Disruption.BreakendType.INV)
        assertThat(extractor.extract(listOf(homozygousDuplication), emptySet()).single().undisruptedCopyNumber).isEqualTo(1.6)
    }

    @Test
    fun `Should handle NaN undisrupted copy number by returning null`() {
        val unknownUndisruptedCopyNumber = disruption.copy(undisruptedCopyNumber = Double.NaN)
        assertThat(extractor.extract(listOf(unknownUndisruptedCopyNumber), emptySet()).single().undisruptedCopyNumber).isNull()
    }

    @Test
    fun `Should throw exception when cluster ID is missing`() {
        val withoutClusterId = disruption.copy(clusterId = null)
        assertThatIllegalStateException().isThrownBy { extractor.extract(listOf(withoutClusterId), emptySet()) }
    }

    @Test
    fun `Should determine all disruption types`() {
        Disruption.BreakendType.entries.forEach { type ->
            assertThat(extractor.determineDisruptionType(type).name).isEqualTo(type.name)
        }
    }

    @Test
    fun `Should determine all known region types`() {
        Breakend.TranscriptRegionType.entries.filter { it != Breakend.TranscriptRegionType.UNKNOWN }.forEach { regionType ->
            assertThat(extractor.determineRegionType(regionType).name).isEqualTo(regionType.name)
        }
    }

    @Test
    fun `Should throw exception on unknown region type`() {
        assertThatIllegalStateException().isThrownBy { extractor.determineRegionType(Breakend.TranscriptRegionType.UNKNOWN) }
    }

    @Test
    fun `Should determine all known coding types`() {
        Breakend.TranscriptCodingType.entries.filter { it != Breakend.TranscriptCodingType.UNKNOWN }.forEach { codingType ->
            assertThat(extractor.determineCodingContext(codingType).name).isEqualTo(codingType.name)
        }
    }

    @Test
    fun `Should throw exception on unknown coding type`() {
        assertThatIllegalStateException().isThrownBy { extractor.determineCodingContext(Breakend.TranscriptCodingType.UNKNOWN) }
    }
}
