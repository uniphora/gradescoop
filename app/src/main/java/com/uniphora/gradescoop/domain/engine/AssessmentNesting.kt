package com.uniphora.gradescoop.domain.engine

import com.uniphora.gradescoop.domain.model.Assessment
import kotlin.math.abs

/**
 * Nested assessment helpers.
 *
 * Child [Assessment.weightPercent] values are relative to the parent (ideally sum ≈ 100).
 * Course-level GPA math only sees resolved root assessments.
 */
object AssessmentNesting {

    const val MAX_DEPTH = 5

    fun childrenOf(all: List<Assessment>, parentId: Long?): List<Assessment> =
        all.filter { it.parentId == parentId }.sortedBy { it.sortOrder }

    fun roots(all: List<Assessment>): List<Assessment> = childrenOf(all, null)

    fun byParent(all: List<Assessment>): Map<Long?, List<Assessment>> =
        all.groupBy { it.parentId }.mapValues { (_, list) -> list.sortedBy { it.sortOrder } }

    fun depthOf(assessmentId: Long, all: List<Assessment>): Int {
        val parents = all.associateBy { it.id }
        var depth = 1
        var current = parents[assessmentId]
        while (current?.parentId != null) {
            depth++
            current = parents[current.parentId]
            if (depth > MAX_DEPTH + 2) break
        }
        return depth
    }

    fun canAddChild(parentId: Long, all: List<Assessment>): Boolean =
        depthOf(parentId, all) < MAX_DEPTH

    /**
     * Resolve a node’s effective percent from its own score or graded children (recursively).
     * Returns null when nothing graded under this subtree / leaf.
     */
    fun resolvedPercent(node: Assessment, byParent: Map<Long?, List<Assessment>>): Double? {
        val kids = byParent[node.id].orEmpty()
        if (kids.isEmpty()) return node.percentScore
        val graded = kids.mapNotNull { child ->
            resolvedPercent(child, byParent)?.let { pct -> pct to child.weightPercent }
        }
        if (graded.isEmpty()) return null
        val wSum = graded.sumOf { it.second }
        if (wSum <= 0.0) return null
        return graded.sumOf { it.first * it.second } / wSum
    }

    /** Roots with earnedScore replaced by the nested resolution (for course GPA math). */
    fun flattenForCourse(all: List<Assessment>): List<Assessment> {
        val byParent = byParent(all)
        return roots(all).map { root ->
            val pct = resolvedPercent(root, byParent)
            val earned = pct?.let { it / 100.0 * root.maxScore }
            root.copy(earnedScore = earned)
        }
    }

    data class FillPlan(
        val updates: List<Assessment>,
        /** True when every direct child already had a score — caller should confirm before applying. */
        val requiresConfirm: Boolean
    )

    /**
     * Goal-seek child scores so their weighted average equals [targetPercent].
     * - Partial/unset children: fill only unset with the same percent.
     * - All children set: proposes replacing all with the equal fill (requiresConfirm = true).
     */
    fun planFillChildren(
        parent: Assessment,
        all: List<Assessment>,
        targetPercent: Double,
        replaceAllIfSet: Boolean
    ): FillPlan {
        val kids = childrenOf(all, parent.id)
        if (kids.isEmpty()) {
            val earned = targetPercent / 100.0 * parent.maxScore
            return FillPlan(listOf(parent.copy(earnedScore = earned)), requiresConfirm = false)
        }

        val unset = kids.filter { resolvedPercent(it, byParent(all)) == null }
        val setKids = kids.filter { resolvedPercent(it, byParent(all)) != null }
        val totalW = kids.sumOf { it.weightPercent }.coerceAtLeast(0.0001)

        if (unset.isEmpty()) {
            if (!replaceAllIfSet) return FillPlan(emptyList(), requiresConfirm = true)
            val equal = targetPercent
            val updates = kids.map { child ->
                child.copy(earnedScore = equal / 100.0 * child.maxScore)
            } + parent.copy(earnedScore = targetPercent / 100.0 * parent.maxScore)
            return FillPlan(updates, requiresConfirm = true)
        }

        // Keep set children; solve equal fill S for unset weights.
        val setContribution = setKids.sumOf { child ->
            (resolvedPercent(child, byParent(all)) ?: 0.0) * child.weightPercent
        }
        val unsetW = unset.sumOf { it.weightPercent }.coerceAtLeast(0.0001)
        val needed = ((targetPercent * totalW) - setContribution) / unsetW
        val fillPct = needed.coerceIn(0.0, 150.0)
        val updates = unset.map { child ->
            child.copy(earnedScore = fillPct / 100.0 * child.maxScore)
        } + parent.copy(earnedScore = targetPercent / 100.0 * parent.maxScore)
        return FillPlan(updates, requiresConfirm = false)
    }

    /** Uniform fill percent for every ungraded leaf/root under [all] to hit course target. */
    fun goalNeededOnUngraded(flatRoots: List<Assessment>, targetMinPercent: Double): Double? {
        val rem = flatRoots.filter { it.earnedScore == null }.sumOf { it.weightPercent }
        if (rem <= 0.0) return null
        val banked = flatRoots.filter { it.earnedScore != null }
            .sumOf { (it.percentScore ?: 0.0) * it.weightPercent } / 100.0
        val neededContribution = targetMinPercent - banked
        return ((neededContribution / rem) * 100.0).coerceIn(0.0, 150.0)
    }

    /**
     * Seed what-if scores: pin logged leaves/nodes, fill unlogged with [defaultPercent] of maxScore.
     * Parents with children are not written (derived); only scoreable nodes (no children) get entries.
     * If a parent has no children, it is scoreable.
     */
    fun seedWhatIfScores(
        all: List<Assessment>,
        defaultPercent: Double?
    ): Map<Long, Double?> {
        val byParent = byParent(all)
        val out = linkedMapOf<Long, Double?>()
        all.forEach { node ->
            val kids = byParent[node.id].orEmpty()
            if (kids.isNotEmpty()) return@forEach
            when {
                node.earnedScore != null -> out[node.id] = node.earnedScore
                defaultPercent != null -> out[node.id] = defaultPercent / 100.0 * node.maxScore
                else -> Unit
            }
        }
        return out
    }

    fun descendantIds(rootId: Long, all: List<Assessment>): Set<Long> {
        val byParent = byParent(all)
        val out = mutableSetOf<Long>()
        fun walk(id: Long) {
            byParent[id].orEmpty().forEach { child ->
                out += child.id
                walk(child.id)
            }
        }
        walk(rootId)
        return out
    }

    fun nearlyEqual(a: Double, b: Double, eps: Double = 0.05): Boolean = abs(a - b) <= eps

    /** Sum of direct children's relative weights (ideally ~100). */
    fun childrenWeightSum(parentId: Long, all: List<Assessment>): Double =
        childrenOf(all, parentId).sumOf { it.weightPercent }

    /** Direct children exist and their relative weights don't land near 100%. */
    fun childrenWeightMismatch(parentId: Long, all: List<Assessment>, eps: Double = 0.5): Boolean {
        val kids = childrenOf(all, parentId)
        if (kids.isEmpty()) return false
        return !nearlyEqual(childrenWeightSum(parentId, all), 100.0, eps)
    }

    /**
     * True if this node’s children mis-sum, or any descendant parent does.
     * Used to bubble a red warning up to top-level assessments.
     */
    fun subtreeHasWeightWarning(nodeId: Long, all: List<Assessment>): Boolean {
        if (childrenWeightMismatch(nodeId, all)) return true
        return childrenOf(all, nodeId).any { subtreeHasWeightWarning(it.id, all) }
    }

    /**
     * Absolute course weight for [node]: root weight, or product of relative shares
     * along the ancestor chain (e.g. 30% × 50% = 15%).
     */
    fun absoluteCourseWeight(node: Assessment, all: List<Assessment>): Double {
        val byId = all.associateBy { it.id }
        var abs = node.weightPercent
        var parentId = node.parentId
        while (parentId != null) {
            val parent = byId[parentId] ?: break
            abs = abs * parent.weightPercent / 100.0
            parentId = parent.parentId
        }
        return abs
    }

    /**
     * Equal relative weights for every direct child of [parentId], summing to 100.
     * Returns updated child copies (does not write to DB).
     */
    fun evenlySplitChildren(parentId: Long, all: List<Assessment>): List<Assessment> {
        val kids = childrenOf(all, parentId)
        if (kids.isEmpty()) return emptyList()
        val n = kids.size
        var allocated = 0.0
        return kids.mapIndexed { index, child ->
            val w = if (index == n - 1) {
                (100.0 - allocated).coerceAtLeast(0.0)
            } else {
                val raw = (1000.0 / n).toInt() / 10.0 // one decimal
                allocated += raw
                raw
            }
            child.copy(weightPercent = w)
        }
    }
}
