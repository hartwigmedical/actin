package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.driver.VirusType
import com.hartwig.findings.datamodel.Virus
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.ReportedStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class VirusExtractorTest {

    private val extractor = VirusExtractor()

    private val virus = TestFindingsFactory.createMinimalVirus().copy(
        driver = TestFindingsFactory.driverFields(ReportedStatus.REPORTED, DriverInterpretation.HIGH),
        name = "Human papillomavirus type 16",
        oncogenicVirus = Virus.OncogenicVirus.HPV,
        integrations = 2,
        qcStatus = Virus.VirusBreakendQCStatus.NO_ABNORMALITIES
    )

    @Test
    fun `Should extract viruses`() {
        val extracted = extractor.extract(listOf(virus)).single()
        assertThat(extracted.name).isEqualTo("Human papillomavirus type 16")
        assertThat(extracted.type).isEqualTo(VirusType.HPV)
        assertThat(extracted.isReliable).isTrue
        assertThat(extracted.integrations).isEqualTo(2)
        assertThat(extracted.isReportable).isTrue
        assertThat(extracted.event).isEqualTo("HPV (Human papillomavirus type 16) positive")
        assertThat(extracted.driverLikelihood).isEqualTo(DriverLikelihood.HIGH)
    }

    @Test
    fun `Should consider virus with QC abnormalities unreliable`() {
        val lowCoverage = virus.copy(qcStatus = Virus.VirusBreakendQCStatus.LOW_VIRAL_COVERAGE)
        assertThat(extractor.extract(listOf(lowCoverage)).single().isReliable).isFalse
    }

    @Test
    fun `Should not consider unreported virus reportable`() {
        val unreported = virus.copy(driver = TestFindingsFactory.driverFields(ReportedStatus.NOT_REPORTED))
        assertThat(extractor.extract(listOf(unreported)).single().isReportable).isFalse
    }

    @Test
    fun `Should determine type for all oncogenic viruses`() {
        assertThat(extractor.determineType(null)).isEqualTo(VirusType.OTHER)
        Virus.OncogenicVirus.entries.forEach { oncogenicVirus ->
            assertThat(extractor.determineType(oncogenicVirus).name).isEqualTo(oncogenicVirus.name)
        }
    }
}
