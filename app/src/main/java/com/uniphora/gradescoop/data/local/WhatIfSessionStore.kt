package com.uniphora.gradescoop.data.local

import java.util.concurrent.ConcurrentHashMap

/** In-memory last What-If slider positions per course (survives leaving the screen). */
class WhatIfSessionStore {
    data class Session(
        val scores: Map<Long, Double?>,
        val pinnedIds: Set<Long>
    )

    private val byCourse = ConcurrentHashMap<Long, Session>()

    fun load(courseId: Long): Session? = byCourse[courseId]

    fun save(courseId: Long, scores: Map<Long, Double?>, pinnedIds: Set<Long>) {
        byCourse[courseId] = Session(scores = scores.toMap(), pinnedIds = pinnedIds.toSet())
    }

    fun clear(courseId: Long) {
        byCourse.remove(courseId)
    }
}
