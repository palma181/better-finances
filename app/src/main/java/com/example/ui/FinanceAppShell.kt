package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ThemeMode
import com.example.data.model.FinanceDashboardData
import com.example.ui.auth.signOut
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    OVERVIEW("resumen", R.string.nav_overview, Icons.Rounded.PieChart, Icons.Outlined.PieChart),
    TRANSACTIONS("movimientos", R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    BUDGETS("presupuesto", R.string.nav_budgets, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    GOALS("ahorro", R.string.nav_goals, Icons.Rounded.Savings, Icons.Outlined.Savings),
    SETTINGS("ajustes", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceAppShell(
    viewModel: FinanceViewModel,
    currentUser: FirebaseUser,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val tabs = remember { AppTab.entries }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val currentTab = tabs[pagerState.currentPage]

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun scrollToTab(tab: AppTab) {
        scope.launch {
            pagerState.animateScrollToPage(
                page = tab.ordinal,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (pagerState.currentPage != 0) {
        BackHandler {
            scrollToTab(AppTab.OVERVIEW)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "topbar_subtitle",
                            ) { tab ->
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("topbar_theme_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(
                                    if (isDarkTheme) R.string.theme_switch_to_light else R.string.theme_switch_to_dark
                                ),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        tabs.forEach { tab ->
                            val selected = pagerState.currentPage == tab.ordinal
                            NavigationBarItem(
                                selected = selected,
                                onClick = { scrollToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        tabs.forEach { tab ->
                            val selected = pagerState.currentPage == tab.ordinal
                            NavigationRailItem(
                                selected = selected,
                                onClick = { scrollToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${tab.route}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .consumeWindowInsets(innerPadding)
                        .imePadding(),
                ) {
                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Cargando tus finanzas…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        is UiState.Success<FinanceDashboardData> -> {
                            val data = state.data
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                flingBehavior = PagerDefaults.flingBehavior(
                                    state = pagerState,
                                    snapAnimationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ),
                                modifier = Modifier.fillMaxSize(),
                            ) { pageIndex ->
                                when (tabs[pageIndex]) {
                                    AppTab.OVERVIEW -> OverviewScreen(
                                        data = data,
                                        onSelectGranularity = { viewModel.setGranularity(it) },
                                        onPreviousPeriod = { viewModel.shiftPeriod(-1) },
                                        onNextPeriod = { viewModel.shiftPeriod(1) },
                                        onResetToToday = { viewModel.resetToToday() },
                                        onNavigateToTransactions = { scrollToTab(AppTab.TRANSACTIONS) },
                                        onNavigateToGoals = { scrollToTab(AppTab.GOALS) },
                                    )

                                    AppTab.TRANSACTIONS -> TransactionsScreen(
                                        data = data,
                                        isBusy = isBusy,
                                        onSelectGranularity = { viewModel.setGranularity(it) },
                                        onPreviousPeriod = { viewModel.shiftPeriod(-1) },
                                        onNextPeriod = { viewModel.shiftPeriod(1) },
                                        onResetToToday = { viewModel.resetToToday() },
                                        onAddTransaction = { type, category, amount, date, note, onSuccess ->
                                            viewModel.addTransaction(type, category, amount, date, note, onSuccess)
                                        },
                                        onDeleteTransaction = { txId -> viewModel.deleteTransaction(txId) },
                                    )

                                    AppTab.BUDGETS -> BudgetsScreen(
                                        data = data,
                                        onSelectGranularity = { viewModel.setGranularity(it) },
                                        onPreviousPeriod = { viewModel.shiftPeriod(-1) },
                                        onNextPeriod = { viewModel.shiftPeriod(1) },
                                        onResetToToday = { viewModel.resetToToday() },
                                        onSaveBudget = { category, limit -> viewModel.setBudget(category, limit) },
                                    )

                                    AppTab.GOALS -> GoalsScreen(
                                        data = data,
                                        isBusy = isBusy,
                                        onSelectGranularity = { viewModel.setGranularity(it) },
                                        onAddGoal = { name, target, due, onSuccess ->
                                            viewModel.addGoal(name, target, due, onSuccess)
                                        },
                                        onDeleteGoal = { goalId -> viewModel.deleteGoal(goalId) },
                                        onRecordEntry = { goalId, delta -> viewModel.recordGoalEntry(goalId, delta) },
                                    )

                                    AppTab.SETTINGS -> SettingsScreen(
                                        data = data,
                                        themeMode = themeMode,
                                        isDarkTheme = isDarkTheme,
                                        onSelectThemeMode = onSelectThemeMode,
                                        onToggleTheme = onToggleTheme,
                                        userDisplayName = currentUser.displayName,
                                        userEmail = currentUser.email,
                                        isBusy = isBusy,
                                        onSelectCurrency = { viewModel.setCurrency(it) },
                                        onBuildExportJson = { viewModel.buildExportJson() },
                                        onImportJson = { viewModel.importBackupJson(it) },
                                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                        onSignOut = {
                                            signOut(
                                                credentialManager = CredentialManager.create(context),
                                                scope = scope,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
