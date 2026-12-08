package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.ExperimentType
import com.hartwig.actin.datamodel.molecular.MolecularTest
import com.hartwig.actin.datamodel.molecular.RefGenomeVersion
import com.hartwig.actin.datamodel.molecular.driver.CopyNumberType
import com.hartwig.actin.datamodel.molecular.driver.DriverLikelihood
import com.hartwig.actin.datamodel.molecular.pharmaco.PharmacoGene
import com.hartwig.actin.molecular.evidence.actionability.ActionabilityConstants
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.actin.testutil.ResourceLocator.resourceOnClasspath
import com.hartwig.findings.datamodel.FindingsJson
import com.hartwig.findings.datamodel.Qc
import com.hartwig.findings.datamodel.SequencingScope
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.finding.FindingStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.time.LocalDate
import com.hartwig.findings.datamodel.RefGenomeVersion as FindingsRefGenomeVersion

class FindingsExtractorTest {

    private val extractor = FindingsExtractor(TestGeneFilterFactory.createAlwaysValid())

    private val minimalRecord = TestFindingsFactory.createMinimalFindingRecord()

    @Test
    fun `Should not crash on minimal findings record`() {
        assertThat(extractor.interpret(minimalRecord)).isNotNull()
    }

    @Test
    fun `Should interpret sample properties`() {
        val metaProperties = minimalRecord.metaProperties.copy(
            sampleId = "sample",
            samplingDate = LocalDate.of(2025, 5, 7),
            refGenomeVersion = FindingsRefGenomeVersion.V38
        )

        val test = extractor.interpret(minimalRecord.copy(metaProperties = metaProperties))
        assertThat(test.sampleId).isEqualTo("sample")
        assertThat(test.date).isEqualTo(LocalDate.of(2025, 5, 7))
        assertThat(test.experimentType).isEqualTo(ExperimentType.HARTWIG_WHOLE_GENOME)
        assertThat(test.refGenomeVersion).isEqualTo(RefGenomeVersion.V38)
        assertThat(test.targetSpecification).isNull()
        assertThat(test.evidenceSource).isEqualTo(ActionabilityConstants.EVIDENCE_SOURCE.display())
        assertThat(test.externalTrialSource).isEqualTo(ActionabilityConstants.EXTERNAL_TRIAL_SOURCE.display())
    }

    @Test
    fun `Should be able to resolve all ref genome versions`() {
        FindingsRefGenomeVersion.entries.forEach { refGenomeVersion ->
            assertThat(fromFindingsRefGenomeVersion(refGenomeVersion).name).isEqualTo(refGenomeVersion.name)
        }
    }

    @Test
    fun `Should determine quality and purity to be sufficient when no QC issues are present`() {
        val test = interpretWithQc(errors = emptySet(), warnings = emptySet())
        assertThat(test.containsTumorCells).isTrue
        assertThat(test.isContaminated).isFalse
        assertThat(test.hasSufficientPurity).isTrue
        assertThat(test.hasSufficientQuality).isTrue
    }

    @Test
    fun `Should determine quality but not purity to be sufficient when low purity warning is present`() {
        val test = interpretWithQc(errors = emptySet(), warnings = setOf(Qc.QcStatus.LOW_PURITY))
        assertThat(test.hasSufficientPurity).isFalse
        assertThat(test.hasSufficientQuality).isTrue
    }

    @Test
    fun `Should determine quality and purity to be sufficient when other warning is present`() {
        val test = interpretWithQc(errors = emptySet(), warnings = setOf(Qc.QcStatus.DELETED_GENES))
        assertThat(test.hasSufficientPurity).isTrue
        assertThat(test.hasSufficientQuality).isTrue
    }

    @Test
    fun `Should determine quality and purity to be insufficient when no tumor is present`() {
        val test = interpretWithQc(errors = setOf(Qc.QcStatus.NO_TUMOR), warnings = emptySet())
        assertThat(test.containsTumorCells).isFalse
        assertThat(test.hasSufficientPurity).isFalse
        assertThat(test.hasSufficientQuality).isFalse
    }

    @Test
    fun `Should determine quality to be insufficient when sample is contaminated`() {
        val test = interpretWithQc(errors = setOf(Qc.QcStatus.CONTAMINATION), warnings = emptySet())
        assertThat(test.isContaminated).isTrue
        assertThat(test.hasSufficientPurity).isTrue
        assertThat(test.hasSufficientQuality).isFalse
    }

    @Test
    fun `Should throw exception on targeted findings`() {
        val targeted = minimalRecord.metaProperties.copy(sequencingScope = SequencingScope.TARGETED)
        val record = minimalRecord.copy(metaProperties = targeted)
        assertThatIllegalStateException().isThrownBy { extractor.interpret(record) }
    }

    @Test
    fun `Should throw exception on germline small variant present`() {
        val germlineVariants = listOf(TestFindingsFactory.createMinimalSmallVariant())
        val record = minimalRecord.copy(germlineSmallVariants = TestFindingFactory.buildDriverFindingsList(OK, germlineVariants))
        assertThatIllegalStateException().isThrownBy { extractor.interpret(record) }
    }

    @Test
    fun `Should throw exception on germline gain or deletion present`() {
        val germlineGainDeletions = listOf(TestFindingsFactory.createMinimalGainDeletion())
        val record = minimalRecord.copy(germlineGainDeletions = TestFindingFactory.buildDriverFindingsList(OK, germlineGainDeletions))
        assertThatIllegalStateException().isThrownBy { extractor.interpret(record) }
    }

    @Test
    fun `Should throw exception on germline disruption present`() {
        val germlineDisruptions = listOf(TestFindingsFactory.createMinimalDisruption())
        val record = minimalRecord.copy(germlineDisruptions = TestFindingFactory.buildDriverFindingsList(OK, germlineDisruptions))
        assertThatIllegalStateException().isThrownBy { extractor.interpret(record) }
    }

    @Test
    fun `Should accept germline findings that are not available`() {
        val notAvailable = FindingStatus.Status.NOT_AVAILABLE
        val record = minimalRecord.copy(
            germlineSmallVariants = TestFindingFactory.buildDriverFindingsList(notAvailable, emptyList()),
            germlineGainDeletions = TestFindingFactory.buildDriverFindingsList(notAvailable, emptyList()),
            germlineDisruptions = TestFindingFactory.buildDriverFindingsList(notAvailable, emptyList())
        )
        assertThat(extractor.interpret(record)).isNotNull()
    }

    @Test
    fun `Should interpret COLO sample properties`() {
        val COLO = extractor.interpret(COLO_RECORD)
        assertThat(COLO.sampleId).isEqualTo("COLO829v012T")
        assertThat(COLO.date).isEqualTo(LocalDate.of(2025, 5, 7))
        assertThat(COLO.refGenomeVersion).isEqualTo(RefGenomeVersion.V37)
        assertThat(COLO.hasSufficientQuality).isTrue
        assertThat(COLO.hasSufficientPurity).isTrue
    }

    @Test
    fun `Should interpret COLO variants`() {
        val variants = extractor.interpret(COLO_RECORD).drivers.variants
        assertThat(variants.map { Triple(it.event, it.isReportable, it.driverLikelihood) }).containsExactlyInAnyOrder(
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
    fun `Should interpret COLO CDKN2A frameshift on both transcripts as one variant`() {
        val cdkn2a = extractor.interpret(COLO_RECORD).drivers.variants.single { it.gene == "CDKN2A" }
        assertThat(cdkn2a.canonicalImpact.transcriptId).isEqualTo("ENST00000498124")
        assertThat(cdkn2a.otherImpacts.map { it.transcriptId to it.hgvsProteinImpact }).containsExactly("ENST00000579755" to "p.G83fs")
    }

    @Test
    fun `Should interpret COLO PTEN partial deletion`() {
        val pten = extractor.interpret(COLO_RECORD).drivers.copyNumbers.single()
        assertThat(pten.event).isEqualTo("PTEN del")
        assertThat(pten.isReportable).isTrue
        assertThat(pten.canonicalImpact.type).isEqualTo(CopyNumberType.PARTIAL_DEL)
        assertThat(pten.canonicalImpact.minCopies).isEqualTo(0)
        assertThat(pten.canonicalImpact.maxCopies).isEqualTo(2)
    }

    @Test
    fun `Should not interpret COLO PTEN deletion breakends as disruptions since PTEN is deleted`() {
        val drivers = extractor.interpret(COLO_RECORD).drivers
        assertThat(drivers.disruptions).isEmpty()
        assertThat(drivers.homozygousDisruptions).isEmpty()
    }

    @Test
    fun `Should interpret absence of COLO fusions and viruses`() {
        val drivers = extractor.interpret(COLO_RECORD).drivers
        assertThat(drivers.fusions).isEmpty()
        assertThat(drivers.viruses).isEmpty()
    }

    @Test
    fun `Should interpret COLO characteristics`() {
        val characteristics = extractor.interpret(COLO_RECORD).characteristics
        assertThat(characteristics.purity).isEqualTo(0.99)
        assertThat(characteristics.ploidy).isEqualTo(3.0)
        assertThat(characteristics.predictedTumorOrigin?.cancerType()).isEqualTo("Skin: Melanoma")
        assertThat(characteristics.microsatelliteStability?.isUnstable).isFalse
        assertThat(characteristics.homologousRecombination?.isDeficient).isFalse
        assertThat(characteristics.tumorMutationalBurden?.isHigh).isTrue
        assertThat(characteristics.tumorMutationalLoad?.score).isEqualTo(192)
    }

    @Test
    fun `Should interpret COLO immunology and pharmaco`() {
        val colo = extractor.interpret(COLO_RECORD)
        assertThat(colo.immunology?.isReliable).isTrue
        assertThat(colo.immunology?.hlaAlleles).hasSize(6)
        assertThat(colo.pharmaco.map { it.gene }).containsExactly(PharmacoGene.DPYD)
    }

    private fun interpretWithQc(errors: Set<Qc.QcStatus>, warnings: Set<Qc.QcStatus>): MolecularTest {
        val qc = minimalRecord.qc.copy(isPass = errors.isEmpty(), errors = errors.toSortedSet(), warnings = warnings.toSortedSet())
        return extractor.interpret(minimalRecord.copy(qc = qc))
    }

    companion object {
        private val OK = FindingStatus.Status.OK
        private val COLO_RECORD = FindingsJson().read(Path.of(resourceOnClasspath("findings/COLO829v012T.findings.json")))
    }
}
