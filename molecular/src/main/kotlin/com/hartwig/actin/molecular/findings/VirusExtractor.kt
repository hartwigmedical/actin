package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.Virus
import com.hartwig.actin.datamodel.molecular.driver.VirusType
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.Virus as FindingsVirus

class VirusExtractor {

    fun extract(viruses: List<FindingsVirus>): List<Virus> {
        return viruses.map { virus ->
            Virus(
                name = virus.name,
                type = determineType(virus.oncogenicVirus),
                isReliable = virus.qcStatus == FindingsVirus.VirusBreakendQCStatus.NO_ABNORMALITIES,
                integrations = virus.integrations,
                isReportable = isReportable(virus),
                event = DriverEventFactory.virusEvent(virus),
                driverLikelihood = determineDriverLikelihood(virus.driverInterpretation),
                evidence = ExtractionUtil.noEvidence(),
            )
        }.sorted()
    }

    internal fun determineType(oncogenicVirus: FindingsVirus.OncogenicVirus?): VirusType {
        return when (oncogenicVirus) {
            null -> VirusType.OTHER
            FindingsVirus.OncogenicVirus.MCV -> VirusType.MCV
            FindingsVirus.OncogenicVirus.EBV -> VirusType.EBV
            FindingsVirus.OncogenicVirus.HPV -> VirusType.HPV
            FindingsVirus.OncogenicVirus.HBV -> VirusType.HBV
            FindingsVirus.OncogenicVirus.HHV8 -> VirusType.HHV8
        }
    }
}
