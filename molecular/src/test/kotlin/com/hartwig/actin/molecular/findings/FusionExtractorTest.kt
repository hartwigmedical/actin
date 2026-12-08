package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.FusionDriverType
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.findings.datamodel.Fusion
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.ReportedStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

class FusionExtractorTest {

    private val extractor = FusionExtractor(TestGeneFilterFactory.createAlwaysValid())

    private val fusion = TestFindingFactory.fusionBuilder()
        .driver(TestFindingsFactory.driverFields(ReportedStatus.REPORTED, DriverInterpretation.HIGH))
        .geneUp("EML4")
        .geneTranscriptUp("ENST00000318522")
        .fusedExonUp(13)
        .geneDown("ALK")
        .geneTranscriptDown("ENST00000389048")
        .fusedExonDown(20)
        .reportedType(Fusion.FusionType.KNOWN_PAIR)
        .domainsKept(listOf("domain 1"))
        .domainsLost(listOf("domain 2"))
        .build()

    private val unreportedFusion = fusion.copy(driver = TestFindingsFactory.driverFields(ReportedStatus.NOT_REPORTED))

    @Test
    fun `Should extract fusions`() {
        val extracted = extractor.extract(listOf(fusion)).single()
        assertThat(extracted.isReportable).isTrue
        assertThat(extracted.event).isEqualTo("EML4(exon13)::ALK(exon20) fusion")
        assertThat(extracted.driverLikelihood).isEqualTo(DriverLikelihood.HIGH)
        assertThat(extracted.geneStart).isEqualTo("EML4")
        assertThat(extracted.geneTranscriptStart).isEqualTo("ENST00000318522")
        assertThat(extracted.fusedExonUp).isEqualTo(13)
        assertThat(extracted.geneEnd).isEqualTo("ALK")
        assertThat(extracted.geneTranscriptEnd).isEqualTo("ENST00000389048")
        assertThat(extracted.fusedExonDown).isEqualTo(20)
        assertThat(extracted.driverType).isEqualTo(FusionDriverType.KNOWN_PAIR)
        assertThat(extracted.domainsKept).containsExactly("domain 1")
        assertThat(extracted.domainsLost).containsExactly("domain 2")
    }

    @Test
    fun `Should remove empty protein domains`() {
        val fusionWithEmptyDomains = fusion.copy(domainsKept = listOf(""), domainsLost = listOf("", "domain 2"))
        val extracted = extractor.extract(listOf(fusionWithEmptyDomains)).single()
        assertThat(extracted.domainsKept).isEmpty()
        assertThat(extracted.domainsLost).containsExactly("domain 2")
    }

    @Test
    fun `Should throw exception when filtering reported fusion`() {
        val extractor = FusionExtractor(TestGeneFilterFactory.createNeverValid())
        assertThatIllegalStateException().isThrownBy { extractor.extract(listOf(fusion)) }
    }

    @Test
    fun `Should exclude unreported fusion of genes that are not included`() {
        val extractor = FusionExtractor(TestGeneFilterFactory.createNeverValid())
        assertThat(extractor.extract(listOf(unreportedFusion))).isEmpty()
    }

    @Test
    fun `Should include fusion when only gene down is included`() {
        val extractor = FusionExtractor(TestGeneFilterFactory.createValidForGenes("ALK"))
        assertThat(extractor.extract(listOf(fusion))).hasSize(1)
    }

    @Test
    fun `Should determine driver type for all fusion types`() {
        val expected = mapOf(
            Fusion.FusionType.NONE to FusionDriverType.NONE,
            Fusion.FusionType.KNOWN_PAIR to FusionDriverType.KNOWN_PAIR,
            Fusion.FusionType.PROMISCUOUS_5 to FusionDriverType.PROMISCUOUS_5,
            Fusion.FusionType.PROMISCUOUS_3 to FusionDriverType.PROMISCUOUS_3,
            Fusion.FusionType.PROMISCUOUS_BOTH to FusionDriverType.PROMISCUOUS_BOTH,
            Fusion.FusionType.ENHANCER_KNOWN_PAIR to FusionDriverType.KNOWN_PAIR_IG,
            Fusion.FusionType.ENHANCER_PROMISCUOUS to FusionDriverType.PROMISCUOUS_IG,
            Fusion.FusionType.EXON_DEL_DUP to FusionDriverType.KNOWN_PAIR_DEL_DUP,
            Fusion.FusionType.PROMISCUOUS_ENHANCER_TARGET to FusionDriverType.PROMISCUOUS_ENHANCER_TARGET
        )
        assertThat(Fusion.FusionType.entries.associateWith(extractor::determineDriverType)).isEqualTo(expected)
    }
}
