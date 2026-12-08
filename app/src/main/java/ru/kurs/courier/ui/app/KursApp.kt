package ru.kurs.courier.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ru.kurs.courier.AppContainer
import ru.kurs.courier.core.ui.theme.Kurs
import ru.kurs.courier.ui.auth.LoginScreen
import ru.kurs.courier.ui.auth.LoginViewModel
import ru.kurs.courier.ui.order.OrderScreen
import ru.kurs.courier.ui.order.OrderViewModel
import ru.kurs.courier.ui.orders.OrdersScreen
import ru.kurs.courier.ui.orders.OrdersViewModel
import ru.kurs.courier.ui.route.RouteScreen
import ru.kurs.courier.ui.route.RouteViewModel
import ru.kurs.courier.ui.route.editor.RouteEditorScreen
import ru.kurs.courier.ui.route.editor.RouteEditorViewModel
import ru.kurs.courier.ui.shift.ShiftScreen
import ru.kurs.courier.ui.shift.ShiftViewModel

/** Адреса экранов в навигации. */
object Destinations {
    const val LOGIN = "login"
    const val ROUTE = "route"
    const val ORDERS = "orders"
    const val SHIFT = "shift"
    const val EDITOR = "editor"
    const val ORDER_ID = "orderId"
    const val ORDER = "order/{$ORDER_ID}"

    /** Адрес конкретного заказа. */
    fun order(id: String): String = "order/$id"
}

/** Корень интерфейса: экраны, нижние вкладки, баннер событий и линия скана при переходах. */
@Composable
fun KursApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val currentTab = Tab.entries.find { it.route == currentRoute }
    val shift by container.shiftRepository.state.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().background(Kurs.colors.background)) {
        KursNavHost(navController, container)
        AnimatedVisibility(
            visible = currentTab != null,
            enter = slideInVertically(tween(TAB_BAR_MS)) { it },
            exit = slideOutVertically(tween(TAB_BAR_MS)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            TabBar(
                selected = currentTab ?: Tab.ROUTE,
                unseenOrders = shift.unseen.size,
                onSelect = { navController.openTab(it) },
            )
        }
        ServerBanner(container.shiftRepository.events, Modifier.align(Alignment.TopCenter))
        ScanLine(currentRoute)
    }
}

/** Граф экранов с переходом «сдвиг и проявление». */
@Composable
private fun KursNavHost(navController: NavHostController, container: AppContainer) {
    val repository = container.shiftRepository
    NavHost(
        navController = navController,
        startDestination = Destinations.LOGIN,
        enterTransition = { fadeIn(tween(ENTER_MS)) + slideInHorizontally(tween(ENTER_MS, easing = FastOutSlowInEasing)) { it / SLIDE_DIVIDER } },
        exitTransition = { fadeOut(tween(EXIT_MS)) },
        popEnterTransition = { fadeIn(tween(ENTER_MS)) + slideInHorizontally(tween(ENTER_MS, easing = FastOutSlowInEasing)) { -it / SLIDE_DIVIDER } },
        popExitTransition = { fadeOut(tween(EXIT_MS)) },
    ) {
        composable(Destinations.LOGIN) {
            LoginScreen(
                viewModel = viewModel { LoginViewModel(container.sessions, repository) },
                onStarted = {
                    navController.navigate(Destinations.ROUTE) { popUpTo(Destinations.LOGIN) { inclusive = true } }
                },
            )
        }
        composable(Destinations.ROUTE) {
            RouteScreen(
                viewModel = viewModel { RouteViewModel(repository, container.isRoutingOffline) },
                onOpenOrder = { navController.navigate(Destinations.order(it)) },
                onEditRoute = { navController.navigate(Destinations.EDITOR) },
                onOpenShift = { navController.openTab(Tab.SHIFT) },
            )
        }
        composable(Destinations.ORDERS) {
            OrdersScreen(
                viewModel = viewModel { OrdersViewModel(repository) },
                onOpenOrder = { navController.navigate(Destinations.order(it)) },
            )
        }
        composable(Destinations.SHIFT) {
            ShiftScreen(
                viewModel = viewModel { ShiftViewModel(repository, container.sessions) },
                onShiftClosed = {
                    navController.navigate(Destinations.LOGIN) { popUpTo(navController.graph.id) { inclusive = true } }
                },
            )
        }
        composable(Destinations.ORDER, arguments = listOf(navArgument(Destinations.ORDER_ID) { type = NavType.StringType })) { entry ->
            val orderId = entry.arguments?.getString(Destinations.ORDER_ID).orEmpty()
            OrderScreen(
                viewModel = viewModel(key = orderId) { OrderViewModel(orderId, repository) },
                onBack = { navController.popBackStack() },
                onDelivered = { navController.popBackStack(Destinations.ROUTE, inclusive = false) },
            )
        }
        composable(Destinations.EDITOR) {
            RouteEditorScreen(
                viewModel = viewModel { RouteEditorViewModel(repository) },
                depot = repository.serviceArea.depot,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

/** Переход на вкладку без накопления копий в истории. */
private fun NavHostController.openTab(tab: Tab) {
    navigate(tab.route) {
        popUpTo(Destinations.ROUTE) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Зелёная линия скана пробегает сверху вниз при каждой смене экрана. */
@Composable
private fun ScanLine(route: String?) {
    val progress = remember { Animatable(1f) }
    val accent = Kurs.colors.accent
    LaunchedEffect(route) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(SCAN_MS, easing = FastOutSlowInEasing))
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val y = size.height * t
        val glow = SCAN_GLOW.toPx()
        drawRect(accent.copy(alpha = SCAN_GLOW_ALPHA * (1 - t)), Offset(0f, y - glow), Size(size.width, glow * 2))
        drawLine(accent.copy(alpha = 1 - SCAN_FADE * t), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }
}

private val SCAN_GLOW = 6.dp
private const val ENTER_MS = 320
private const val EXIT_MS = 180
private const val SLIDE_DIVIDER = 16
private const val TAB_BAR_MS = 350
private const val SCAN_MS = 420
private const val SCAN_GLOW_ALPHA = 0.25f
private const val SCAN_FADE = 0.8f
