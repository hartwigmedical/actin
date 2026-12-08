package com.hartwig.actin.molecular.findings

import com.hartwig.findings.datamodel.Disruption
import com.hartwig.findings.datamodel.FindingRecord
import com.hartwig.findings.datamodel.FindingRecordBuilder
import com.hartwig.findings.datamodel.GainDeletion
import com.hartwig.findings.datamodel.SmallVariant
import com.hartwig.findings.datamodel.TestFindingFactory
import com.hartwig.findings.datamodel.TestFindingRecordFactory
import com.hartwig.findings.datamodel.driver.DriverFields
import com.hartwig.findings.datamodel.driver.DriverInterpretation
import com.hartwig.findings.datamodel.driver.ReportedStatus
import com.hartwig.findings.datamodel.finding.FindingStatus

object TestFindingsFactory {

    fun minimalFindingRecord(): FindingRecord {
        return minimalFindingRecordBuilder().build()
    }

    fun minimalFindingRecordBuilder(): FindingRecordBuilder {
        return TestFindingRecordFactory.createMinimalTestFindingRecordBuilder()
            .germlineSmallVariants(TestFindingFactory.buildDriverFindingsList(FindingStatus.Status.OK, emptyList<SmallVariant>()))
            .germlineGainDeletions(TestFindingFactory.buildDriverFindingsList(FindingStatus.Status.OK, emptyList<GainDeletion>()))
            .germlineDisruptions(TestFindingFactory.buildDriverFindingsList(FindingStatus.Status.OK, emptyList<Disruption>()))
            .pharmacoGenotypes(
                TestFindingFactory.buildFindingsList(
                    FindingStatus.Status.OK,
                    listOf(TestFindingFactory.pharmacoGenotypeBuilder().gene("DPYD").allele("*1").alleleCount(2).function("Normal Function").build())
                )
            )
    }

    fun driverFields(reportedStatus: ReportedStatus, driverInterpretation: DriverInterpretation = DriverInterpretation.HIGH): DriverFields {
        return TestFindingFactory.driverFieldsBuilder().reportedStatus(reportedStatus).driverInterpretation(driverInterpretation).build()
    }
}
