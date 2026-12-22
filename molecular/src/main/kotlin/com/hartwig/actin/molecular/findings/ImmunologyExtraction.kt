package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.immunology.HlaAllele
import com.hartwig.actin.datamodel.molecular.immunology.MolecularImmunology
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.FindingRecord
import com.hartwig.findings.datamodel.HlaAllele as FindingsHlaAllele

object ImmunologyExtraction {

    private val QC_PASS = setOf(FindingsHlaAllele.QcStatus.PASS)

    fun extract(record: FindingRecord): MolecularImmunology {
        val alleles = record.hlaAlleles.findings
        return MolecularImmunology(isReliable = isQcPass(alleles), hlaAlleles = alleles.map(::toHlaAllele).toSet())
    }

    private fun isQcPass(alleles: List<FindingsHlaAllele>): Boolean {
        return alleles.isNotEmpty() && alleles.all { it.qcStatus == QC_PASS }
    }

    private fun toHlaAllele(allele: FindingsHlaAllele): HlaAllele {
        return HlaAllele(
            gene = allele.gene(),
            alleleGroup = allele.alleleGroup,
            hlaProtein = allele.hlaProtein,
            tumorCopyNumber = allele.tumorCopyNumber,
            hasSomaticMutations = allele.hasSomaticVariants(),
            evidence = ExtractionUtil.noEvidence(),
            event = DriverEventFactory.immunologyEvent(allele)
        )
    }
}
