package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.findings.datamodel.TestFindingFactory
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test

class HomozygousDisruptionExtractorTest {

    private val extractor = HomozygousDisruptionExtractor(TestGeneFilterFactory.createAlwaysValid())

    private val homozygousDisruption = TestFindingFactory.homozygousDisruptionBuilder().gene("gene 1").build()

    @Test
    fun `Should extract homozygous disruptions`() {
        val extracted = extractor.extract(listOf(homozygousDisruption)).single()
        assertThat(extracted.gene).isEqualTo("gene 1")
        assertThat(extracted.isReportable).isTrue
        assertThat(extracted.driverLikelihood).isEqualTo(DriverLikelihood.HIGH)
        assertThat(extracted.event).isEqualTo("gene 1 hom disruption")
    }

    @Test
    fun `Should not extract disruptions that are not homozygous`() {
        val disruption = TestFindingFactory.disruptionBuilder().gene("gene 1").build()
        assertThat(extractor.extract(listOf(disruption))).isEmpty()
    }

    @Test
    fun `Should extract only 1 homozygous disruption if both canonical and non-canonical disruption are present`() {
        val nonCanonical = homozygousDisruption.copy(isCanonical = false, transcript = "other transcript")
        assertThat(extractor.extract(listOf(homozygousDisruption, nonCanonical))).hasSize(1)
    }

    @Test
    fun `Should throw exception when filtering reported homozygous disruption`() {
        val extractor = HomozygousDisruptionExtractor(TestGeneFilterFactory.createNeverValid())
        assertThatIllegalStateException().isThrownBy { extractor.extract(listOf(homozygousDisruption)) }
    }
}
