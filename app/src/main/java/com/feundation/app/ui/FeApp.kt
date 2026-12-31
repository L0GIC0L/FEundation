package com.feundation.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.feundation.app.data.ContentLibrary
import com.feundation.app.data.Question
import com.feundation.app.data.QuestionSource
import com.feundation.app.data.QuizEngine
import com.feundation.app.data.QuizMode
import com.feundation.app.data.SavedQuiz
import com.feundation.app.ui.adaptive.Fold
import com.feundation.app.ui.adaptive.LocalFold
import com.feundation.app.ui.adaptive.rememberFold
import com.feundation.app.ui.motion.AnimationSpeed
import com.feundation.app.ui.motion.Screens
import com.feundation.app.ui.motion.screen
import com.feundation.app.ui.screens.CardSessionScreen
import com.feundation.app.ui.screens.CardsScreen
import com.feundation.app.ui.screens.FocusScreen
import com.feundation.app.ui.screens.FormulasScreen
import com.feundation.app.ui.screens.GuideScreen
import com.feundation.app.ui.screens.HomeScreen
import com.feundation.app.ui.screens.LearnScreen
import com.feundation.app.ui.screens.PlanScreen
import com.feundation.app.ui.screens.PracticeScreen
import com.feundation.app.ui.screens.ProgressScreen
import com.feundation.app.ui.screens.QuestionListScreen
import com.feundation.app.ui.screens.QuizScreen
import com.feundation.app.ui.screens.ResultsScreen
import com.feundation.app.ui.screens.SearchScreen
import com.feundation.app.ui.screens.SettingsScreen
import com.feundation.app.ui.screens.ToolScreen
import com.feundation.app.ui.screens.ToolsScreen
import com.feundation.app.ui.screens.TopicDetailScreen
import com.feundation.app.ui.theme.FeTheme
import com.feundation.app.ui.theme.LocalDark

val LocalContent = staticCompositionLocalOf<ContentLibrary> { error("Content not loaded") }

object Routes {
    const val HOME = "home"
    const val LEARN = "learn"
    const val PRACTICE = "practice"
    const val CARDS = "cards"
    const val PROGRESS = "progress"
    const val TOPIC = "topic/{id}"
    const val QUIZ = "quiz"
    const val RESULTS = "results"
    const val CARD_SESSION = "cards/session"
    const val FORMULAS = "formulas"
    const val TOOLS = "tools"
    const val TOOL = "tools/{id}"
    const val FOCUS = "focus"
    const val PLAN = "plan"
    const val GUIDE = "guide"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val QLIST = "questions/{kind}"

    fun topic(id: String) = "topic/$id"
    fun tool(id: String) = "tools/$id"
    fun questions(kind: String) = "questions/$kind"
}

private data class TopDest(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val topDestinations = listOf(
    TopDest(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    TopDest(Routes.LEARN, "Learn", Icons.Outlined.School, Icons.Filled.School),
    TopDest(Routes.PRACTICE, "Practice", Icons.Outlined.Quiz, Icons.Filled.Quiz),
    TopDest(Routes.CARDS, "Cards", Icons.Outlined.Style, Icons.Filled.Style),
    TopDest(Routes.PROGRESS, "Progress", Icons.Outlined.Insights, Icons.Filled.Insights),
)

private val tabRoutes = topDestinations.map { it.route }.toSet()

/** Start a quiz session and open the quiz screen. */
fun NavController.startQuiz(
    vm: AppViewModel,
    title: String,
    kind: String,
    mode: QuizMode,
    questions: List<Question>,
    timeLimitMs: Long? = null,
    paceMs: Long? = null,
) {
    if (questions.isEmpty()) return
    vm.startQuiz(title, kind, mode, questions, timeLimitMs, paceMs)
    navigate(Routes.QUIZ) { launchSingleTop = true }
}

/** Ten questions from everywhere, the ones that need it most first. */
fun NavController.quickQuiz(vm: AppViewModel, content: ContentLibrary) =
    startQuiz(vm, "Quick 10", "quiz", QuizMode.PRACTICE, QuizEngine.pick(content.allQuestions, 10, vm.user.value, QuestionSource.ALL))

/** Go on with a quiz that was put aside. */
fun NavController.resumeQuiz(vm: AppViewModel, quiz: SavedQuiz) {
    if (vm.resumeQuiz(quiz)) navigate(Routes.QUIZ) { launchSingleTop = true }
}

/** Goes back from [route], unless that has been left already: a screen that is on its way out must not close the next one. */
fun NavController.leave(route: String) {
    if (currentDestination?.route == route) popBackStack()
}

fun NavController.navigateTop(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** The whole app in the look chosen in Settings. Until that is read the splash screen covers the app. */
@Composable
fun FeApp(vm: AppViewModel, fold: Fold = rememberFold()) {
    val look by vm.look.collectAsStateWithLifecycle()
    val prefs = look ?: return
    SideEffect { AnimationSpeed.user = prefs.motionSpeed.factor }
    FeTheme(prefs) {
        SystemBarIcons()
        CompositionLocalProvider(LocalFold provides fold) { AppShell(vm) }
    }
}

/** Android picks the color of the icons in its bars by its own theme, which is not always the app's. */
@Composable
private fun SystemBarIcons() {
    val view = LocalView.current
    val dark = LocalDark.current
    val activity = LocalActivity.current
    LaunchedEffect(activity, dark) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).run { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
    }
}

@Composable
private fun AppShell(vm: AppViewModel) {
    val content by vm.content.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val loaded = content
    if (!ready || loaded == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    CompositionLocalProvider(LocalContent provides loaded) {
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        var selectedTop by rememberSaveable { mutableStateOf(Routes.HOME) }
        LaunchedEffect(route) {
            topDestinations.firstOrNull { it.route == route }?.let { selectedTop = it.route }
        }
        val quick by vm.quickQuiz.collectAsStateWithLifecycle()
        LaunchedEffect(quick, entry == null) {
            if (!quick || entry == null) return@LaunchedEffect
            // A quiz that is open is not thrown away for this one.
            if (vm.quiz.value == null) nav.quickQuiz(vm, loaded)
            vm.quickQuizDone()
        }
        val immersive = route == Routes.QUIZ || route == Routes.CARD_SESSION
        val layoutType = if (immersive) NavigationSuiteType.None
        else NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfoV2())

        NavigationSuiteScaffold(
            layoutType = layoutType,
            navigationSuiteItems = {
                topDestinations.forEach { dest ->
                    val selected = selectedTop == dest.route
                    item(
                        selected = selected,
                        onClick = {
                            selectedTop = dest.route
                            nav.navigateTop(dest.route)
                        },
                        icon = { Icon(if (selected) dest.selectedIcon else dest.icon, contentDescription = null) },
                        label = { Text(dest.label) },
                    )
                }
            },
        ) {
            Screens(nav, Routes.HOME, tabRoutes) {
                screen(Routes.HOME) { HomeScreen(vm, nav) }
                screen(Routes.LEARN) { LearnScreen(vm, nav) }
                screen(Routes.PRACTICE) { PracticeScreen(vm, nav) }
                screen(Routes.CARDS) { CardsScreen(vm, nav) }
                screen(Routes.PROGRESS) { ProgressScreen(vm, nav) }
                screen(Routes.TOPIC) { e -> TopicDetailScreen(vm, nav, e.arguments?.getString("id").orEmpty()) }
                screen(Routes.QUIZ) { QuizScreen(vm, nav) }
                screen(Routes.RESULTS) { ResultsScreen(vm, nav) }
                screen(Routes.CARD_SESSION) { CardSessionScreen(vm, nav) }
                screen(Routes.FORMULAS) { FormulasScreen(nav) }
                screen(Routes.TOOLS) { ToolsScreen(nav) }
                screen(Routes.TOOL) { e -> ToolScreen(nav, e.arguments?.getString("id").orEmpty()) }
                screen(Routes.FOCUS) { FocusScreen(vm, nav) }
                screen(Routes.PLAN) { PlanScreen(vm, nav) }
                screen(Routes.GUIDE) { GuideScreen(nav) }
                screen(Routes.SETTINGS) { SettingsScreen(vm, nav) }
                screen(Routes.SEARCH) { SearchScreen(vm, nav) }
                screen(Routes.QLIST) { e -> QuestionListScreen(vm, nav, e.arguments?.getString("kind").orEmpty()) }
            }
        }
    }
}
