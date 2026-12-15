package com.uniphora.gradescoop.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.di.AppContainer
import com.uniphora.gradescoop.ui.course.CourseDetailScreen
import com.uniphora.gradescoop.ui.course.CourseViewModel
import com.uniphora.gradescoop.ui.dashboard.DashboardScreen
import com.uniphora.gradescoop.ui.dashboard.DashboardViewModel
import com.uniphora.gradescoop.ui.navigation.Routes
import com.uniphora.gradescoop.ui.onboarding.OnboardingScreen
import com.uniphora.gradescoop.ui.onboarding.OnboardingViewModel
import com.uniphora.gradescoop.ui.projector.ProjectorScreen
import com.uniphora.gradescoop.ui.projector.ProjectorViewModel
import com.uniphora.gradescoop.ui.semester.SemesterScreen
import com.uniphora.gradescoop.ui.semester.SemesterViewModel
import com.uniphora.gradescoop.ui.settings.SettingsScreen
import com.uniphora.gradescoop.ui.settings.SettingsViewModel
import com.uniphora.gradescoop.ui.util.GradeScoopViewModelFactory

private const val NavAnimMs = 180

@Composable
fun GradeScoopRoot(
    container: AppContainer,
    deepLinkCourseId: Long?,
    deepLinkAssessmentId: Long?,
    openScoreDialog: Boolean,
    onDeepLinkConsumed: () -> Unit
) {
    val factory = GradeScoopViewModelFactory(container)
    val dashboardVm: DashboardViewModel = viewModel(factory = factory)
    val profile by dashboardVm.profile.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val startDestination = Routes.ONBOARDING

    LaunchedEffect(profile.hasCompletedOnboarding) {
        val current = navController.currentDestination?.route
        if (profile.hasCompletedOnboarding && current == Routes.ONBOARDING) {
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.ONBOARDING) { inclusive = true }
            }
        }
    }

    LaunchedEffect(deepLinkCourseId, profile.hasCompletedOnboarding) {
        val courseId = deepLinkCourseId ?: return@LaunchedEffect
        if (!profile.hasCompletedOnboarding) return@LaunchedEffect
        navController.navigate(Routes.course(courseId)) {
            launchSingleTop = true
        }
        onDeepLinkConsumed()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            fadeIn(tween(NavAnimMs)) + slideInHorizontally(tween(NavAnimMs)) { it / 12 }
        },
        exitTransition = {
            fadeOut(tween(NavAnimMs)) + slideOutHorizontally(tween(NavAnimMs)) { -it / 16 }
        },
        popEnterTransition = {
            fadeIn(tween(NavAnimMs)) + slideInHorizontally(tween(NavAnimMs)) { -it / 12 }
        },
        popExitTransition = {
            fadeOut(tween(NavAnimMs)) + slideOutHorizontally(tween(NavAnimMs)) { it / 16 }
        }
    ) {
        composable(Routes.ONBOARDING) {
            val vm: OnboardingViewModel = viewModel(factory = factory)
            OnboardingScreen(
                viewModel = vm,
                onFinished = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
                onOpenCourseTour = { courseId ->
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                    navController.navigate(Routes.course(courseId))
                }
            )
        }
        composable(Routes.HOME) {
            val tabs = listOf(
                Triple(Routes.DASHBOARD, R.string.tab_dashboard, Icons.Default.Dashboard),
                Triple(Routes.PROJECTOR, R.string.tab_projector, Icons.Default.Timeline),
                Triple(Routes.SETTINGS, R.string.tab_settings, Icons.Default.Settings)
            )
            val homeNav = rememberNavController()
            val backStack by homeNav.currentBackStackEntryAsState()
            val currentRoute = backStack?.destination?.route ?: Routes.DASHBOARD

            // Let tab screens own status-bar insets via their TopAppBars.
            // Avoid double-padding a blank strip above every nested Scaffold.
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar {
                        tabs.forEach { (route, labelRes, icon) ->
                            NavigationBarItem(
                                selected = currentRoute == route,
                                onClick = {
                                    homeNav.navigate(route) {
                                        popUpTo(homeNav.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
            ) { padding ->
                NavHost(
                    navController = homeNav,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier.padding(padding),
                    enterTransition = { fadeIn(tween(140)) },
                    exitTransition = { fadeOut(tween(100)) },
                    popEnterTransition = { fadeIn(tween(140)) },
                    popExitTransition = { fadeOut(tween(100)) }
                ) {
                    composable(Routes.DASHBOARD) {
                        val vm: DashboardViewModel = viewModel(factory = factory)
                        DashboardScreen(
                            viewModel = vm,
                            onOpenCourse = { id -> navController.navigate(Routes.course(id)) },
                            onOpenSemester = { id -> navController.navigate(Routes.semester(id)) }
                        )
                    }
                    composable(Routes.PROJECTOR) {
                        val vm: ProjectorViewModel = viewModel(factory = factory)
                        ProjectorScreen(viewModel = vm)
                    }
                    composable(Routes.SETTINGS) {
                        val vm: SettingsViewModel = viewModel(factory = factory)
                        SettingsScreen(
                            viewModel = vm,
                            onResetToOnboarding = {
                                navController.navigate(Routes.ONBOARDING) {
                                    popUpTo(Routes.HOME) { inclusive = true }
                                }
                            }
                        )
                    }
                }
            }
        }
        composable(
            route = Routes.COURSE,
            arguments = listOf(navArgument("courseId") { type = NavType.LongType })
        ) { entry ->
            val courseId = entry.arguments?.getLong("courseId") ?: return@composable
            val vm: CourseViewModel = viewModel(
                key = "course_$courseId",
                factory = GradeScoopViewModelFactory(container, courseId = courseId)
            )
            CourseDetailScreen(
                viewModel = vm,
                initialAssessmentId = deepLinkAssessmentId,
                openScoreDialog = openScoreDialog,
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.SEMESTER,
            arguments = listOf(navArgument("semesterId") { type = NavType.LongType })
        ) { entry ->
            val semesterId = entry.arguments?.getLong("semesterId") ?: return@composable
            val vm: SemesterViewModel = viewModel(
                key = "semester_$semesterId",
                factory = GradeScoopViewModelFactory(container, semesterId = semesterId)
            )
            SemesterScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenCourse = { id -> navController.navigate(Routes.course(id)) }
            )
        }
    }
}
