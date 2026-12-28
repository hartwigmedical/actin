package com.hartwig.actin.algo.evaluation.tumor

import com.hartwig.actin.algo.doid.DoidConstants
import com.hartwig.actin.algo.evaluation.util.ValueComparison.stringCaseInsensitivelyMatchesQueryCollection
import com.hartwig.actin.datamodel.algo.EvaluationResult
import com.hartwig.actin.doid.DoidModel
import io.github.oshai.kotlinlogging.KotlinLogging

object DoidEvaluationFunctions {

    private val logger = KotlinLogging.logger {}

    fun hasConfiguredDoids(tumorDoids: Set<String>?): Boolean {
        return !tumorDoids.isNullOrEmpty()
    }

    fun isOfDoidType(doidModel: DoidModel, tumorDoids: Set<String>?, doidToMatch: String): Boolean {
        return isOfAtLeastOneDoidType(doidModel, tumorDoids, setOf(doidToMatch))
    }

    fun isNsclc(doidModel: DoidModel, tumorDoids: Set<String>?): Boolean {
        return isOfDoidType(doidModel, tumorDoids, DoidConstants.LUNG_NON_SMALL_CELL_CARCINOMA_DOID)
    }

    fun isOfAtLeastOneDoidType(doidModel: DoidModel, tumorDoids: Set<String>?, doidsToMatch: Set<String>): Boolean {
        return setsIntersect(createFullExpandedParentsDoidTree(doidModel, tumorDoids), doidsToMatch)
    }

    fun isOfAtLeastOneDoidTerm(doidModel: DoidModel, tumorDoids: Set<String>?, doidTermsToMatch: Set<String>): Boolean {
        return createFullExpandedParentsDoidTree(doidModel, tumorDoids).any { doid ->
            val term = doidModel.resolveTermForDoid(doid)
            if (term == null) {
                logger.warn { "Could not resolve term for doid '$doid'" }
                false
            } else {
                stringCaseInsensitivelyMatchesQueryCollection(term, doidTermsToMatch)
            }
        }
    }

    fun isOfExactDoid(tumorDoids: Set<String>?, doidToMatch: String): Boolean {
        return tumorDoids == setOf(doidToMatch)
    }

    fun isOfDoidCombinationType(tumorDoids: Set<String>?, validDoidCombination: Set<String>): Boolean {
        return hasAtLeastOneCombinationOfDoids(tumorDoids, setOf(validDoidCombination))
    }

    fun isOfExclusiveDoidType(doidModel: DoidModel, tumorDoids: Set<String>?, doidToMatch: String): Boolean {
        return evaluateAllDoidsMatchWithFailAndWarns(
            doidModel, tumorDoids, setOf(doidToMatch), emptySet(), emptySet()
        ) == EvaluationResult.PASS
    }

    fun evaluateAllDoidsMatchWithFailAndWarns(
        doidModel: DoidModel, tumorDoids: Set<String>?, doidsToMatch: Set<String>, failDoids: Set<String>, warnDoids: Set<String>
    ): EvaluationResult {
        if (tumorDoids == null) {
            return EvaluationResult.FAIL
        }
        val (allDoidsMatch, hasFailDoid, hasWarnDoid) = tumorDoids.map { doid ->
            val expandedDoids = doidModel.doidWithParents(doid)
            Triple(
                setsIntersect(expandedDoids, doidsToMatch),
                setsIntersect(expandedDoids, failDoids),
                setsIntersect(expandedDoids, warnDoids)
            )
        }.reduce { acc, triple -> Triple(acc.first && triple.first, acc.second || triple.second, acc.third || triple.third) }

        return when {
            !allDoidsMatch || hasFailDoid -> EvaluationResult.FAIL
            hasWarnDoid -> EvaluationResult.WARN
            else -> EvaluationResult.PASS
        }
    }

    fun hasAtLeastOneCombinationOfDoids(tumorDoids: Set<String>?, validDoidCombinations: Set<Set<String>>): Boolean {
        return tumorDoids != null && validDoidCombinations.any(tumorDoids::containsAll)
    }

    fun createFullExpandedParentsDoidTree(doidModel: DoidModel, doidsToExpand: Set<String>?): Set<String> {
        return doidsToExpand?.flatMap(doidModel::doidWithParents)?.toSet() ?: emptySet()
    }

    fun createFullExpandedChildrenDoidTree(doidModel: DoidModel, doidsToExpand: Set<String>?, doidsToExclude: Set<String> = emptySet()): Set<String> {
        return doidsToExpand?.flatMap { doid -> doidModel.doidWithChildren(doid, doidsToExclude) }?.toSet() ?: emptySet()
    }

    private fun <T> setsIntersect(setA: Set<T>, setB: Set<T>): Boolean {
        return setA.intersect(setB).isNotEmpty()
    }
}