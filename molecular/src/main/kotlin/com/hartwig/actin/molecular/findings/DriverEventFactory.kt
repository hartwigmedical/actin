package com.hartwig.actin.molecular.findings

import com.hartwig.actin.molecular.util.FormatFunctions
import com.hartwig.findings.datamodel.Disruption
import com.hartwig.findings.datamodel.Fusion
import com.hartwig.findings.datamodel.GainDeletion
import com.hartwig.findings.datamodel.HlaAllele
import com.hartwig.findings.datamodel.SmallVariant
import com.hartwig.findings.datamodel.Virus

object DriverEventFactory {

    fun variantEvent(variant: SmallVariant): String {
        return variant.gene + " " + impact(variant.transcriptImpact)
    }

    private fun impact(impact: SmallVariant.TranscriptImpact): String {
        return FormatFunctions.formatVariantImpact(
            impact.hgvsProteinImpact,
            impact.hgvsCodingImpact,
            impact.codingEffect == SmallVariant.CodingEffect.SPLICE,
            impact.effects.contains(SmallVariant.VariantEffect.UPSTREAM_GENE),
            impact.effects.joinToString("&")
        )
    }

    fun gainDeletionEvent(gainDeletion: GainDeletion): String {
        return when (gainDeletion.somaticType) {
            GainDeletion.Type.GAIN -> {
                when (gainDeletion.geneExtent) {
                    GainDeletion.GeneExtent.FULL_GENE -> gainDeletion.gene + " amp"
                    GainDeletion.GeneExtent.PARTIAL_GENE -> gainDeletion.gene + " partial amp"
                }
            }

            GainDeletion.Type.HOM_DEL -> gainDeletion.gene + " del"

            GainDeletion.Type.HET_DEL, GainDeletion.Type.CN_NEUTRAL_LOH, GainDeletion.Type.NONE -> {
                throw IllegalStateException("Cannot create an event for ${gainDeletion.gene} of copy number type ${gainDeletion.somaticType}")
            }
        }
    }

    fun geneCopyNumberEvent(gene: String): String {
        return "$gene copy number"
    }

    fun homozygousDisruptionEvent(disruption: Disruption): String {
        return disruption.gene + " hom disruption"
    }

    fun disruptionEvent(disruption: Disruption): String {
        return disruption.gene + " disruption"
    }

    fun fusionEvent(fusion: Fusion): String {
        return FormatFunctions.formatFusionEvent(
            geneUp = fusion.geneUp,
            exonUp = fusion.fusedExonUp,
            geneDown = fusion.geneDown,
            exonDown = fusion.fusedExonDown
        )
    }

    fun virusEvent(virus: Virus): String {
        val label = when (val oncogenicVirus = virus.oncogenicVirus) {
            null -> virus.name
            Virus.OncogenicVirus.HPV -> "$oncogenicVirus (${virus.name})"
            Virus.OncogenicVirus.MCV, Virus.OncogenicVirus.EBV, Virus.OncogenicVirus.HBV, Virus.OncogenicVirus.HHV8 -> oncogenicVirus.name
        }
        return "$label positive"
    }

    fun immunologyEvent(allele: HlaAllele): String {
        return "HLA-${allele.allele()}"
    }
}
