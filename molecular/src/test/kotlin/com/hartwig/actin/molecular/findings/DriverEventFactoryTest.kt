package com.hartwig.actin.molecular.findings

import com.hartwig.findings.datamodel.GainDeletion
import com.hartwig.findings.datamodel.SmallVariant
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.Virus
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

class DriverEventFactoryTest {

    private val impact = TestFindingFactory.transcriptImpactBuilder().codingEffect(SmallVariant.CodingEffect.MISSENSE).build()
    private val variant = TestFindingFactory.smallVariantBuilder().gene("BRAF").transcriptImpact(impact).build()
    private val gainDeletion = TestFindingFactory.gainDeletionBuilder().gene("PTEN").build()
    private val virus = TestFindingFactory.virusBuilder(true, DriverInterpretation.HIGH).name("Human papillomavirus type 16").build()

    @Test
    fun `Should generate event for variant with protein impact`() {
        val proteinVariant = variant.copy(transcriptImpact = impact.copy(hgvsProteinImpact = "p.Val600Glu", hgvsCodingImpact = "c.1799T>A"))
        assertThat(DriverEventFactory.variantEvent(proteinVariant)).isEqualTo("BRAF V600E")
    }

    @Test
    fun `Should generate event for splice variant without protein impact`() {
        val spliceVariant = variant.copy(
            transcriptImpact = impact.copy(hgvsCodingImpact = "c.1234+1G>A", codingEffect = SmallVariant.CodingEffect.SPLICE)
        )
        assertThat(DriverEventFactory.variantEvent(spliceVariant)).isEqualTo("BRAF c.1234+1G>A splice")
    }

    @Test
    fun `Should generate event for upstream variant without coding and protein impact`() {
        val upstreamVariant = variant.copy(transcriptImpact = impact.copy(effects = sortedSetOf(SmallVariant.VariantEffect.UPSTREAM_GENE)))
        assertThat(DriverEventFactory.variantEvent(upstreamVariant)).isEqualTo("BRAF upstream")
    }

    @Test
    fun `Should generate event from effects for variant without coding and protein impact`() {
        val effects = sortedSetOf(SmallVariant.VariantEffect.INTRONIC, SmallVariant.VariantEffect.OTHER)
        val intronicVariant = variant.copy(transcriptImpact = impact.copy(effects = effects))
        assertThat(DriverEventFactory.variantEvent(intronicVariant)).isEqualTo("BRAF INTRONIC&OTHER")
    }

    @Test
    fun `Should generate event for full gain`() {
        val fullGain = gainDeletion.copy(somaticType = GainDeletion.Type.GAIN, geneExtent = GainDeletion.GeneExtent.FULL_GENE)
        assertThat(DriverEventFactory.gainDeletionEvent(fullGain)).isEqualTo("PTEN amp")
    }

    @Test
    fun `Should generate event for partial gain`() {
        val partialGain = gainDeletion.copy(somaticType = GainDeletion.Type.GAIN, geneExtent = GainDeletion.GeneExtent.PARTIAL_GENE)
        assertThat(DriverEventFactory.gainDeletionEvent(partialGain)).isEqualTo("PTEN partial amp")
    }

    @Test
    fun `Should generate event for homozygous deletion`() {
        val deletion = gainDeletion.copy(somaticType = GainDeletion.Type.HOM_DEL, geneExtent = GainDeletion.GeneExtent.PARTIAL_GENE)
        assertThat(DriverEventFactory.gainDeletionEvent(deletion)).isEqualTo("PTEN del")
    }

    @Test
    fun `Should throw exception when generating event for gain or deletion that is neither a gain nor a homozygous deletion`() {
        listOf(GainDeletion.Type.HET_DEL, GainDeletion.Type.CN_NEUTRAL_LOH, GainDeletion.Type.NONE).forEach { type ->
            assertThatIllegalStateException().isThrownBy { DriverEventFactory.gainDeletionEvent(gainDeletion.copy(somaticType = type)) }
        }
    }

    @Test
    fun `Should generate event for gene copy number`() {
        assertThat(DriverEventFactory.geneCopyNumberEvent("PTEN")).isEqualTo("PTEN copy number")
    }

    @Test
    fun `Should generate events for disruptions`() {
        val disruption = TestFindingFactory.disruptionBuilder().gene("PTEN").build()
        assertThat(DriverEventFactory.disruptionEvent(disruption)).isEqualTo("PTEN disruption")
        assertThat(DriverEventFactory.homozygousDisruptionEvent(disruption)).isEqualTo("PTEN hom disruption")
    }

    @Test
    fun `Should generate event for fusion`() {
        val fusion = TestFindingFactory.fusionBuilder().geneUp("EML4").fusedExonUp(13).geneDown("ALK").fusedExonDown(20).build()
        assertThat(DriverEventFactory.fusionEvent(fusion)).isEqualTo("EML4(exon13)::ALK(exon20) fusion")
    }

    @Test
    fun `Should generate event with name for virus that is not oncogenic`() {
        assertThat(DriverEventFactory.virusEvent(virus)).isEqualTo("Human papillomavirus type 16 positive")
    }

    @Test
    fun `Should generate event with type and name for HPV`() {
        val hpv = virus.copy(oncogenicVirus = Virus.OncogenicVirus.HPV)
        assertThat(DriverEventFactory.virusEvent(hpv)).isEqualTo("HPV (Human papillomavirus type 16) positive")
    }

    @Test
    fun `Should generate event with type for other oncogenic viruses`() {
        val oncogenicVirusesOtherThanHpv = Virus.OncogenicVirus.entries.filter { it != Virus.OncogenicVirus.HPV }
        oncogenicVirusesOtherThanHpv.forEach { oncogenicVirus ->
            assertThat(DriverEventFactory.virusEvent(virus.copy(oncogenicVirus = oncogenicVirus))).isEqualTo("$oncogenicVirus positive")
        }
    }

    @Test
    fun `Should generate event for HLA allele`() {
        val allele = TestFindingFactory.hlaAlleleBuilder().geneSymbol("A").alleleGroup("01").hlaProtein("01").build()
        assertThat(DriverEventFactory.immunologyEvent(allele)).isEqualTo("HLA-A*01:01")
    }
}
