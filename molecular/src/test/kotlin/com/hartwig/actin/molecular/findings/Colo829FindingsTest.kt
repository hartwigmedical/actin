package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.MolecularTest
import com.hartwig.actin.datamodel.molecular.RefGenomeVersion
import com.hartwig.actin.datamodel.molecular.driver.CopyNumberType
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.pharmaco.PharmacoGene
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.actin.testutil.ResourceLocator.resourceOnClasspath
import com.hartwig.findings.datamodel.FindingsJson
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.time.LocalDate

class Colo829FindingsTest {

    @Test
    fun `Should interpret COLO829 sample properties`() {
        assertThat(COLO829.sampleId).isEqualTo("COLO829v012T")
        assertThat(COLO829.date).isEqualTo(LocalDate.of(2025, 5, 7))
        assertThat(COLO829.refGenomeVersion).isEqualTo(RefGenomeVersion.V37)
        assertThat(COLO829.hasSufficientQuality).isTrue
        assertThat(COLO829.hasSufficientPurity).isTrue
    }

    @Test
    fun `Should interpret COLO829 variants`() {
        assertThat(COLO829.drivers.variants.map { Triple(it.event, it.isReportable, it.driverLikelihood) }).containsExactlyInAnyOrder(
            Triple("BRAF V600E", true, DriverLikelihood.HIGH),
            Triple("CDKN2A A68fs", true, DriverLikelihood.HIGH),
            Triple("GRIN2A A27S", true, DriverLikelihood.LOW),
            Triple("HDAC2 R409*", true, DriverLikelihood.MEDIUM),
            Triple("SF3B1 P718L", true, DriverLikelihood.LOW),
            Triple("TERT c.-125_-124delCCinsTT", true, DriverLikelihood.HIGH),
            Triple("TP63 M499I", true, DriverLikelihood.LOW)
        )
    }

    @Test
    fun `Should interpret COLO829 CDKN2A frameshift on both transcripts as one variant`() {
        val cdkn2a = COLO829.drivers.variants.single { it.gene == "CDKN2A" }
        assertThat(cdkn2a.canonicalImpact.transcriptId).isEqualTo("ENST00000498124")
        assertThat(cdkn2a.otherImpacts.map { it.transcriptId to it.hgvsProteinImpact }).containsExactly("ENST00000579755" to "p.G83fs")
    }

    @Test
    fun `Should interpret COLO829 PTEN partial deletion`() {
        val pten = COLO829.drivers.copyNumbers.single()
        assertThat(pten.event).isEqualTo("PTEN del")
        assertThat(pten.isReportable).isTrue
        assertThat(pten.canonicalImpact.type).isEqualTo(CopyNumberType.PARTIAL_DEL)
        assertThat(pten.canonicalImpact.minCopies).isEqualTo(0)
        assertThat(pten.canonicalImpact.maxCopies).isEqualTo(2)
    }

    @Test
    fun `Should not interpret COLO829 PTEN deletion breakends as disruptions since PTEN is deleted`() {
        assertThat(COLO829.drivers.disruptions).isEmpty()
        assertThat(COLO829.drivers.homozygousDisruptions).isEmpty()
    }

    @Test
    fun `Should interpret absence of COLO829 fusions and viruses`() {
        assertThat(COLO829.drivers.fusions).isEmpty()
        assertThat(COLO829.drivers.viruses).isEmpty()
    }

    @Test
    fun `Should interpret COLO829 characteristics`() {
        val characteristics = COLO829.characteristics
        assertThat(characteristics.purity).isEqualTo(0.99)
        assertThat(characteristics.ploidy).isEqualTo(3.0)
        assertThat(characteristics.predictedTumorOrigin?.cancerType()).isEqualTo("Skin: Melanoma")
        assertThat(characteristics.microsatelliteStability?.isUnstable).isFalse
        assertThat(characteristics.homologousRecombination?.isDeficient).isFalse
        assertThat(characteristics.tumorMutationalBurden?.isHigh).isTrue
        assertThat(characteristics.tumorMutationalLoad?.score).isEqualTo(192)
    }

    @Test
    fun `Should interpret COLO829 immunology and pharmaco`() {
        assertThat(COLO829.immunology?.isReliable).isTrue
        assertThat(COLO829.immunology?.hlaAlleles).hasSize(6)
        assertThat(COLO829.pharmaco.map { it.gene }).containsExactly(PharmacoGene.DPYD)
    }

    companion object {
        private val COLO829: MolecularTest = FindingsExtractor(TestGeneFilterFactory.createAlwaysValid())
            .interpret(FindingsJson().read(Path.of(resourceOnClasspath("findings/COLO829v012T.findings.json"))))
    }
}
