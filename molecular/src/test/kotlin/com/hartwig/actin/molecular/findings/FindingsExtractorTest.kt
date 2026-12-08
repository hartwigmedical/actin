package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.ExperimentType
import com.hartwig.actin.datamodel.molecular.MolecularTest
import com.hartwig.actin.datamodel.molecular.RefGenomeVersion
import com.hartwig.actin.molecular.evidence.actionability.ActionabilityConstants
import com.hartwig.actin.molecular.filter.TestGeneFilterFactory
import com.hartwig.findings.datamodel.Disruption
import com.hartwig.findings.datamodel.GainDeletion
import com.hartwig.findings.datamodel.Qc
import com.hartwig.findings.datamodel.SequencingScope
import com.hartwig.findings.datamodel.SmallVariant
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.finding.FindingStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalStateException
import org.junit.jupiter.api.Test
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
            germlineSmallVariants = TestFindingFactory.buildDriverFindingsList(notAvailable, emptyList<SmallVariant>()),
            germlineGainDeletions = TestFindingFactory.buildDriverFindingsList(notAvailable, emptyList<GainDeletion>()),
            germlineDisruptions = TestFindingFactory.buildDriverFindingsList(notAvailable, emptyList<Disruption>())
        )
        assertThat(extractor.interpret(record)).isNotNull()
    }

    private fun interpretWithQc(errors: Set<Qc.QcStatus>, warnings: Set<Qc.QcStatus>): MolecularTest {
        val qc = minimalRecord.qc.copy(isPass = errors.isEmpty(), errors = errors.toSortedSet(), warnings = warnings.toSortedSet())
        return extractor.interpret(minimalRecord.copy(qc = qc))
    }

    companion object {
        private val OK = FindingStatus.Status.OK
    }
}
