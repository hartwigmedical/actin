package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CopyNumber
import com.hartwig.actin.datamodel.molecular.driver.Driver
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.Drivers
import com.hartwig.actin.molecular.filter.GeneFilter
import com.hartwig.findings.datamodel.FindingRecord
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.ReportedStatus
import io.github.oshai.kotlinlogging.KotlinLogging
import com.hartwig.findings.datamodel.driver.Driver as FindingsDriver

private val REPORTABLE_STATUSES = setOf(ReportedStatus.REPORTED, ReportedStatus.CANDIDATE)

internal fun isReportable(driver: FindingsDriver): Boolean {
    return driver.reportedStatus in REPORTABLE_STATUSES
}

internal fun determineDriverLikelihood(driverInterpretation: DriverInterpretation): DriverLikelihood? {
    return when (driverInterpretation) {
        DriverInterpretation.HIGH -> DriverLikelihood.HIGH
        DriverInterpretation.MEDIUM -> DriverLikelihood.MEDIUM
        DriverInterpretation.LOW -> DriverLikelihood.LOW
        DriverInterpretation.UNKNOWN -> null
    }
}

class DriverExtractor private constructor(
    private val variantExtractor: VariantExtractor,
    private val copyNumberExtractor: CopyNumberExtractor,
    private val homozygousDisruptionExtractor: HomozygousDisruptionExtractor,
    private val disruptionExtractor: DisruptionExtractor,
    private val fusionExtractor: FusionExtractor,
    private val virusExtractor: VirusExtractor
) {

    fun extract(record: FindingRecord): Drivers {
        val variants = variantExtractor.extract(record.somaticSmallVariants.findings)
        logger.info { " Extracted ${variants.size} variants of which ${reportableCount(variants)} reportable" }

        val copyNumbers = copyNumberExtractor.extract(record.somaticGainDeletions.findings)
        logger.info { " Extracted ${copyNumbers.size} copy numbers of which ${reportableCount(copyNumbers)} reportable" }

        val homozygousDisruptions = homozygousDisruptionExtractor.extract(record.somaticDisruptions.findings)
        logger.info { " Extracted ${homozygousDisruptions.size} homozygous disruptions of which ${reportableCount(homozygousDisruptions)} reportable" }

        val disruptions = disruptionExtractor.extract(record.somaticDisruptions.findings, reportableLostGenes(copyNumbers))
        logger.info { " Extracted ${disruptions.size} disruptions of which ${reportableCount(disruptions)} reportable" }

        val fusions = fusionExtractor.extract(record.fusions.findings)
        logger.info { " Extracted ${fusions.size} fusions of which ${reportableCount(fusions)} reportable" }

        val viruses = virusExtractor.extract(record.viruses.findings)
        logger.info { " Extracted ${viruses.size} viruses of which ${reportableCount(viruses)} reportable" }

        return Drivers(
            variants = variants,
            copyNumbers = copyNumbers,
            homozygousDisruptions = homozygousDisruptions,
            disruptions = disruptions,
            fusions = fusions,
            viruses = viruses
        )
    }

    internal fun reportableLostGenes(copyNumbers: Iterable<CopyNumber>): Set<String> {
        return copyNumbers.filter { copyNumber ->
            copyNumber.isReportable &&
                    (copyNumber.canonicalImpact.type.isDeletion || copyNumber.otherImpacts.any { it.type.isDeletion })
        }
            .map(CopyNumber::gene)
            .toSet()
    }

    internal fun <T : Driver> reportableCount(drivers: Collection<T>): Int {
        return drivers.count(Driver::isReportable)
    }

    companion object {
        private val logger = KotlinLogging.logger {}

        fun create(geneFilter: GeneFilter): DriverExtractor {
            return DriverExtractor(
                VariantExtractor(geneFilter),
                CopyNumberExtractor(geneFilter),
                HomozygousDisruptionExtractor(geneFilter),
                DisruptionExtractor(geneFilter),
                FusionExtractor(geneFilter),
                VirusExtractor()
            )
        }
    }
}
