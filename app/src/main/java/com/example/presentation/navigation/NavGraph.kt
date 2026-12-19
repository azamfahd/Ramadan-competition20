package com.example.presentation.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.RamadanQuizApp
import com.example.domain.model.DayStatus
import com.example.domain.model.UserAccessSession
import com.example.presentation.screens.contestants.AddEditContestantScreen
import com.example.presentation.screens.contestants.ContestantsScreen
import com.example.presentation.screens.days.DayPlannerScreen
import com.example.presentation.screens.days.DaysScreen
import com.example.presentation.screens.display.AudienceDisplayScreen
import com.example.presentation.screens.display.AudienceDisplayStateHolder
import com.example.presentation.screens.display.LanHubScreen
import com.example.presentation.screens.display.TeamClientScreen
import com.example.presentation.screens.home.HomeScreen
import com.example.presentation.screens.owner.OwnerAdminScreen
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
import com.example.presentation.screens.settings.CompetitionGuideScreen
import com.example.presentation.screens.settings.SectionConfigScreen
import com.example.presentation.screens.settings.SettingsScreen
import com.example.presentation.screens.splash.SplashScreen
import com.example.presentation.screens.teams.EditTeamScreen
import com.example.presentation.screens.teams.TeamsScreen

private data class TopLevelDestination(
    val screen: Screen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val requiresManager: Boolean = false,
    val requiresOwner: Boolean = false
)

private val allTopLevelDestinations = listOf(
    TopLevelDestination(Screen.Home, "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
    TopLevelDestination(Screen.Days, "الأيام", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, requiresManager = true),
    TopLevelDestination(Screen.Questions, "الأسئلة", Icons.Filled.Quiz, Icons.Outlined.Quiz, requiresManager = true),
    TopLevelDestination(Screen.Leaderboard, "الترتيب", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
    TopLevelDestination(Screen.OwnerAdmin, "المالك", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, requiresOwner = true)
)

@Composable
fun RamadanQuizNavGraph(
    navController: NavHostController = rememberNavController(),
    userAccess: UserAccessSession = UserAccessSession.previewManager(),
    openSettingsOnLaunch: Boolean = false,
    onSettingsOpened: () -> Unit = {},
    onBeforeSettingsGoogleSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val initialStartDestination = remember {
        if (openSettingsOnLaunch) Screen.Home.route else Screen.Splash.route
    }
    LaunchedEffect(openSettingsOnLaunch, userAccess.role) {
        if (openSettingsOnLaunch && userAccess.role != com.example.domain.model.AccessRole.NONE) {
            navController.navigate(Screen.Settings.route) {
                launchSingleTop = true
            }
            onSettingsOpened()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val visibleDestinations = allTopLevelDestinations.filter { dest ->
        (!dest.requiresManager || userAccess.role.canManageCompetition) &&
            (!dest.requiresOwner || userAccess.role.canOperateOwnerConsole)
    }
    val topLevelRoutes = visibleDestinations.map { it.screen.route }.toSet()
    val showTopLevelNav = currentRoute in topLevelRoutes
    val app = LocalContext.current.applicationContext as? RamadanQuizApp
    val audienceHolder = app?.container?.audienceDisplayHolder ?: AudienceDisplayStateHolder()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "قائمة المسابقة الرمضانية",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${userAccess.displayName.ifBlank { "مستخدم" }} • ${userAccess.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        Text("الرئيسية والتشغيل", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        NavigationDrawerItem(
                            label = { Text("الرئيسية") },
                            selected = currentRoute == Screen.Home.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navController.navigate(Screen.Home.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Filled.Home, null) }
                        )
                        NavigationDrawerItem(
                            label = { Text("جدول الترتيب والنتائج") },
                            selected = currentRoute == Screen.Leaderboard.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navController.navigate(Screen.Leaderboard.route) { launchSingleTop = true }
                            },
                            icon = { Icon(Icons.Filled.EmojiEvents, null) }
                        )

                        if (userAccess.role.canManageCompetition) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("الإدارة والإعداد", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            NavigationDrawerItem(
                                label = { Text("بنك الأسئلة والاستيراد") },
                                selected = currentRoute == Screen.Questions.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.Questions.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.Quiz, null) }
                            )
                            NavigationDrawerItem(
                                label = { Text("الفرق والمتسابقون") },
                                selected = currentRoute == Screen.Teams.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.Teams.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.Groups, null) }
                            )
                            NavigationDrawerItem(
                                label = { Text("أيام رمضان والمخطط الشهري") },
                                selected = currentRoute == Screen.Days.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.Days.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.CalendarMonth, null) }
                            )
                            NavigationDrawerItem(
                                label = { Text("تخصيص وترتيب الفقرات") },
                                selected = currentRoute == Screen.SectionConfig.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.SectionConfig.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.Tune, null) }
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("أدوات العرض والشبكة", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            NavigationDrawerItem(
                                label = { Text("شاشة العرض الجماهيري") },
                                selected = currentRoute == Screen.AudienceDisplay.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.AudienceDisplay.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.Cast, null) }
                            )
                            NavigationDrawerItem(
                                label = { Text("البث المحلي للـ Wi-Fi") },
                                selected = currentRoute == Screen.LanHub.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.LanHub.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.Wifi, null) }
                            )
                            NavigationDrawerItem(
                                label = { Text("وضع رئيس الفريق") },
                                selected = currentRoute == Screen.TeamClient.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.TeamClient.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.Devices, null) }
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("التقارير والتحليلات", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            NavigationDrawerItem(
                                label = { Text("الإحصائيات والرسوم البيانية") },
                                selected = currentRoute == Screen.Analytics.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.Analytics.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.BarChart, null) }
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("الإعدادات والدليل", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        NavigationDrawerItem(
                            label = { Text("الإعدادات وحساب جوجل") },
                            selected = currentRoute == Screen.Settings.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navController.navigate(Screen.Settings.route) { launchSingleTop = true }
                            },
                            icon = { Icon(Icons.Filled.Settings, null) }
                        )
                        if (userAccess.role.canManageCompetition) {
                            NavigationDrawerItem(
                                label = { Text("النسخ الاحتياطي السحابي") },
                                selected = currentRoute == Screen.Backup.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.Backup.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.CloudDone, null) }
                            )
                        }
                        NavigationDrawerItem(
                            label = { Text("دليل المسابقة والشروط") },
                            selected = currentRoute == Screen.CompetitionGuide.route,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navController.navigate(Screen.CompetitionGuide.route) { launchSingleTop = true }
                            },
                            icon = { Icon(Icons.Filled.MenuBook, null) }
                        )

                        if (userAccess.role.canOperateOwnerConsole) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("إدارة النظام", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            NavigationDrawerItem(
                                label = {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("لوحة المالك (الطلبات)")
                                        if (userAccess.pendingRequestsCount > 0) {
                                            Badge { Text("${userAccess.pendingRequestsCount}") }
                                        }
                                    }
                                },
                                selected = currentRoute == Screen.OwnerAdmin.route,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(Screen.OwnerAdmin.route) { launchSingleTop = true }
                                },
                                icon = { Icon(Icons.Filled.AdminPanelSettings, null) }
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        NavigationDrawerItem(
                            label = { Text("تسجيل الخروج", color = MaterialTheme.colorScheme.error) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                onSignOut()
                            },
                            icon = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = MaterialTheme.colorScheme.error) }
                        )
                    }
                }
            }
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showTopLevelNav && !useRail) {
                        NavigationBar {
                            visibleDestinations.forEach { dest ->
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
                                        val iconVec = if (selected) dest.selectedIcon else dest.unselectedIcon
                                        if (dest.requiresOwner && userAccess.pendingRequestsCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge { Text("${userAccess.pendingRequestsCount}") }
                                                }
                                            ) {
                                                Icon(imageVector = iconVec, contentDescription = dest.label)
                                            }
                                        } else {
                                            Icon(imageVector = iconVec, contentDescription = dest.label)
                                        }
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
                            visibleDestinations.forEach { dest ->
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
                                        val iconVec = if (selected) dest.selectedIcon else dest.unselectedIcon
                                        if (dest.requiresOwner && userAccess.pendingRequestsCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge { Text("${userAccess.pendingRequestsCount}") }
                                                }
                                            ) {
                                                Icon(imageVector = iconVec, contentDescription = dest.label)
                                            }
                                        } else {
                                            Icon(imageVector = iconVec, contentDescription = dest.label)
                                        }
                                    },
                                    label = { Text(dest.label) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = initialStartDestination,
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
                                onOpenDrawer = {
                                    scope.launch { drawerState.open() }
                                },
                                onTeams = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.Teams.route)
                                },
                                onQuestions = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.Questions.route)
                                },
                                onDays = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.Days.route)
                                },
                                onLeaderboard = { navController.navigate(Screen.Leaderboard.route) },
                                onSettings = { navController.navigate(Screen.Settings.route) },
                                onStartDay = { dayId ->
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.Session.create(dayId))
                                },
                                onPlanner = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.Planner.create())
                                },
                                onAnalytics = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.Analytics.route)
                                },
                                onAudienceDisplay = { navController.navigate(Screen.AudienceDisplay.route) },
                                onLanHub = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.LanHub.route)
                                },
                                onTeamClient = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.TeamClient.route)
                                },
                                onOwnerAdmin = {
                                    if (userAccess.role.canOperateOwnerConsole) navController.navigate(Screen.OwnerAdmin.route)
                                },
                                onSectionConfig = {
                                    if (userAccess.role.canManageCompetition) navController.navigate(Screen.SectionConfig.route)
                                },
                                onCompetitionGuide = {
                                    navController.navigate(Screen.CompetitionGuide.route)
                                },
                                onSignOut = onSignOut,
                                userAccess = userAccess
                            )
                        }

                    composable(Screen.OwnerAdmin.route) {
                        if (!userAccess.role.canOperateOwnerConsole) {
                            RedirectToHome(navController)
                        } else {
                            OwnerAdminScreen(
                                ownerUid = userAccess.uid,
                                onBackClick = null
                            )
                        }
                    }

                    composable(Screen.Teams.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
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
                    }

                    composable(
                        route = Screen.AddEditTeam.route,
                        arguments = listOf(navArgument("teamId") { type = NavType.IntType })
                    ) { entry ->
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            val teamId = entry.arguments?.getInt("teamId") ?: 1
                            EditTeamScreen(
                                teamId = teamId,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(
                        route = Screen.Contestants.route,
                        arguments = listOf(navArgument("teamId") { type = NavType.IntType })
                    ) { entry ->
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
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
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            val teamId = entry.arguments?.getInt("teamId") ?: 1
                            val rawContestantId = entry.arguments?.getInt("contestantId") ?: -1
                            AddEditContestantScreen(
                                teamId = teamId,
                                contestantId = rawContestantId.takeIf { it > 0 },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Screen.Days.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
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
                    }

                    composable(Screen.Questions.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            QuestionsListScreen(
                                onBackClick = null,
                                onAddClick = { navController.navigate(Screen.AddEditQuestion.create()) },
                                onEditClick = { id -> navController.navigate(Screen.AddEditQuestion.create(id)) },
                                onImportClick = { navController.navigate(Screen.ImportQuestions.route) },
                                onPlannerClick = { navController.navigate(Screen.Planner.create()) }
                            )
                        }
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
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            val rawId = entry.arguments?.getInt("questionId") ?: -1
                            AddEditQuestionScreen(
                                questionId = rawId.takeIf { it > 0 },
                                onBackClick = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Screen.ImportQuestions.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            ImportQuestionsScreen(
                                onBackClick = { navController.popBackStack() },
                                onDone = { navController.popBackStack() }
                            )
                        }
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
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            val rawDayId = entry.arguments?.getInt("dayId") ?: -1
                            DayPlannerScreen(
                                initialDayId = rawDayId.takeIf { it in 1..30 },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Screen.Leaderboard.route) {
                        LeaderboardScreen(
                            onBack = null,
                            onExportClick = {
                                if (userAccess.role.canManageCompetition) navController.navigate(Screen.Export.route)
                            },
                            onAnalyticsClick = {
                                if (userAccess.role.canManageCompetition) navController.navigate(Screen.Analytics.route)
                            }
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
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            AnalyticsScreen(
                                onBackClick = { navController.popBackStack() },
                                onExportClick = { navController.navigate(Screen.Export.route) }
                            )
                        }
                    }

                    composable(Screen.Export.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            ExportScreen(
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Screen.Settings.route) {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onSectionConfigClick = { navController.navigate(Screen.SectionConfig.route) },
                            onGuideClick = { navController.navigate(Screen.CompetitionGuide.route) },
                            onBackupClick = { navController.navigate(Screen.Backup.route) },
                            onExportClick = { navController.navigate(Screen.Export.route) },
                            onAuditLogClick = { navController.navigate(Screen.AuditLog.route) },
                            onAnalyticsClick = { navController.navigate(Screen.Analytics.route) },
                            onOwnerAdminClick = { navController.navigate(Screen.OwnerAdmin.route) },
                            onBeforeGoogleSignIn = onBeforeSettingsGoogleSignIn,
                            onSignOut = onSignOut,
                            userAccess = userAccess
                        )
                    }

                    composable(Screen.SectionConfig.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            SectionConfigScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Screen.CompetitionGuide.route) {
                        CompetitionGuideScreen(
                            onBack = { navController.popBackStack() },
                            onManageSections = if (userAccess.role.canManageCompetition) {
                                { navController.navigate(Screen.SectionConfig.route) }
                            } else {
                                null
                            }
                        )
                    }

                    composable(Screen.Backup.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            BackupScreen(
                                onBackClick = { navController.popBackStack() },
                                onBeforeGoogleSignIn = onBeforeSettingsGoogleSignIn
                            )
                        }
                    }

                    composable(Screen.AuditLog.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            AuditLogScreen(
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Screen.AudienceDisplay.route) {
                        AudienceDisplayScreen(
                            stateHolder = audienceHolder,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable(Screen.LanHub.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            LanHubScreen(
                                onBackClick = { navController.popBackStack() },
                                onOpenTeamClient = { navController.navigate(Screen.TeamClient.route) },
                                onOpenLocalAudienceDisplay = { navController.navigate(Screen.AudienceDisplay.route) }
                            )
                        }
                    }

                    composable(Screen.TeamClient.route) {
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
                            TeamClientScreen(
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(
                        route = Screen.Session.route,
                        arguments = listOf(navArgument("dayId") { type = NavType.IntType })
                    ) { entry ->
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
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
                    }

                    composable(
                        route = Screen.DaySummary.route,
                        arguments = listOf(navArgument("dayId") { type = NavType.IntType })
                    ) { entry ->
                        if (!userAccess.role.canManageCompetition) {
                            RedirectToHome(navController)
                        } else {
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
}
}

@Composable
private fun RedirectToHome(navController: NavHostController) {
    LaunchedEffect(Unit) {
        navController.navigate(Screen.Home.route) {
            popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
            launchSingleTop = true
        }
    }
}
