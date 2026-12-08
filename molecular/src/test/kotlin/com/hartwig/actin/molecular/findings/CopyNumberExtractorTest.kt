package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CopyNumberType
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.TranscriptCopyNumberImpact
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.findings.datamodel.GainDeletion
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.ReportedStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

class CopyNumberExtractorTest {

    private val extractor = CopyNumberExtractor(TestGeneFilterFactory.createAlwaysValid())

    private val canonicalGain = TestFindingFactory.gainDeletionBuilder()
        .driver(TestFindingsFactory.driverFields(ReportedStatus.REPORTED))
        .gene("ERBB2")
        .transcript("ENST00000269571")
        .isCanonical(true)
        .somaticType(GainDeletion.Type.GAIN)
        .geneExtent(GainDeletion.GeneExtent.FULL_GENE)
        .tumorMinCopyNumber(10.4)
        .tumorMaxCopyNumber(12.6)
        .build()

    private val nonCanonicalGain = canonicalGain.copy(transcript = "ENST00000584601", isCanonical = false, tumorMinCopyNumber = 8.2)

    private val candidateGain = canonicalGain.copy(driver = TestFindingsFactory.driverFields(ReportedStatus.CANDIDATE, DriverInterpretation.LOW))

    @Test
    fun `Should extract canonical driver as reportable copy number with type`() {
        val copyNumber = extractor.extract(listOf(canonicalGain)).single()
        assertThat(copyNumber.gene).isEqualTo("ERBB2")
        assertThat(copyNumber.isReportable).isTrue
        assertThat(copyNumber.driverLikelihood).isEqualTo(DriverLikelihood.HIGH)
        assertThat(copyNumber.event).isEqualTo("ERBB2 amp")
        assertThat(copyNumber.canonicalImpact).isEqualTo(TranscriptCopyNumberImpact("ENST00000269571", CopyNumberType.FULL_GAIN, 10, 13))
        assertThat(copyNumber.otherImpacts).isEmpty()
    }

    @Test
    fun `Should add non-canonical drivers as other impacts`() {
        val copyNumber = extractor.extract(listOf(canonicalGain, nonCanonicalGain)).single()
        assertThat(copyNumber.canonicalImpact.transcriptId).isEqualTo("ENST00000269571")
        assertThat(copyNumber.otherImpacts).containsExactly(TranscriptCopyNumberImpact("ENST00000584601", CopyNumberType.FULL_GAIN, 8, 13))
    }

    @Test
    fun `Should create canonical impact without type for gene with non-canonical driver only`() {
        val copyNumber = extractor.extract(listOf(nonCanonicalGain)).single()
        assertThat(copyNumber.isReportable).isTrue
        assertThat(copyNumber.driverLikelihood).isEqualTo(DriverLikelihood.HIGH)
        assertThat(copyNumber.event).isEqualTo("ERBB2 amp")
        assertThat(copyNumber.canonicalImpact).isEqualTo(TranscriptCopyNumberImpact("", CopyNumberType.NONE, 8, 13))
        assertThat(copyNumber.otherImpacts).containsExactly(TranscriptCopyNumberImpact("ENST00000584601", CopyNumberType.FULL_GAIN, 8, 13))
    }

    @Test
    fun `Should take copies of canonical entry for canonical impact without type`() {
        val canonicalLoss = canonicalGain.copy(somaticType = GainDeletion.Type.HET_DEL, tumorMinCopyNumber = 1.1, tumorMaxCopyNumber = 1.2)
        val copyNumber = extractor.extract(listOf(nonCanonicalGain, canonicalLoss)).single()
        assertThat(copyNumber.canonicalImpact).isEqualTo(TranscriptCopyNumberImpact("", CopyNumberType.NONE, 1, 1))
    }

    @Test
    fun `Should not consider candidate gain a driver`() {
        val copyNumber = extractor.extract(listOf(candidateGain)).single()
        assertThat(copyNumber.isReportable).isFalse
        assertThat(copyNumber.driverLikelihood).isNull()
        assertThat(copyNumber.event).isEqualTo("ERBB2 copy number")
        assertThat(copyNumber.canonicalImpact).isEqualTo(TranscriptCopyNumberImpact("", CopyNumberType.NONE, 10, 13))
        assertThat(copyNumber.otherImpacts).isEmpty()
    }

    @Test
    fun `Should not consider reported loss of heterozygosity a driver`() {
        val loss = canonicalGain.copy(somaticType = GainDeletion.Type.HET_DEL, tumorMinCopyNumber = 1.0, tumorMaxCopyNumber = 1.0)
        val copyNumber = extractor.extract(listOf(loss)).single()
        assertThat(copyNumber.isReportable).isFalse
        assertThat(copyNumber.canonicalImpact.type).isEqualTo(CopyNumberType.NONE)
    }

    @Test
    fun `Should extract one copy number per gene`() {
        val otherGene = canonicalGain.copy(gene = "MYC", transcript = "ENST00000377970")
        assertThat(extractor.extract(listOf(canonicalGain, otherGene)).map { it.gene }).containsExactlyInAnyOrder("ERBB2", "MYC")
    }

    @Test
    fun `Should throw exception when filtering reported copy number`() {
        val extractor = CopyNumberExtractor(TestGeneFilterFactory.createNeverValid())
        assertThatIllegalStateException().isThrownBy { extractor.extract(listOf(canonicalGain)) }
    }

    @Test
    fun `Should exclude copy number of gene that is not included when gene has no driver`() {
        val extractor = CopyNumberExtractor(TestGeneFilterFactory.createNeverValid())
        assertThat(extractor.extract(listOf(candidateGain))).isEmpty()
    }

    @Test
    fun `Should determine type for all drivers`() {
        val expected = mapOf(
            Pair(GainDeletion.Type.GAIN, GainDeletion.GeneExtent.FULL_GENE) to CopyNumberType.FULL_GAIN,
            Pair(GainDeletion.Type.GAIN, GainDeletion.GeneExtent.PARTIAL_GENE) to CopyNumberType.PARTIAL_GAIN,
            Pair(GainDeletion.Type.HOM_DEL, GainDeletion.GeneExtent.FULL_GENE) to CopyNumberType.FULL_DEL,
            Pair(GainDeletion.Type.HOM_DEL, GainDeletion.GeneExtent.PARTIAL_GENE) to CopyNumberType.PARTIAL_DEL
        )
        expected.forEach { (typeAndExtent, copyNumberType) ->
            val gainDeletion = canonicalGain.copy(somaticType = typeAndExtent.first, geneExtent = typeAndExtent.second)
            assertThat(extractor.determineType(gainDeletion)).isEqualTo(copyNumberType)
        }
    }

    @Test
    fun `Should throw exception when determining type for gain or deletion that is neither a gain nor a homozygous deletion`() {
        listOf(GainDeletion.Type.HET_DEL, GainDeletion.Type.CN_NEUTRAL_LOH, GainDeletion.Type.NONE).forEach { type ->
            assertThatIllegalStateException().isThrownBy { extractor.determineType(canonicalGain.copy(somaticType = type)) }
        }
    }
}
