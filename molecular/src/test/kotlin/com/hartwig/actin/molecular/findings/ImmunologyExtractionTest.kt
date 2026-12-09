package com.hartwig.actin.molecular.findings

import com.hartwig.findings.datamodel.HlaAllele
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.finding.FindingStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ImmunologyExtractionTest {

    private val allele = TestFindingsFactory.createMinimalHlaAllele().copy(
        geneSymbol = "A",
        alleleGroup = "01",
        hlaProtein = "01",
        tumorCopyNumber = 1.96,
        qcStatus = sortedSetOf(HlaAllele.QcStatus.PASS)
    )

    @Test
    fun `Should extract HLA alleles`() {
        val extracted = extract(listOf(allele)).hlaAlleles.single()
        assertThat(extracted.gene).isEqualTo("HLA-A")
        assertThat(extracted.alleleGroup).isEqualTo("01")
        assertThat(extracted.hlaProtein).isEqualTo("01")
        assertThat(extracted.tumorCopyNumber).isEqualTo(1.96)
        assertThat(extracted.hasSomaticMutations).isFalse
        assertThat(extracted.event).isEqualTo("HLA-A*01:01")
    }

    @Test
    fun `Should determine HLA allele to have somatic mutations`() {
        val mutated = allele.copy(somaticMissense = 1.0)
        assertThat(extract(listOf(mutated)).hlaAlleles.single().hasSomaticMutations).isTrue
    }

    @Test
    fun `Should merge identical copies of homozygous HLA allele`() {
        assertThat(extract(listOf(allele, allele.copy(isFirstCopy = false))).hlaAlleles).hasSize(1)
    }

    @Test
    fun `Should consider immunology reliable when all HLA alleles pass QC`() {
        assertThat(extract(listOf(allele, allele.copy(geneSymbol = "B"))).isReliable).isTrue
    }

    @Test
    fun `Should not consider immunology reliable when an HLA allele does not pass QC`() {
        val warning = allele.copy(geneSymbol = "B", qcStatus = sortedSetOf(HlaAllele.QcStatus.WARN_LOW_COVERAGE))
        assertThat(extract(listOf(allele, warning)).isReliable).isFalse
    }

    @Test
    fun `Should not consider immunology reliable without HLA alleles`() {
        assertThat(extract(emptyList()).isReliable).isFalse
    }

    private fun extract(alleles: List<HlaAllele>) = ImmunologyExtraction.extract(
        TestFindingsFactory.createMinimalFindingRecord()
            .copy(hlaAlleles = TestFindingFactory.buildFindingsList(FindingStatus.Status.OK, alleles))
    )
}
