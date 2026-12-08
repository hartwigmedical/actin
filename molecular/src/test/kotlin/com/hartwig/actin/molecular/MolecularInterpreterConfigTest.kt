package com.hartwig.actin.molecular

import org.apache.commons.cli.DefaultParser
import org.apache.commons.cli.ParseException
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class MolecularInterpreterConfigTest {

    @Test
    fun `Should not accept both an ORANGE and a findings json`() {
        val arguments = arrayOf("-orange_json", "orange.json", "-findings_json", "findings.json")
        val commandLine = DefaultParser().parse(MolecularInterpreterConfig.createOptions(), arguments)

        assertThatThrownBy { MolecularInterpreterConfig.createConfig(commandLine) }.isInstanceOf(ParseException::class.java)
    }
}
