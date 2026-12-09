package com.hartwig.actin.molecular.findings

import com.hartwig.findings.datamodel.SmallVariant
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class VariantDedupTest {

    @Test
    fun `Should work on empty set of variants`() {
        assertThat(VariantDedup.apply(emptySet())).isEmpty()
    }

    @Test
    fun `Should dedup variants that are interpreted as phased inframe`() {
        val variant1 = TestFindingsFactory.createMinimalSmallVariant().copy(
            gene = "EGFR",
            transcriptImpact = TestFindingsFactory.createMinimalTranscriptImpact().copy(
                hgvsCodingImpact = "c.1",
                hgvsProteinImpact = "p.Glu746_Pro753delinsMetSer",
                effects = sortedSetOf(SmallVariant.VariantEffect.PHASED_INFRAME_DELETION)
            ),
            variantCopyNumber = 0.9
        )
        val variant2 = variant1.copy(transcriptImpact = variant1.transcriptImpact.copy(hgvsCodingImpact = "c.2"), variantCopyNumber = 1.2)
        val variant3 = variant1.copy(transcriptImpact = variant1.transcriptImpact.copy(hgvsCodingImpact = "c.3"), variantCopyNumber = 0.9)
        val variant4 = TestFindingsFactory.createMinimalSmallVariant().copy(
            gene = "APC",
            transcriptImpact = TestFindingsFactory.createMinimalTranscriptImpact().copy(
                hgvsProteinImpact = "p.Met1fs",
                effects = sortedSetOf(SmallVariant.VariantEffect.FRAMESHIFT)
            ),
            variantCopyNumber = 0.8
        )

        val dedup = VariantDedup.apply(setOf(variant1, variant2, variant3, variant4))
        assertThat(dedup).containsExactlyInAnyOrder(variant3, variant4)
    }

    @Test
    fun `Should not dedup unrelated variants`() {
        val variant1 = TestFindingsFactory.createMinimalSmallVariant().copy(gene = "gene 1")
        val variant2 = TestFindingsFactory.createMinimalSmallVariant().copy(gene = "gene 2")

        assertThat(VariantDedup.apply(setOf(variant1, variant2))).containsExactlyInAnyOrder(variant1, variant2)
    }
}
