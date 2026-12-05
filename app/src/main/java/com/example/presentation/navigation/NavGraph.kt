package com.example.presentation.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.RamadanQuizApp
import com.example.domain.model.DayStatus
import com.example.presentation.screens.contestants.AddEditContestantScreen
import com.example.presentation.screens.contestants.ContestantsScreen
import com.example.presentation.screens.days.DayPlannerScreen
import com.example.presentation.screens.days.DaysScreen
import com.example.presentation.screens.display.AudienceDisplayScreen
import com.example.presentation.screens.display.AudienceDisplayStateHolder
import com.example.presentation.screens.display.LanHubScreen
import com.example.presentation.screens.display.TeamClientScreen
import com.example.presentation.screens.home.HomeScreen
import com.example.presentation.screens.questions.AddEditQuestionScreen
import com.example.presentation.screens.questions.ImportQuestionsScreen
import com.example.presentation.screens.questions.QuestionsListScreen
import com.example.presentation.screens.results.AnalyticsScreen
import com.example.presentation.screens.results.DailyResultsScreen
import com.example.presentation.screens.results.ExportScreen
import com.example.presentation.screens.results.LeaderboardScreen
import com.example.presentation.screens.session.DaySummaryScreen
import com.example.presentation.screens.session.SessionWizardScreen
import com.example.presentation.screens.settings.AuditLogScreen
import com.example.presentation.screens.settings.BackupScreen
import com.example.presentation.screens.settings.SettingsScreen
import com.example.presentation.screens.splash.SplashScreen
import com.example.presentation.screens.teams.EditTeamScreen
import com.example.presentation.screens.teams.TeamsScreen

private data class TopLevelDestination(
    val screen: Screen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelDestinations = listOf(
    TopLevelDestination(Screen.Home, "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
    TopLevelDestination(Screen.Days, "الأيام", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    TopLevelDestination(Screen.Questions, "الأسئلة", Icons.Filled.Quiz, Icons.Outlined.Quiz),
    TopLevelDestination(Screen.Leaderboard, "الترتيب", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)
)

private val topLevelRoutes = topLevelDestinations.map { it.screen.route }.toSet()

@Composable
fun RamadanQuizNavGraph(
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in topLevelRoutes
    val app = LocalContext.current.applicationContext as? RamadanQuizApp
    val audienceHolder = app?.container?.audienceDisplayHolder ?: AudienceDisplayStateHolder()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar {
                        topLevelDestinations.forEach { dest ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == dest.screen.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail {
                        topLevelDestinations.forEach { dest ->
                            val selected = navBackStackEntry?.destination?.hierarchy?.any {
                                it.route == dest.screen.route
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Screen.Splash.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Screen.Splash.route) {
                        SplashScreen(
                            onNavigateHome = {
                                navController.navigate(Screen.Home.route) {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Screen.Home.route) {
                        HomeScreen(
                            onTeams = { navController.navigate(Screen.Teams.route) },
                            onQuestions = { navController.navigate(Screen.Questions.route) },
                            onDays = { navController.navigate(Screen.Days.route) },
                            onLeaderboard = { navController.navigate(Screen.Leaderboard.route) },
                            onSettings = { navController.navigate(Screen.Settings.route) },
                            onStartDay = { dayId ->
                                navController.navigate(Screen.Session.create(dayId))
                            },
                            onPlanner = { navController.navigate(Screen.Planner.create()) },
                            onAnalytics = { navController.navigate(Screen.Analytics.route) },
                            onAudienceDisplay = { navController.navigate(Screen.AudienceDisplay.route) },
                            onLanHub = { navController.navigate(Screen.LanHub.route) },
                            onTeamClient = { navController.navigate(Screen.TeamClient.route) }
                        )
                    }

                    composable(Screen.Teams.route) {
                        TeamsScreen(
                            onBack = { navController.popBackStack() },
                            onTeamClick = { teamId ->
                                navController.navigate(Screen.Contestants.create(teamId))
                            },
                            onEditTeamClick = { teamId ->
                                navController.navigate(Screen.AddEditTeam.create(teamId))
                            }
                        )
                    }

                    composable(
                        route = Screen.AddEditTeam.route,
                        arguments = listOf(navArgument("teamId") { type = NavType.IntType })
                    ) { entry ->
                        val teamId = entry.arguments?.getInt("teamId") ?: 1
                        EditTeamScreen(
                            teamId = teamId,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.Contestants.route,
                        arguments = listOf(navArgument("teamId") { type = NavType.IntType })
                    ) { entry ->
                        val teamId = entry.arguments?.getInt("teamId") ?: 1
                        ContestantsScreen(
                            teamId = teamId,
                            onBack = { navController.popBackStack() },
                            onAddClick = {
                                navController.navigate(Screen.AddEditContestant.create(teamId))
                            },
                            onEditClick = { contestantId ->
                                navController.navigate(Screen.AddEditContestant.create(teamId, contestantId))
                            },
                            onEditTeamClick = {
                                navController.navigate(Screen.AddEditTeam.create(teamId))
                            }
                        )
                    }

                    composable(
                        route = Screen.AddEditContestant.route,
                        arguments = listOf(
                            navArgument("teamId") { type = NavType.IntType },
                            navArgument("contestantId") {
                                type = NavType.IntType
                                defaultValue = -1
                            }
                        )
                    ) { entry ->
                        val teamId = entry.arguments?.getInt("teamId") ?: 1
                        val rawContestantId = entry.arguments?.getInt("contestantId") ?: -1
                        AddEditContestantScreen(
                            teamId = teamId,
                            contestantId = rawContestantId.takeIf { it > 0 },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.Days.route) {
                        DaysScreen(
                            onBack = null,
                            onDayClick = { dayId, status ->
                                if (status == DayStatus.COMPLETED) {
                                    navController.navigate(Screen.DaySummary.create(dayId))
                                } else {
                                    navController.navigate(Screen.Session.create(dayId))
                                }
                            },
                            onPlannerClick = { navController.navigate(Screen.Planner.create()) }
                        )
                    }

                    composable(Screen.Questions.route) {
                        QuestionsListScreen(
                            onBackClick = null,
                            onAddClick = { navController.navigate(Screen.AddEditQuestion.create()) },
                            onEditClick = { id -> navController.navigate(Screen.AddEditQuestion.create(id)) },
                            onImportClick = { navController.navigate(Screen.ImportQuestions.route) },
                            onPlannerClick = { navController.navigate(Screen.Planner.create()) }
                        )
                    }

                    composable(
                        route = Screen.AddEditQuestion.route,
                        arguments = listOf(
                            navArgument("questionId") {
                                type = NavType.IntType
                                defaultValue = -1
                            }
                        )
                    ) { entry ->
                        val rawId = entry.arguments?.getInt("questionId") ?: -1
                        AddEditQuestionScreen(
                            questionId = rawId.takeIf { it > 0 },
                            onBackClick = { navController.popBackStack() },
                            onSaved = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.ImportQuestions.route) {
                        ImportQuestionsScreen(
                            onBackClick = { navController.popBackStack() },
                            onDone = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.Planner.route,
                        arguments = listOf(
                            navArgument("dayId") {
                                type = NavType.IntType
                                defaultValue = -1
                            }
                        )
                    ) { entry ->
                        val rawDayId = entry.arguments?.getInt("dayId") ?: -1
                        DayPlannerScreen(
                            initialDayId = rawDayId.takeIf { it in 1..30 },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.Leaderboard.route) {
                        LeaderboardScreen(
                            onBack = null,
                            onExportClick = { navController.navigate(Screen.Export.route) },
                            onAnalyticsClick = { navController.navigate(Screen.Analytics.route) }
                        )
                    }

                    composable(
                        route = Screen.DailyResults.route,
                        arguments = listOf(navArgument("dayId") { type = NavType.IntType })
                    ) { entry ->
                        val dayId = entry.arguments?.getInt("dayId") ?: 1
                        DailyResultsScreen(
                            dayId = dayId,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.Analytics.route) {
                        AnalyticsScreen(
                            onBackClick = { navController.popBackStack() },
                            onExportClick = { navController.navigate(Screen.Export.route) }
                        )
                    }

                    composable(Screen.Export.route) {
                        ExportScreen(
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.Settings.route) {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onBackupClick = { navController.navigate(Screen.Backup.route) },
                            onExportClick = { navController.navigate(Screen.Export.route) },
                            onAuditLogClick = { navController.navigate(Screen.AuditLog.route) },
                            onAnalyticsClick = { navController.navigate(Screen.Analytics.route) }
                        )
                    }

                    composable(Screen.Backup.route) {
                        BackupScreen(
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.AuditLog.route) {
                        AuditLogScreen(
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.AudienceDisplay.route) {
                        AudienceDisplayScreen(
                            stateHolder = audienceHolder,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.LanHub.route) {
                        LanHubScreen(
                            onBackClick = { navController.popBackStack() },
                            onOpenTeamClient = { navController.navigate(Screen.TeamClient.route) },
                            onOpenLocalAudienceDisplay = { navController.navigate(Screen.AudienceDisplay.route) }
                        )
                    }

                    composable(Screen.TeamClient.route) {
                        TeamClientScreen(
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = Screen.Session.route,
                        arguments = listOf(navArgument("dayId") { type = NavType.IntType })
                    ) { entry ->
                        val dayId = entry.arguments?.getInt("dayId") ?: 1
                        SessionWizardScreen(
                            dayId = dayId,
                            onBackClick = { navController.popBackStack() },
                            onFinishDay = { finishedDayId ->
                                navController.navigate(Screen.DaySummary.create(finishedDayId)) {
                                    popUpTo(Screen.Session.route) { inclusive = true }
                                }
                            },
                            onOpenAudienceDisplay = {
                                navController.navigate(Screen.AudienceDisplay.route)
                            },
                            onOpenLanHub = {
                                navController.navigate(Screen.LanHub.route)
                            }
                        )
                    }

                    composable(
                        route = Screen.DaySummary.route,
                        arguments = listOf(navArgument("dayId") { type = NavType.IntType })
                    ) { entry ->
                        val dayId = entry.arguments?.getInt("dayId") ?: 1
                        DaySummaryScreen(
                            dayId = dayId,
                            onBack = { navController.popBackStack() },
                            onViewDetails = { dId ->
                                navController.navigate(Screen.DailyResults.create(dId))
                            },
                            onFinish = {
                                val poppedToDays = navController.popBackStack(
                                    Screen.Days.route,
                                    inclusive = false
                                )
                                if (!poppedToDays) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
