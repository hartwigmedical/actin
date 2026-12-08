package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.GeneRole
import com.hartwig.actin.datamodel.molecular.driver.HomozygousDisruption
import com.hartwig.actin.datamodel.molecular.driver.ProteinEffect
import com.hartwig.actin.molecular.filter.GeneFilter
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.Disruption

class HomozygousDisruptionExtractor(private val geneFilter: GeneFilter) {

    fun extract(disruptions: List<Disruption>): List<HomozygousDisruption> {
        val homozygousDisruptions = disruptions.filter(Disruption::isHomozygous)

        homozygousDisruptions.find { !geneFilter.include(it.gene) }
            ?.let { homozygousDisruption ->
                throw IllegalStateException(
                    "Filtered a reported homozygous disruption through gene filtering: '${homozygousDisruption.gene}'. "
                            + "Please make sure '${homozygousDisruption.gene}' is configured as a known gene."
                )
            }

        return homozygousDisruptions.map { homozygousDisruption ->
            HomozygousDisruption(
                gene = homozygousDisruption.gene,
                geneRole = GeneRole.UNKNOWN,
                proteinEffect = ProteinEffect.UNKNOWN,
                isAssociatedWithDrugResistance = null,
                isReportable = true,
                event = DriverEventFactory.homozygousDisruptionEvent(homozygousDisruption),
                driverLikelihood = DriverLikelihood.HIGH,
                evidence = ExtractionUtil.noEvidence(),
            )
        }
            .distinctBy { it.gene }
            .sorted()
    }
}
