package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CopyNumber
import com.hartwig.actin.datamodel.molecular.driver.CopyNumberType
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.GeneRole
import com.hartwig.actin.datamodel.molecular.driver.ProteinEffect
import com.hartwig.actin.datamodel.molecular.driver.TranscriptCopyNumberImpact
import com.hartwig.actin.molecular.filter.GeneFilter
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.GainDeletion
import com.hartwig.findings.datamodel.driver.ReportedStatus
import kotlin.math.roundToInt

private val DRIVER_TYPES = setOf(GainDeletion.Type.GAIN, GainDeletion.Type.HOM_DEL)

class CopyNumberExtractor(private val geneFilter: GeneFilter) {

    fun extract(gainDeletions: List<GainDeletion>): List<CopyNumber> {
        return gainDeletions.groupBy(GainDeletion::gene)
            .filter { (gene, geneGainDeletions) ->
                val geneIncluded = geneFilter.include(gene)
                if (!geneIncluded && geneGainDeletions.any(::isDriver)) {
                    throw IllegalStateException(
                        "Filtered a reported copy number through gene filtering: $gene."
                                + " Please make sure $gene is configured as a known gene."
                    )
                }
                geneIncluded
            }
            .map { (gene, geneGainDeletions) -> toCopyNumber(gene, geneGainDeletions) }
            .sorted()
    }

    private fun toCopyNumber(gene: String, gainDeletions: List<GainDeletion>): CopyNumber {
        val drivers = gainDeletions.filter(::isDriver)
        val canonicalDriver = drivers.firstOrNull(GainDeletion::isCanonical)
        val otherDrivers = drivers.filter { it != canonicalDriver }
        val eventDriver = canonicalDriver ?: otherDrivers.firstOrNull()

        return CopyNumber(
            gene = gene,
            geneRole = GeneRole.UNKNOWN,
            proteinEffect = ProteinEffect.UNKNOWN,
            isAssociatedWithDrugResistance = null,
            isReportable = drivers.isNotEmpty(),
            event = eventDriver?.let(DriverEventFactory::gainDeletionEvent) ?: DriverEventFactory.geneCopyNumberEvent(gene),
            driverLikelihood = if (drivers.isNotEmpty()) DriverLikelihood.HIGH else null,
            evidence = ExtractionUtil.noEvidence(),
            canonicalImpact = canonicalDriver?.let(::toTypedImpact)
                ?: toUntypedImpact(gainDeletions.firstOrNull(GainDeletion::isCanonical) ?: gainDeletions.first()),
            otherImpacts = otherDrivers.map(::toTypedImpact).toSet()
        )
    }

    private fun isDriver(gainDeletion: GainDeletion): Boolean {
        return gainDeletion.reportedStatus == ReportedStatus.REPORTED && gainDeletion.somaticType in DRIVER_TYPES
    }

    private fun toTypedImpact(gainDeletion: GainDeletion): TranscriptCopyNumberImpact {
        return TranscriptCopyNumberImpact(
            transcriptId = gainDeletion.transcript,
            type = determineType(gainDeletion),
            minCopies = gainDeletion.tumorMinCopyNumber.roundToInt(),
            maxCopies = gainDeletion.tumorMaxCopyNumber.roundToInt()
        )
    }

    private fun toUntypedImpact(gainDeletion: GainDeletion): TranscriptCopyNumberImpact {
        return TranscriptCopyNumberImpact(
            transcriptId = "",
            type = CopyNumberType.NONE,
            minCopies = gainDeletion.tumorMinCopyNumber.roundToInt(),
            maxCopies = gainDeletion.tumorMaxCopyNumber.roundToInt()
        )
    }

    internal fun determineType(gainDeletion: GainDeletion): CopyNumberType {
        return when (gainDeletion.somaticType) {
            GainDeletion.Type.GAIN -> {
                when (gainDeletion.geneExtent) {
                    GainDeletion.GeneExtent.FULL_GENE -> CopyNumberType.FULL_GAIN
                    GainDeletion.GeneExtent.PARTIAL_GENE -> CopyNumberType.PARTIAL_GAIN
                }
            }

            GainDeletion.Type.HOM_DEL -> {
                when (gainDeletion.geneExtent) {
                    GainDeletion.GeneExtent.FULL_GENE -> CopyNumberType.FULL_DEL
                    GainDeletion.GeneExtent.PARTIAL_GENE -> CopyNumberType.PARTIAL_DEL
                }
            }

            GainDeletion.Type.HET_DEL, GainDeletion.Type.CN_NEUTRAL_LOH, GainDeletion.Type.NONE -> {
                throw IllegalStateException("Could not determine copy number type for gain/deletion type: ${gainDeletion.somaticType}")
            }
        }
    }
}
