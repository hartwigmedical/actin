package com.hartwig.actin.molecular.findings

import com.hartwig.findings.datamodel.SmallVariant
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlin.math.abs

object VariantDedup {

    private const val EPSILON = 1e-10

    private val logger = KotlinLogging.logger {}
    private val PHASED_EFFECTS = setOf(SmallVariant.VariantEffect.PHASED_INFRAME_DELETION, SmallVariant.VariantEffect.PHASED_INFRAME_INSERTION)

    fun apply(variants: Set<SmallVariant>): Set<SmallVariant> {
        return variants.filter { variant -> include(variant, variants) }.toSet()
    }

    private fun include(variant: SmallVariant, variants: Set<SmallVariant>): Boolean {
        return if (hasPhasedEffect(variant) && isOutrankedBySameEffect(variants, variant)) {
            logger.debug { "Dedup'ing variant '${DriverEventFactory.variantEvent(variant)}'" }
            false
        } else {
            true
        }
    }

    private fun hasPhasedEffect(variant: SmallVariant): Boolean {
        return variant.transcriptImpact.effects.any { it in PHASED_EFFECTS }
    }

    private fun isOutrankedBySameEffect(variants: Set<SmallVariant>, variantToMatch: SmallVariant): Boolean {
        // We assume that variants with same effect have unique hgvs coding impact.
        val impactToMatch = variantToMatch.transcriptImpact
        val variantsWithSameEffect = variants.filter { variant ->
            variant.transcriptImpact.effects == impactToMatch.effects && variant.gene == variantToMatch.gene &&
                    variant.transcriptImpact.hgvsProteinImpact == impactToMatch.hgvsProteinImpact
        }

        val minVariantCopyNumber = variantsWithSameEffect.minOf(SmallVariant::variantCopyNumber)
        val bestHgvsCodingImpact = variantsWithSameEffect.filter { equal(it.variantCopyNumber, minVariantCopyNumber) }
            .maxOf { it.transcriptImpact.hgvsCodingImpact }

        val matchesMinVariantCopyNumber = equal(variantToMatch.variantCopyNumber, minVariantCopyNumber)
        val matchesBestHgvsCodingImpact = impactToMatch.hgvsCodingImpact == bestHgvsCodingImpact
        return !(matchesMinVariantCopyNumber && matchesBestHgvsCodingImpact)
    }

    private fun equal(first: Double, second: Double): Boolean {
        return abs(first - second) < EPSILON
    }
}
