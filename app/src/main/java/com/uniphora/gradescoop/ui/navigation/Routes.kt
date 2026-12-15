package com.uniphora.gradescoop.ui.navigation

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val DASHBOARD = "dashboard"
    const val PROJECTOR = "projector"
    const val SETTINGS = "settings"
    const val COURSE = "course/{courseId}"
    const val SEMESTER = "semester/{semesterId}"
    fun course(courseId: Long) = "course/$courseId"
    fun semester(semesterId: Long) = "semester/$semesterId"
}
