package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.ExperimentType
import com.hartwig.actin.datamodel.molecular.MolecularTest
import com.hartwig.actin.datamodel.molecular.RefGenomeVersion
import com.hartwig.actin.molecular.MolecularExtractor
import com.hartwig.actin.molecular.evidence.actionability.ActionabilityConstants
import com.hartwig.actin.molecular.filter.GeneFilter
import com.hartwig.findings.datamodel.FindingRecord
import com.hartwig.findings.datamodel.Qc
import com.hartwig.findings.datamodel.SequencingScope
import com.hartwig.findings.datamodel.RefGenomeVersion as FindingsRefGenomeVersion

fun fromFindingsRefGenomeVersion(refGenomeVersion: FindingsRefGenomeVersion): RefGenomeVersion {
    return when (refGenomeVersion) {
        FindingsRefGenomeVersion.V37 -> RefGenomeVersion.V37
        FindingsRefGenomeVersion.V38 -> RefGenomeVersion.V38
    }
}

class FindingsExtractor(private val geneFilter: GeneFilter) : MolecularExtractor<FindingRecord, MolecularTest> {

    override fun extract(input: List<FindingRecord>): List<MolecularTest> {
        return input.map(::interpret)
    }

    fun interpret(record: FindingRecord): MolecularTest {
        validateFindingRecord(record)
        val qcStatuses = record.qc.errors + record.qc.warnings

        return MolecularTest(
            date = record.metaProperties.samplingDate,
            sampleId = record.metaProperties.sampleId,
            reportHash = null,
            experimentType = ExperimentType.HARTWIG_WHOLE_GENOME,
            testTypeDisplay = null,
            targetSpecification = null,
            refGenomeVersion = fromFindingsRefGenomeVersion(record.metaProperties.refGenomeVersion),
            containsTumorCells = containsTumorCells(qcStatuses),
            hasSufficientPurity = Qc.QcStatus.LOW_PURITY !in qcStatuses && containsTumorCells(qcStatuses),
            hasSufficientQuality = hasSufficientQuality(qcStatuses),
            isContaminated = isContaminated(qcStatuses),
            characteristics = CharacteristicsExtraction.extract(record),
            drivers = DriverExtractor.create(geneFilter).extract(record),
            immunology = ImmunologyExtraction.extract(record),
            pharmaco = PharmacoExtraction.extract(record),
            evidenceSource = ActionabilityConstants.EVIDENCE_SOURCE.display(),
            externalTrialSource = ActionabilityConstants.EXTERNAL_TRIAL_SOURCE.display(),
        )
    }

    private fun hasSufficientQuality(qcStatuses: Set<Qc.QcStatus>): Boolean {
        return containsTumorCells(qcStatuses) && !isContaminated(qcStatuses)
    }

    private fun containsTumorCells(qcStatuses: Set<Qc.QcStatus>): Boolean {
        return Qc.QcStatus.NO_TUMOR !in qcStatuses
    }

    private fun isContaminated(qcStatuses: Set<Qc.QcStatus>): Boolean {
        return Qc.QcStatus.CONTAMINATION in qcStatuses
    }

    private fun validateFindingRecord(record: FindingRecord) {
        val sequencingScope = record.metaProperties.sequencingScope
        if (sequencingScope != SequencingScope.WHOLE_GENOME) {
            throw IllegalStateException(
                "Sequencing scope of ${record.metaProperties.sampleId} is $sequencingScope. Only WGS is supported."
            )
        }
        throwIfGermlineFindingsPresent(record)
    }

    private fun throwIfGermlineFindingsPresent(record: FindingRecord) {
        val germlineListsWithFindings = mapOf(
            "germlineSmallVariants" to record.germlineSmallVariants.findings,
            "germlineGainDeletions" to record.germlineGainDeletions.findings,
            "germlineDisruptions" to record.germlineDisruptions.findings
        ).filterValues { it.isNotEmpty() }.keys

        if (germlineListsWithFindings.isNotEmpty()) {
            throw IllegalStateException(
                "${germlineListsWithFindings.joinToString()} must be empty because ACTIN only accepts findings without germline data"
            )
        }
    }
}
