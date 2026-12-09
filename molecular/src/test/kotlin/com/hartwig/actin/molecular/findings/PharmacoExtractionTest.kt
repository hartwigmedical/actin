package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.pharmaco.Haplotype
import com.hartwig.actin.datamodel.molecular.pharmaco.HaplotypeFunction
import com.hartwig.actin.datamodel.molecular.pharmaco.PharmacoEntry
import com.hartwig.actin.datamodel.molecular.pharmaco.PharmacoGene
import com.hartwig.findings.datamodel.PharmacoGenotype
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.finding.FindingStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

class PharmacoExtractionTest {

    private val genotype = TestFindingsFactory.createMinimalPharmacoGenotype().copy(
        gene = "DPYD",
        allele = "*1",
        alleleCount = 1,
        function = "Normal Function"
    )

    @Test
    fun `Should extract pharmaco`() {
        val reducedFunction = genotype.copy(allele = "*2A", function = "Reduced Function")
        assertThat(extract(listOf(genotype, reducedFunction))).containsExactly(
            PharmacoEntry(
                gene = PharmacoGene.DPYD,
                haplotypes = setOf(
                    Haplotype(allele = "*1", alleleCount = 1, function = HaplotypeFunction.NORMAL_FUNCTION),
                    Haplotype(allele = "*2A", alleleCount = 1, function = HaplotypeFunction.REDUCED_FUNCTION)
                )
            )
        )
    }

    @Test
    fun `Should remove UGT1A1`() {
        assertThat(extract(listOf(genotype.copy(gene = "UGT1A1")))).isEmpty()
    }

    @Test
    fun `Should throw exception when unexpected pharmaco gene`() {
        assertThatIllegalStateException().isThrownBy { extract(listOf(genotype.copy(gene = "CYP2D6"))) }
    }

    @Test
    fun `Should throw exception when unexpected haplotype function`() {
        assertThatIllegalStateException().isThrownBy { extract(listOf(genotype.copy(function = "Unknown"))) }
    }

    private fun extract(genotypes: List<PharmacoGenotype>) = PharmacoExtraction.extract(
        TestFindingsFactory.createMinimalFindingRecord()
            .copy(pharmacoGenotypes = TestFindingFactory.buildFindingsList(FindingStatus.Status.OK, genotypes))
    )
}
