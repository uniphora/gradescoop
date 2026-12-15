package com.uniphora.gradescoop.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.uniphora.gradescoop.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_profile")

class UserPreferencesDataStore(private val context: Context) {

    private object Keys {
        val userName = stringPreferencesKey("user_name")
        val degreeTitle = stringPreferencesKey("degree_title")
        val currentYearOfStudy = intPreferencesKey("current_year_of_study")
        val currentSemesterLabel = stringPreferencesKey("current_semester_label")
        val totalDegreeCredits = doublePreferencesKey("total_degree_credits")
        val defaultCourseCredits = doublePreferencesKey("default_course_credits")
        val alreadyEarnedCredits = doublePreferencesKey("already_earned_credits")
        val targetGraduationCgpa = doublePreferencesKey("target_graduation_cgpa")
        val honoursLabel = stringPreferencesKey("honours_label")
        val gradingScaleId = stringPreferencesKey("grading_scale_id")
        val summerSemesterEnabled = booleanPreferencesKey("summer_semester_enabled")
        val hasCompletedOnboarding = booleanPreferencesKey("has_completed_onboarding")
        val onboardingTourStep = intPreferencesKey("onboarding_tour_step")
        val homeCountryCode = stringPreferencesKey("home_country_code")
        val homeUniversityName = stringPreferencesKey("home_university_name")
        val useDynamicColor = booleanPreferencesKey("use_dynamic_color")
        val themeMode = stringPreferencesKey("theme_mode")
        val accentColorHex = stringPreferencesKey("accent_color_hex")
        val cardColorHex = stringPreferencesKey("card_color_hex")
        val dashboardHeroColorHex = stringPreferencesKey("dashboard_hero_color_hex")
        val dashboardHeroImagePath = stringPreferencesKey("dashboard_hero_image_path")
        val projectorHeroColorHex = stringPreferencesKey("projector_hero_color_hex")
        val projectorHeroImagePath = stringPreferencesKey("projector_hero_image_path")
    }

    private fun Preferences.toProfile(): UserProfile = UserProfile(
        userName = this[Keys.userName].orEmpty(),
        degreeTitle = this[Keys.degreeTitle].orEmpty(),
        currentYearOfStudy = this[Keys.currentYearOfStudy] ?: 1,
        currentSemesterLabel = this[Keys.currentSemesterLabel] ?: "Sem 1",
        totalDegreeCredits = this[Keys.totalDegreeCredits] ?: 240.0,
        defaultCourseCredits = this[Keys.defaultCourseCredits] ?: 6.0,
        alreadyEarnedCredits = this[Keys.alreadyEarnedCredits] ?: 0.0,
        targetGraduationCgpa = this[Keys.targetGraduationCgpa] ?: 3.60,
        honoursLabel = this[Keys.honoursLabel] ?: "First Class",
        gradingScaleId = this[Keys.gradingScaleId] ?: "4.3",
        summerSemesterEnabled = this[Keys.summerSemesterEnabled] ?: false,
        hasCompletedOnboarding = this[Keys.hasCompletedOnboarding] ?: false,
        onboardingTourStep = this[Keys.onboardingTourStep] ?: 0,
        homeCountryCode = this[Keys.homeCountryCode] ?: "HK",
        homeUniversityName = this[Keys.homeUniversityName] ?: "The University of Hong Kong",
        useDynamicColor = this[Keys.useDynamicColor] ?: false,
        themeMode = this[Keys.themeMode] ?: com.uniphora.gradescoop.domain.model.ThemeMode.SYSTEM.storageKey,
        accentColorHex = this[Keys.accentColorHex].orEmpty(),
        cardColorHex = this[Keys.cardColorHex].orEmpty(),
        dashboardHeroColorHex = this[Keys.dashboardHeroColorHex].orEmpty(),
        dashboardHeroImagePath = this[Keys.dashboardHeroImagePath].orEmpty(),
        projectorHeroColorHex = this[Keys.projectorHeroColorHex].orEmpty(),
        projectorHeroImagePath = this[Keys.projectorHeroImagePath].orEmpty()
    )

    private fun MutablePreferences.write(profile: UserProfile) {
        this[Keys.userName] = profile.userName
        this[Keys.degreeTitle] = profile.degreeTitle
        this[Keys.currentYearOfStudy] = profile.currentYearOfStudy
        this[Keys.currentSemesterLabel] = profile.currentSemesterLabel
        this[Keys.totalDegreeCredits] = profile.totalDegreeCredits
        this[Keys.defaultCourseCredits] = profile.defaultCourseCredits
        this[Keys.alreadyEarnedCredits] = profile.alreadyEarnedCredits
        this[Keys.targetGraduationCgpa] = profile.targetGraduationCgpa
        this[Keys.honoursLabel] = profile.honoursLabel
        this[Keys.gradingScaleId] = profile.gradingScaleId
        this[Keys.summerSemesterEnabled] = profile.summerSemesterEnabled
        this[Keys.hasCompletedOnboarding] = profile.hasCompletedOnboarding
        this[Keys.onboardingTourStep] = profile.onboardingTourStep
        this[Keys.homeCountryCode] = profile.homeCountryCode
        this[Keys.homeUniversityName] = profile.homeUniversityName
        this[Keys.useDynamicColor] = false
        this[Keys.themeMode] = profile.themeMode
        this[Keys.accentColorHex] = profile.accentColorHex
        this[Keys.cardColorHex] = profile.cardColorHex
        this[Keys.dashboardHeroColorHex] = profile.dashboardHeroColorHex
        this[Keys.dashboardHeroImagePath] = profile.dashboardHeroImagePath
        this[Keys.projectorHeroColorHex] = profile.projectorHeroColorHex
        this[Keys.projectorHeroImagePath] = profile.projectorHeroImagePath
    }

    val profileFlow: Flow<UserProfile> = context.dataStore.data.map { it.toProfile() }

    suspend fun current(): UserProfile = profileFlow.first()

    suspend fun update(transform: (UserProfile) -> UserProfile) {
        context.dataStore.edit { prefs ->
            prefs.write(transform(prefs.toProfile()))
        }
    }

    suspend fun save(profile: UserProfile) {
        update { profile }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}
