package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CodingEffect
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.VariantEffect
import com.hartwig.actin.datamodel.molecular.driver.VariantType
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.findings.datamodel.SmallVariant
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.ReportedStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

private const val CANONICAL_TRANSCRIPT = "ENST00000288602"
private const val OTHER_TRANSCRIPT = "ENST00000646891"

class VariantExtractorTest {

    private val extractor = VariantExtractor(TestGeneFilterFactory.createAlwaysValid())

    private val canonicalImpact = TestFindingFactory.transcriptImpactBuilder()
        .transcript(CANONICAL_TRANSCRIPT)
        .hgvsCodingImpact("c.1799T>A")
        .hgvsProteinImpact("p.Val600Glu")
        .affectedCodon(600)
        .affectedExon(15)
        .inSpliceRegion(false)
        .effects(sortedSetOf(SmallVariant.VariantEffect.MISSENSE))
        .codingEffect(SmallVariant.CodingEffect.MISSENSE)
        .reported(true)
        .build()

    private val reportedVariant = TestFindingFactory.smallVariantBuilder()
        .driver(TestFindingsFactory.driverFields(ReportedStatus.REPORTED, DriverInterpretation.HIGH))
        .gene("BRAF")
        .chromosome("7")
        .position(140453136)
        .ref("A")
        .alt("T")
        .type(SmallVariant.VariantType.SNP)
        .isCanonical(true)
        .transcriptImpact(canonicalImpact)
        .hotspot(SmallVariant.HotspotType.HOTSPOT)
        .variantCopyNumber(1.23456)
        .adjustedCopyNumber(2.34567)
        .adjustedVAF(0.45)
        .biallelic(true)
        .subclonalLikelihood(0.1234)
        .localPhaseSets(listOf(1))
        .build()

    private val nonCanonicalEntry = reportedVariant.copy(
        isCanonical = false,
        transcriptImpact = canonicalImpact.copy(transcript = OTHER_TRANSCRIPT, hgvsProteinImpact = "p.Val640Glu")
    )

    private val unreportedVariant = reportedVariant.copy(driver = TestFindingsFactory.driverFields(ReportedStatus.NOT_REPORTED))

    @Test
    fun `Should extract all properties of reported variant`() {
        val variant = extractor.extract(listOf(reportedVariant)).single()
        assertThat(variant.gene).isEqualTo("BRAF")
        assertThat(variant.chromosome).isEqualTo("7")
        assertThat(variant.position).isEqualTo(140453136)
        assertThat(variant.ref).isEqualTo("A")
        assertThat(variant.alt).isEqualTo("T")
        assertThat(variant.type).isEqualTo(VariantType.SNV)
        assertThat(variant.variantAlleleFrequency).isEqualTo(0.45)
        assertThat(variant.variantCopyNumber).isEqualTo(1.235)
        assertThat(variant.totalCopyNumber).isEqualTo(2.346)
        assertThat(variant.isBiallelic).isTrue
        assertThat(variant.clonalLikelihood).isEqualTo(0.877)
        assertThat(variant.phaseGroups).containsExactly(1)
        assertThat(variant.exonSkippingIsConfirmed).isFalse
        assertThat(variant.isCancerAssociatedVariant).isTrue
        assertThat(variant.isReportable).isTrue
        assertThat(variant.event).isEqualTo("BRAF V600E")
        assertThat(variant.sourceEvent).isEqualTo("BRAF V600E")
        assertThat(variant.driverLikelihood).isEqualTo(DriverLikelihood.HIGH)
        assertThat(variant.otherImpacts).isEmpty()

        val impact = variant.canonicalImpact
        assertThat(impact.transcriptId).isEqualTo(CANONICAL_TRANSCRIPT)
        assertThat(impact.hgvsCodingImpact).isEqualTo("c.1799T>A")
        assertThat(impact.hgvsProteinImpact).isEqualTo("p.V600E")
        assertThat(impact.affectedCodon).isEqualTo(600)
        assertThat(impact.affectedExon).isEqualTo(15)
        assertThat(impact.inSpliceRegion).isFalse
        assertThat(impact.effects).containsExactly(VariantEffect.MISSENSE)
        assertThat(impact.codingEffect).isEqualTo(CodingEffect.MISSENSE)
    }

    @Test
    fun `Should not determine phase groups for variant without local phase sets`() {
        val unphasedVariants = listOf(reportedVariant.copy(localPhaseSets = emptyList()), reportedVariant.copy(localPhaseSets = null))
        unphasedVariants.forEach { unphasedVariant ->
            assertThat(extractor.extract(listOf(unphasedVariant)).single().phaseGroups).isNull()
        }
    }

    @Test
    fun `Should consider candidate variant reportable with its driver likelihood`() {
        val candidate = reportedVariant.copy(driver = TestFindingsFactory.driverFields(ReportedStatus.CANDIDATE, DriverInterpretation.LOW))
        val variant = extractor.extract(listOf(candidate)).single()
        assertThat(variant.isReportable).isTrue
        assertThat(variant.driverLikelihood).isEqualTo(DriverLikelihood.LOW)
    }

    @Test
    fun `Should merge entries of same variant on different transcripts into one variant`() {
        val variant = extractor.extract(listOf(nonCanonicalEntry, reportedVariant)).single()
        assertThat(variant.canonicalImpact.transcriptId).isEqualTo(CANONICAL_TRANSCRIPT)
        assertThat(variant.otherImpacts.map { it.transcriptId }).containsExactly(OTHER_TRANSCRIPT)
    }

    @Test
    fun `Should not merge entries of different variants`() {
        val otherVariant = reportedVariant.copy(position = reportedVariant.position + 1)
        assertThat(extractor.extract(listOf(reportedVariant, otherVariant))).hasSize(2)
    }

    @Test
    fun `Should use non-canonical entry as main impact for variant without canonical entry`() {
        val variant = extractor.extract(listOf(nonCanonicalEntry)).single()
        assertThat(variant.canonicalImpact.transcriptId).isEqualTo(OTHER_TRANSCRIPT)
        assertThat(variant.event).isEqualTo("BRAF V640E")
        assertThat(variant.otherImpacts).isEmpty()
    }

    @Test
    fun `Should not determine driver likelihood for variant without canonical entry`() {
        assertThat(extractor.extract(listOf(nonCanonicalEntry)).single().driverLikelihood).isNull()
    }

    @Test
    fun `Should consider variant reportable when only its non-canonical entry is reportable`() {
        val variant = extractor.extract(listOf(unreportedVariant, nonCanonicalEntry)).single()
        assertThat(variant.isReportable).isTrue
        assertThat(variant.driverLikelihood).isEqualTo(DriverLikelihood.HIGH)
    }

    @Test
    fun `Should add other impact of canonical entry to other impacts`() {
        val variantWithOtherImpact = reportedVariant.copy(otherImpact = canonicalImpact.copy(transcript = OTHER_TRANSCRIPT))
        val variant = extractor.extract(listOf(variantWithOtherImpact)).single()
        assertThat(variant.otherImpacts.map { it.transcriptId }).containsExactly(OTHER_TRANSCRIPT)
    }

    @Test
    fun `Should retain ensembl transcripts only in other impacts`() {
        val refSeqEntry = nonCanonicalEntry.copy(transcriptImpact = canonicalImpact.copy(transcript = "NM_004333"))
        assertThat(extractor.extract(listOf(reportedVariant, refSeqEntry)).single().otherImpacts).isEmpty()
    }

    @Test
    fun `Should extract variant with canonical impact on non-ensembl transcript`() {
        val refSeqVariant = reportedVariant.copy(transcriptImpact = canonicalImpact.copy(transcript = "NM_004333"))
        assertThat(extractor.extract(listOf(refSeqVariant)).single().canonicalImpact.transcriptId).isEqualTo("NM_004333")
    }

    @Test
    fun `Should prefer splice over nonsense or frameshift if variant has both splice and nonsense or frameshift effects and gene is MET`() {
        val metImpact = canonicalImpact.copy(
            hgvsProteinImpact = "p.Asp1028fs",
            effects = sortedSetOf(SmallVariant.VariantEffect.SPLICE_DONOR, SmallVariant.VariantEffect.FRAMESHIFT),
            codingEffect = SmallVariant.CodingEffect.NONSENSE_OR_FRAMESHIFT
        )
        val impact = extractor.extract(listOf(reportedVariant.copy(gene = "MET", transcriptImpact = metImpact))).single().canonicalImpact
        assertThat(impact.hgvsProteinImpact).isEqualTo("p.?")
        assertThat(impact.codingEffect).isEqualTo(CodingEffect.SPLICE)
    }

    @Test
    fun `Should not annotate as splice in case MET variant has only nonsense or frameshift effects`() {
        val metImpact = canonicalImpact.copy(
            hgvsProteinImpact = "p.Asp1028fs",
            effects = sortedSetOf(SmallVariant.VariantEffect.FRAMESHIFT),
            codingEffect = SmallVariant.CodingEffect.NONSENSE_OR_FRAMESHIFT
        )
        val impact = extractor.extract(listOf(reportedVariant.copy(gene = "MET", transcriptImpact = metImpact))).single().canonicalImpact
        assertThat(impact.hgvsProteinImpact).isEqualTo("p.D1028fs")
        assertThat(impact.codingEffect).isEqualTo(CodingEffect.NONSENSE_OR_FRAMESHIFT)
    }

    @Test
    fun `Should dedup variants that are interpreted as phased inframe`() {
        val phasedImpact = canonicalImpact.copy(
            hgvsCodingImpact = "c.1",
            hgvsProteinImpact = "p.Glu746_Pro753delinsMetSer",
            effects = sortedSetOf(SmallVariant.VariantEffect.PHASED_INFRAME_DELETION)
        )
        val phasedVariant = reportedVariant.copy(gene = "EGFR", transcriptImpact = phasedImpact, variantCopyNumber = 0.9)
        val otherPhasedVariant = phasedVariant.copy(
            position = phasedVariant.position + 1,
            transcriptImpact = phasedImpact.copy(hgvsCodingImpact = "c.2"),
            variantCopyNumber = 1.2
        )

        val variants = extractor.extract(listOf(phasedVariant, otherPhasedVariant))
        assertThat(variants.map { it.canonicalImpact.hgvsCodingImpact }).containsExactly("c.1")
    }

    @Test
    fun `Should throw exception when filtering reported variant`() {
        val extractor = VariantExtractor(TestGeneFilterFactory.createNeverValid())
        assertThatIllegalStateException().isThrownBy { extractor.extract(listOf(reportedVariant)) }
    }

    @Test
    fun `Should exclude unreported variant in gene that is not included`() {
        val extractor = VariantExtractor(TestGeneFilterFactory.createNeverValid())
        assertThat(extractor.extract(listOf(unreportedVariant))).isEmpty()
    }

    @Test
    fun `Should include unreported coding variant`() {
        assertThat(extractor.extract(listOf(unreportedVariant)).single().isReportable).isFalse
    }

    @Test
    fun `Should include unreported non-coding variant in splice region`() {
        val spliceRegionImpact = canonicalImpact.copy(codingEffect = SmallVariant.CodingEffect.NONE, inSpliceRegion = true)
        assertThat(extractor.extract(listOf(unreportedVariant.copy(transcriptImpact = spliceRegionImpact)))).hasSize(1)
    }

    @Test
    fun `Should exclude unreported non-coding variant outside splice region`() {
        val nonCodingImpact = canonicalImpact.copy(codingEffect = SmallVariant.CodingEffect.NONE, inSpliceRegion = false)
        assertThat(extractor.extract(listOf(unreportedVariant.copy(transcriptImpact = nonCodingImpact)))).isEmpty()
    }

    @Test
    fun `Should determine correct type for all variant types`() {
        assertThat(extractor.determineVariantType(reportedVariant.copy(type = SmallVariant.VariantType.MNP))).isEqualTo(VariantType.MNV)
        assertThat(extractor.determineVariantType(reportedVariant.copy(type = SmallVariant.VariantType.SNP))).isEqualTo(VariantType.SNV)

        val indel = reportedVariant.copy(type = SmallVariant.VariantType.INDEL)
        assertThat(extractor.determineVariantType(indel.copy(ref = "AT", alt = "A"))).isEqualTo(VariantType.DELETE)
        assertThat(extractor.determineVariantType(indel.copy(ref = "A", alt = "AT"))).isEqualTo(VariantType.INSERT)
    }

    @Test
    fun `Should throw exception on indel with equal ref and alt length`() {
        val indel = reportedVariant.copy(type = SmallVariant.VariantType.INDEL, ref = "A", alt = "T")
        assertThatIllegalStateException().isThrownBy { extractor.determineVariantType(indel) }
    }

    @Test
    fun `Should throw exception on undefined variant type`() {
        val undefined = reportedVariant.copy(type = SmallVariant.VariantType.UNDEFINED)
        assertThatIllegalStateException().isThrownBy { extractor.determineVariantType(undefined) }
    }

    @Test
    fun `Should correctly assess whether transcript is ensembl`() {
        assertThat(extractor.isEnsemblTranscript(canonicalImpact.copy(transcript = CANONICAL_TRANSCRIPT))).isTrue
        assertThat(extractor.isEnsemblTranscript(canonicalImpact.copy(transcript = "NM_004333"))).isFalse
    }

    @Test
    fun `Should determine an effect for all variant effects`() {
        SmallVariant.VariantEffect.entries.forEach { effect ->
            assertThat(extractor.determineVariantEffect(effect).name).isEqualTo(effect.name)
        }
    }

    @Test
    fun `Should determine an effect for all defined coding effects`() {
        SmallVariant.CodingEffect.entries.filter { it != SmallVariant.CodingEffect.UNDEFINED }.forEach { codingEffect ->
            assertThat(extractor.determineCodingEffect(codingEffect)?.name).isEqualTo(codingEffect.name)
        }
    }

    @Test
    fun `Should not determine an effect for undefined coding effect`() {
        assertThat(extractor.determineCodingEffect(SmallVariant.CodingEffect.UNDEFINED)).isNull()
    }
}
