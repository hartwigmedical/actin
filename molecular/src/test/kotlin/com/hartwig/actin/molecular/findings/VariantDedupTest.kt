package com.hartwig.actin.molecular.findings

import com.hartwig.findings.datamodel.SmallVariant
import com.hartwig.findings.datamodel.TestFindingFactory
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class VariantDedupTest {

    @Test
    fun `Should work on empty set of variants`() {
        assertThat(VariantDedup.apply(emptySet())).isEmpty()
    }

    @Test
    fun `Should dedup variants that are interpreted as phased inframe`() {
        val variant1 = TestFindingFactory.smallVariantBuilder()
            .gene("EGFR")
            .transcriptImpact(
                TestFindingFactory.transcriptImpactBuilder()
                    .hgvsCodingImpact("c.1")
                    .hgvsProteinImpact("p.Glu746_Pro753delinsMetSer")
                    .effects(sortedSetOf(SmallVariant.VariantEffect.PHASED_INFRAME_DELETION))
                    .build()
            )
            .variantCopyNumber(0.9)
            .build()
        val variant2 = variant1.copy(transcriptImpact = variant1.transcriptImpact.copy(hgvsCodingImpact = "c.2"), variantCopyNumber = 1.2)
        val variant3 = variant1.copy(transcriptImpact = variant1.transcriptImpact.copy(hgvsCodingImpact = "c.3"), variantCopyNumber = 0.9)
        val variant4 = TestFindingFactory.smallVariantBuilder()
            .gene("APC")
            .transcriptImpact(
                TestFindingFactory.transcriptImpactBuilder()
                    .hgvsProteinImpact("p.Met1fs")
                    .effects(sortedSetOf(SmallVariant.VariantEffect.FRAMESHIFT))
                    .build()
            )
            .variantCopyNumber(0.8)
            .build()

        val dedup = VariantDedup.apply(setOf(variant1, variant2, variant3, variant4))
        assertThat(dedup).containsExactlyInAnyOrder(variant3, variant4)
    }

    @Test
    fun `Should not dedup unrelated variants`() {
        val variant1 = TestFindingFactory.smallVariantBuilder().gene("gene 1").build()
        val variant2 = TestFindingFactory.smallVariantBuilder().gene("gene 2").build()

        assertThat(VariantDedup.apply(setOf(variant1, variant2))).containsExactlyInAnyOrder(variant1, variant2)
    }
}
