package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CodingContext
import com.hartwig.actin.datamodel.molecular.driver.Disruption
import com.hartwig.actin.datamodel.molecular.driver.DisruptionType
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.GeneRole
import com.hartwig.actin.datamodel.molecular.driver.ProteinEffect
import com.hartwig.actin.datamodel.molecular.driver.RegionType
import com.hartwig.actin.molecular.filter.GeneFilter
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.Breakend
import com.hartwig.findings.datamodel.Disruption as FindingsDisruption

class DisruptionExtractor(private val geneFilter: GeneFilter) {

    fun extract(disruptions: List<FindingsDisruption>, lostGenes: Set<String>): List<Disruption> {
        val canonicalReportableSvIds = disruptions.filter { it.isCanonical && isReportable(it) }
            .flatMap(::breakends)
            .map(Breakend::svId)
            .toSet()

        return disruptions.flatMap { disruption -> breakends(disruption).map { breakend -> disruption to breakend } }
            .filter { (disruption, breakend) -> disruption.isCanonical || breakend.svId !in canonicalReportableSvIds }
            .filter { (_, breakend) -> breakend.disruptive }
            .filter { (disruption, _) ->
                val geneIncluded = geneFilter.include(disruption.gene)
                if (!geneIncluded && isReportable(disruption)) {
                    throw IllegalStateException(
                        "Filtered a reported breakend through gene filtering: '${DriverEventFactory.disruptionEvent(disruption)}'."
                                + " Please make sure '${disruption.gene}' is configured as a known gene."
                    )
                }
                geneIncluded && include(disruption, lostGenes)
            }
            .map { (disruption, breakend) -> toDisruption(disruption, breakend) }
            .sorted()
    }

    private fun breakends(disruption: FindingsDisruption): List<Breakend> {
        return listOfNotNull(disruption.breakendUp, disruption.breakendDown)
    }

    private fun include(disruption: FindingsDisruption, lostGenes: Set<String>): Boolean {
        return disruption.breakendType != FindingsDisruption.BreakendType.DEL || disruption.gene !in lostGenes
    }

    private fun toDisruption(disruption: FindingsDisruption, breakend: Breakend): Disruption {
        return Disruption(
            gene = disruption.gene,
            geneRole = GeneRole.UNKNOWN,
            proteinEffect = ProteinEffect.UNKNOWN,
            isAssociatedWithDrugResistance = null,
            isReportable = isReportable(disruption),
            event = DriverEventFactory.disruptionEvent(disruption),
            driverLikelihood = DriverLikelihood.LOW,
            evidence = ExtractionUtil.noEvidence(),
            type = determineDisruptionType(disruption.breakendType),
            junctionCopyNumber = ExtractionUtil.keep3Digits(breakend.junctionCopyNumber),
            undisruptedCopyNumber = correctUndisruptedCopyNumber(disruption, breakend)?.let { ExtractionUtil.keep3Digits(it) },
            regionType = determineRegionType(breakend.regionType),
            codingContext = determineCodingContext(breakend.codingType),
            clusterGroup = disruption.clusterId
                ?: throw IllegalStateException("No cluster ID for disruption of ${disruption.gene} by structural variant ${breakend.svId}")
        )
    }

    private fun correctUndisruptedCopyNumber(disruption: FindingsDisruption, breakend: Breakend): Double? {
        val undisruptedCopyNumber = disruption.undisruptedCopyNumber
        return when {
            undisruptedCopyNumber.isNaN() -> null

            disruption.breakendType == FindingsDisruption.BreakendType.DUP && disruption.type == FindingsDisruption.Type.HOM_DUP_DISRUPTION -> {
                (undisruptedCopyNumber - breakend.junctionCopyNumber).coerceAtLeast(0.0)
            }

            else -> undisruptedCopyNumber
        }
    }

    internal fun determineDisruptionType(type: FindingsDisruption.BreakendType): DisruptionType {
        return when (type) {
            FindingsDisruption.BreakendType.BND -> DisruptionType.BND
            FindingsDisruption.BreakendType.DEL -> DisruptionType.DEL
            FindingsDisruption.BreakendType.DUP -> DisruptionType.DUP
            FindingsDisruption.BreakendType.INF -> DisruptionType.INF
            FindingsDisruption.BreakendType.INS -> DisruptionType.INS
            FindingsDisruption.BreakendType.INV -> DisruptionType.INV
            FindingsDisruption.BreakendType.SGL -> DisruptionType.SGL
        }
    }

    internal fun determineRegionType(regionType: Breakend.TranscriptRegionType): RegionType {
        return when (regionType) {
            Breakend.TranscriptRegionType.UPSTREAM -> RegionType.UPSTREAM
            Breakend.TranscriptRegionType.EXONIC -> RegionType.EXONIC
            Breakend.TranscriptRegionType.INTRONIC -> RegionType.INTRONIC
            Breakend.TranscriptRegionType.IG -> RegionType.IG
            Breakend.TranscriptRegionType.DOWNSTREAM -> RegionType.DOWNSTREAM
            Breakend.TranscriptRegionType.UNKNOWN -> throw IllegalStateException("Cannot determine region type for breakend region type: $regionType")
        }
    }

    internal fun determineCodingContext(codingType: Breakend.TranscriptCodingType): CodingContext {
        return when (codingType) {
            Breakend.TranscriptCodingType.CODING -> CodingContext.CODING
            Breakend.TranscriptCodingType.UTR_5P -> CodingContext.UTR_5P
            Breakend.TranscriptCodingType.UTR_3P -> CodingContext.UTR_3P
            Breakend.TranscriptCodingType.NON_CODING -> CodingContext.NON_CODING
            Breakend.TranscriptCodingType.ENHANCER -> CodingContext.ENHANCER
            Breakend.TranscriptCodingType.UNKNOWN -> throw IllegalStateException("Cannot determine coding context for breakend coding type: $codingType")
        }
    }
}
