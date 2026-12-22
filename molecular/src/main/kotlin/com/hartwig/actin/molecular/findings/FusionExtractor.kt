package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.Fusion
import com.hartwig.actin.datamodel.molecular.driver.FusionDriverType
import com.hartwig.actin.datamodel.molecular.driver.ProteinEffect
import com.hartwig.actin.molecular.filter.GeneFilter
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.Fusion as FindingsFusion

class FusionExtractor(private val geneFilter: GeneFilter) {

    fun extract(fusions: List<FindingsFusion>): List<Fusion> {
        return fusions.filter { fusion ->
            val included = geneFilter.include(fusion.geneUp) || geneFilter.include(fusion.geneDown)
            if (!included && isReportable(fusion)) {
                throw IllegalStateException(
                    "Filtered a reported fusion '${fusion.geneUp}::${fusion.geneDown}' through gene filtering."
                            + " Please make sure either '${fusion.geneUp}' or '${fusion.geneDown}' is configured as a known gene."
                )
            }
            included
        }.map { fusion ->
            Fusion(
                isReportable = isReportable(fusion),
                event = DriverEventFactory.fusionEvent(fusion),
                driverLikelihood = determineDriverLikelihood(fusion.driverInterpretation),
                evidence = ExtractionUtil.noEvidence(),
                geneStart = fusion.geneUp,
                geneEnd = fusion.geneDown,
                driverType = determineDriverType(fusion.reportedType),
                proteinEffect = ProteinEffect.UNKNOWN,
                isAssociatedWithDrugResistance = null,
                geneTranscriptStart = fusion.geneTranscriptUp,
                geneTranscriptEnd = fusion.geneTranscriptDown,
                fusedExonUp = fusion.fusedExonUp,
                fusedExonDown = fusion.fusedExonDown,
                domainsKept = fusion.domainsKept.filter { it.isNotEmpty() },
                domainsLost = fusion.domainsLost.filter { it.isNotEmpty() },
            )
        }.sorted()
    }

    internal fun determineDriverType(fusionType: FindingsFusion.FusionType): FusionDriverType {
        return when (fusionType) {
            FindingsFusion.FusionType.NONE -> FusionDriverType.NONE
            FindingsFusion.FusionType.KNOWN_PAIR -> FusionDriverType.KNOWN_PAIR
            FindingsFusion.FusionType.PROMISCUOUS_5 -> FusionDriverType.PROMISCUOUS_5
            FindingsFusion.FusionType.PROMISCUOUS_3 -> FusionDriverType.PROMISCUOUS_3
            FindingsFusion.FusionType.PROMISCUOUS_BOTH -> FusionDriverType.PROMISCUOUS_BOTH
            FindingsFusion.FusionType.ENHANCER_KNOWN_PAIR -> FusionDriverType.KNOWN_PAIR_IG
            FindingsFusion.FusionType.ENHANCER_PROMISCUOUS -> FusionDriverType.PROMISCUOUS_IG
            FindingsFusion.FusionType.EXON_DEL_DUP -> FusionDriverType.KNOWN_PAIR_DEL_DUP
            FindingsFusion.FusionType.PROMISCUOUS_ENHANCER_TARGET -> FusionDriverType.PROMISCUOUS_ENHANCER_TARGET
        }
    }
}
