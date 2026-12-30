package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.pharmaco.Haplotype
import com.hartwig.actin.datamodel.molecular.pharmaco.HaplotypeFunction
import com.hartwig.actin.datamodel.molecular.pharmaco.PharmacoEntry
import com.hartwig.actin.datamodel.molecular.pharmaco.PharmacoGene
import com.hartwig.findings.datamodel.FindingRecord
import com.hartwig.findings.datamodel.PharmacoGenotype

object PharmacoExtraction {

    fun extract(record: FindingRecord): Set<PharmacoEntry> {
        return record.pharmacoGenotypes.findings.groupBy(PharmacoGenotype::gene)
            .map { (gene, genotypes) -> createPharmacoEntry(gene, genotypes) }
            .filterNot { it.gene == PharmacoGene.UGT1A1 }
            .toSet()
    }

    private fun createPharmacoEntry(gene: String, genotypes: List<PharmacoGenotype>): PharmacoEntry {
        return PharmacoEntry(
            gene = determineGene(gene),
            haplotypes = genotypes.map {
                Haplotype(
                    allele = it.allele,
                    alleleCount = it.alleleCount,
                    function = determineFunction(it.function)
                )
            }
                .toSet()
        )
    }

    private fun determineGene(gene: String): PharmacoGene {
        try {
            return PharmacoGene.valueOf(gene.uppercase())
        } catch (_: Exception) {
            throw IllegalStateException("Unexpected pharmaco gene: $gene ")
        }
    }

    private fun determineFunction(function: String): HaplotypeFunction {
        try {
            return HaplotypeFunction.valueOf(function.trim { it <= ' ' }.replace(" ".toRegex(), "_").uppercase())
        } catch (_: Exception) {
            throw IllegalStateException("Unexpected haplotype function: $function ")
        }
    }
}
