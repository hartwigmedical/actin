package com.hartwig.actin.molecular.findings

import com.hartwig.actin.datamodel.molecular.driver.CodingEffect
import com.hartwig.actin.datamodel.molecular.driver.GeneRole
import com.hartwig.actin.datamodel.molecular.driver.ProteinEffect
import com.hartwig.actin.datamodel.molecular.driver.TranscriptVariantImpact
import com.hartwig.actin.datamodel.molecular.driver.Variant
import com.hartwig.actin.datamodel.molecular.driver.VariantEffect
import com.hartwig.actin.datamodel.molecular.driver.VariantType
import com.hartwig.actin.molecular.filter.GeneFilter
import com.hartwig.actin.molecular.orange.AminoAcid
import com.hartwig.actin.molecular.util.ExtractionUtil
import com.hartwig.findings.datamodel.SmallVariant
import io.github.oshai.kotlinlogging.KotlinLogging

private const val ENSEMBL_TRANSCRIPT_IDENTIFIER: String = "ENST"

private val NONSENSE_OR_FRAMESHIFT_EFFECTS = setOf(
    SmallVariant.VariantEffect.FRAMESHIFT,
    SmallVariant.VariantEffect.START_LOST,
    SmallVariant.VariantEffect.STOP_GAINED,
    SmallVariant.VariantEffect.STOP_LOST
)
private val SPLICE_EFFECTS = setOf(SmallVariant.VariantEffect.SPLICE_ACCEPTOR, SmallVariant.VariantEffect.SPLICE_DONOR)
private val RELEVANT_CODING_EFFECTS = setOf(
    SmallVariant.CodingEffect.MISSENSE,
    SmallVariant.CodingEffect.SPLICE,
    SmallVariant.CodingEffect.NONSENSE_OR_FRAMESHIFT,
    SmallVariant.CodingEffect.SYNONYMOUS
)

private data class VariantPosition(val chromosome: String, val position: Int, val ref: String, val alt: String)

private data class TranscriptEntries(val main: SmallVariant, val canonical: SmallVariant?, val all: List<SmallVariant>) {

    fun isReportable(): Boolean {
        return all.any(::isReportable)
    }
}

class VariantExtractor(private val geneFilter: GeneFilter) {

    private val logger = KotlinLogging.logger {}

    fun extract(smallVariants: List<SmallVariant>): List<Variant> {
        val variants = smallVariants.groupBy { VariantPosition(it.chromosome, it.position, it.ref, it.alt) }
            .values
            .map(::toTranscriptEntries)
        val dedupedMainEntries = VariantDedup.apply(variants.map(TranscriptEntries::main).toSet())

        return variants.filter { it.main in dedupedMainEntries }
            .filter(::include)
            .map(::toVariant)
            .sorted()
    }

    private fun toTranscriptEntries(entries: List<SmallVariant>): TranscriptEntries {
        val canonical = entries.firstOrNull(SmallVariant::isCanonical)
        return TranscriptEntries(main = canonical ?: entries.first(), canonical = canonical, all = entries)
    }

    private fun include(variant: TranscriptEntries): Boolean {
        val main = variant.main
        val reportable = variant.isReportable()
        val geneIncluded = geneFilter.include(main.gene)
        if (reportable && !geneIncluded) {
            throw IllegalStateException(
                "Filtered a reported variant through gene filtering: '${DriverEventFactory.variantEvent(main)}'."
                        + " Please make sure '${main.gene}' is configured as a known gene."
            )
        }
        val coding = main.transcriptImpact.codingEffect in RELEVANT_CODING_EFFECTS
        return geneIncluded && (reportable || coding || main.transcriptImpact.inSpliceRegion)
    }

    private fun toVariant(variant: TranscriptEntries): Variant {
        val main = variant.main
        val event = DriverEventFactory.variantEvent(main)
        return Variant(
            chromosome = main.chromosome,
            position = main.position,
            ref = main.ref,
            alt = main.alt,
            type = determineVariantType(main),
            variantAlleleFrequency = main.adjustedVAF,
            canonicalImpact = extractCanonicalImpact(main),
            otherImpacts = extractOtherImpacts(variant),
            sourceEvent = event,
            variantCopyNumber = ExtractionUtil.keep3Digits(main.variantCopyNumber),
            totalCopyNumber = ExtractionUtil.keep3Digits(main.adjustedCopyNumber),
            isBiallelic = main.biallelic,
            clonalLikelihood = ExtractionUtil.keep3Digits(main.clonalLikelihood()),
            phaseGroups = main.localPhaseSets?.takeIf { it.isNotEmpty() }?.toSet(),
            exonSkippingIsConfirmed = false,
            isCancerAssociatedVariant = main.hotspot == SmallVariant.HotspotType.HOTSPOT,
            isReportable = variant.isReportable(),
            event = event,
            driverLikelihood = variant.canonical?.let { determineDriverLikelihood(it.driverInterpretation) },
            evidence = ExtractionUtil.noEvidence(),
            gene = main.gene,
            geneRole = GeneRole.UNKNOWN,
            proteinEffect = ProteinEffect.UNKNOWN,
            isAssociatedWithDrugResistance = null,
        )
    }

    internal fun determineVariantType(variant: SmallVariant): VariantType {
        return when (variant.type) {
            SmallVariant.VariantType.MNP -> VariantType.MNV
            SmallVariant.VariantType.SNP -> VariantType.SNV
            SmallVariant.VariantType.INDEL -> determineIndelType(variant)
            SmallVariant.VariantType.UNDEFINED -> throw IllegalStateException("Cannot convert variant type: ${variant.type}")
        }
    }

    private fun determineIndelType(variant: SmallVariant): VariantType {
        return when {
            variant.ref.length > variant.alt.length -> VariantType.DELETE
            variant.alt.length > variant.ref.length -> VariantType.INSERT
            else -> throw IllegalStateException("Cannot convert variant type: ${variant.type}")
        }
    }

    private fun extractCanonicalImpact(variant: SmallVariant): TranscriptVariantImpact {
        if (!isEnsemblTranscript(variant.transcriptImpact)) {
            logger.warn {
                "Canonical impact defined on non-ensembl transcript '${variant.transcriptImpact.transcript}' for variant " +
                        "'${DriverEventFactory.variantEvent(variant)}'"
            }
        }
        return toTranscriptImpact(variant.transcriptImpact, variant.gene)
    }

    private fun extractOtherImpacts(variant: TranscriptEntries): Set<TranscriptVariantImpact> {
        val mainTranscript = variant.main.transcriptImpact.transcript
        return variant.all.flatMap { listOfNotNull(it.transcriptImpact, it.otherImpact) }
            .filter { it.transcript != mainTranscript && isEnsemblTranscript(it) }
            .distinctBy(SmallVariant.TranscriptImpact::transcript)
            .map { toTranscriptImpact(it, variant.main.gene) }
            .toSet()
    }

    internal fun isEnsemblTranscript(impact: SmallVariant.TranscriptImpact): Boolean {
        return impact.transcript.startsWith(ENSEMBL_TRANSCRIPT_IDENTIFIER)
    }

    private fun toTranscriptImpact(impact: SmallVariant.TranscriptImpact, gene: String): TranscriptVariantImpact {
        val shouldAnnotateAsSpliceOverNonsenseOrFrameshift = shouldAnnotateAsSpliceOverNonsenseOrFrameshift(impact.effects, gene)

        return TranscriptVariantImpact(
            transcriptId = impact.transcript,
            hgvsCodingImpact = impact.hgvsCodingImpact,
            hgvsProteinImpact = if (shouldAnnotateAsSpliceOverNonsenseOrFrameshift) "p.?" else AminoAcid.forceSingleLetterAminoAcids(
                impact.hgvsProteinImpact
            ),
            affectedCodon = impact.affectedCodon,
            affectedExon = impact.affectedExon,
            inSpliceRegion = impact.inSpliceRegion,
            effects = impact.effects.map(::determineVariantEffect).toSet(),
            codingEffect = if (shouldAnnotateAsSpliceOverNonsenseOrFrameshift) CodingEffect.SPLICE else determineCodingEffect(
                impact.codingEffect
            )
        )
    }

    private fun shouldAnnotateAsSpliceOverNonsenseOrFrameshift(effects: Set<SmallVariant.VariantEffect>, gene: String): Boolean {
        return gene == "MET" && effects.any { it in SPLICE_EFFECTS } && effects.any { it in NONSENSE_OR_FRAMESHIFT_EFFECTS }
    }

    internal fun determineVariantEffect(effect: SmallVariant.VariantEffect): VariantEffect {
        return when (effect) {
            SmallVariant.VariantEffect.STOP_GAINED -> VariantEffect.STOP_GAINED
            SmallVariant.VariantEffect.STOP_LOST -> VariantEffect.STOP_LOST
            SmallVariant.VariantEffect.START_LOST -> VariantEffect.START_LOST
            SmallVariant.VariantEffect.FRAMESHIFT -> VariantEffect.FRAMESHIFT
            SmallVariant.VariantEffect.SPLICE_ACCEPTOR -> VariantEffect.SPLICE_ACCEPTOR
            SmallVariant.VariantEffect.SPLICE_DONOR -> VariantEffect.SPLICE_DONOR
            SmallVariant.VariantEffect.INFRAME_INSERTION -> VariantEffect.INFRAME_INSERTION
            SmallVariant.VariantEffect.INFRAME_DELETION -> VariantEffect.INFRAME_DELETION
            SmallVariant.VariantEffect.MISSENSE -> VariantEffect.MISSENSE
            SmallVariant.VariantEffect.PHASED_MISSENSE -> VariantEffect.PHASED_MISSENSE
            SmallVariant.VariantEffect.PHASED_INFRAME_INSERTION -> VariantEffect.PHASED_INFRAME_INSERTION
            SmallVariant.VariantEffect.PHASED_INFRAME_DELETION -> VariantEffect.PHASED_INFRAME_DELETION
            SmallVariant.VariantEffect.SYNONYMOUS -> VariantEffect.SYNONYMOUS
            SmallVariant.VariantEffect.PHASED_SYNONYMOUS -> VariantEffect.PHASED_SYNONYMOUS
            SmallVariant.VariantEffect.INTRONIC -> VariantEffect.INTRONIC
            SmallVariant.VariantEffect.FIVE_PRIME_UTR -> VariantEffect.FIVE_PRIME_UTR
            SmallVariant.VariantEffect.THREE_PRIME_UTR -> VariantEffect.THREE_PRIME_UTR
            SmallVariant.VariantEffect.UPSTREAM_GENE -> VariantEffect.UPSTREAM_GENE
            SmallVariant.VariantEffect.NON_CODING_TRANSCRIPT -> VariantEffect.NON_CODING_TRANSCRIPT
            SmallVariant.VariantEffect.OTHER -> VariantEffect.OTHER
        }
    }

    internal fun determineCodingEffect(codingEffect: SmallVariant.CodingEffect): CodingEffect? {
        return when (codingEffect) {
            SmallVariant.CodingEffect.NONSENSE_OR_FRAMESHIFT -> CodingEffect.NONSENSE_OR_FRAMESHIFT
            SmallVariant.CodingEffect.SPLICE -> CodingEffect.SPLICE
            SmallVariant.CodingEffect.MISSENSE -> CodingEffect.MISSENSE
            SmallVariant.CodingEffect.SYNONYMOUS -> CodingEffect.SYNONYMOUS
            SmallVariant.CodingEffect.NONE -> CodingEffect.NONE
            SmallVariant.CodingEffect.UNDEFINED -> null
        }
    }
}
