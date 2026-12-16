package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ai.AliAiBrain
import com.example.auth.GoogleAuthHelper
import com.example.automation.LeonActionExecutor
import com.example.data.FirebaseCloudSync
import com.example.data.LeonDatabase
import com.example.data.LeonRepository
import com.example.service.VoiceServiceBridge
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MidnightSlate
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

const val ROUTE_HUD = "hud_dashboard"
const val ROUTE_CHAT = "chat_screen"
const val ROUTE_CONTROL = "control_deck"
const val ROUTE_RADAR = "sixth_sense_radar"
const val ROUTE_MEMORY = "memory_vault"
const val ROUTE_SECURITY = "security_vault"
const val ROUTE_NEWS = "live_news"
const val ROUTE_OFFLINE_VISION = "offline_vision"
const val ROUTE_SOCIAL_POSTER = "social_poster"
const val ROUTE_LIFE_COMPASS = "life_compass"
const val ROUTE_CALL_ASSISTANT = "call_assistant"
const val ROUTE_LOGIN = "account_login"

private data class LeonNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val leonDestinations = listOf(
    LeonNavDestination(ROUTE_HUD, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_hud"),
    LeonNavDestination(ROUTE_CHAT, "Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    LeonNavDestination(ROUTE_MEMORY, "History", Icons.Filled.History, Icons.Outlined.History, "nav_memory"),
    LeonNavDestination(ROUTE_SECURITY, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_security")
)

@Composable
fun LeonAppNavigation() {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember {
        mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull())
    }
    val localSession by com.example.auth.LocalAuthSession.sessionFlow.collectAsStateWithLifecycle()
    val persistedLocalUser = remember(context, localSession) {
        localSession ?: com.example.auth.LocalAuthSession.current(context)
    }

    DisposableEffect(Unit) {
        val firebaseAuth = runCatching { Firebase.auth }.getOrNull()
        val authListener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        firebaseAuth?.addAuthStateListener(authListener)
        onDispose {
            firebaseAuth?.removeAuthStateListener(authListener)
        }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null && persistedLocalUser == null && GoogleAuthHelper.attemptAutoSignIn(context, credentialManager)) {
            currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        }
    }

    val activeUid = currentUser?.uid ?: persistedLocalUser?.uid
    if (activeUid.isNullOrBlank()) {
        LaunchedEffect(Unit) {
            VoiceServiceBridge.setForegroundUiActive(false)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            DeepObsidian,
                            Color(0xFF100B26),
                            DeepObsidian
                        )
                    )
                )
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                AuthGateScreen(
                    onAuthSuccess = {
                        currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
        return
    }

    key(activeUid) {
        AuthenticatedLeonApp(uid = activeUid)
    }
}

@Composable
private fun AuthenticatedLeonApp(uid: String) {
    val viewModel: LeonViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = LeonDatabase.getInstance(app.applicationContext)
                val repo = LeonRepository(db, app.applicationContext)
                val cloudSync = FirebaseCloudSync(app.applicationContext, repo)
                LeonViewModel(
                    repository = repo,
                    aliBrain = AliAiBrain(app.applicationContext),
                    executor = LeonActionExecutor(app.applicationContext),
                    appContext = app.applicationContext,
                    cloudSync = cloudSync
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HUD
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val openOfflineVisionTrigger by viewModel.openOfflineVisionTrigger.collectAsStateWithLifecycle()
    val openSocialPosterTrigger by viewModel.openSocialPosterTrigger.collectAsStateWithLifecycle()
    val openLifeCompassTrigger by viewModel.openLifeCompassTrigger.collectAsStateWithLifecycle()
    val openCallAssistantTrigger by viewModel.openCallAssistantTrigger.collectAsStateWithLifecycle()
    val openLoginTrigger by viewModel.openLoginTrigger.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var centerOrbTrigger by rememberSaveable { mutableIntStateOf(0) }

    val navigateToTopDestination: (String) -> Unit = { route ->
        if (route == ROUTE_HUD) {
            navController.popBackStack(ROUTE_HUD, inclusive = false)
        } else {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> VoiceServiceBridge.setForegroundUiActive(true)
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            VoiceServiceBridge.setForegroundUiActive(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    LaunchedEffect(openOfflineVisionTrigger) {
        if (openOfflineVisionTrigger > 0) {
            navController.navigate(ROUTE_OFFLINE_VISION) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(openSocialPosterTrigger) {
        if (openSocialPosterTrigger > 0) {
            navController.navigate(ROUTE_SOCIAL_POSTER) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(openLifeCompassTrigger) {
        if (openLifeCompassTrigger > 0) {
            navController.navigate(ROUTE_LIFE_COMPASS) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(openCallAssistantTrigger) {
        if (openCallAssistantTrigger > 0) {
            navController.navigate(ROUTE_CALL_ASSISTANT) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(openLoginTrigger) {
        if (openLoginTrigger > 0) {
            navController.navigate(ROUTE_LOGIN) {
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian)
    ) {
        val useRail = maxWidth >= 700.dp
        val isHud = currentRoute == ROUTE_HUD

        if (isHud) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.img_ali_home_dragon_bg),
                    contentDescription = "ALI AI Dragon Eye Lightning Scene",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF06020C).copy(alpha = 0.24f),
                                    Color(0xFF070210).copy(alpha = 0.10f),
                                    Color(0xFF080416).copy(alpha = 0.34f),
                                    Color(0xFF050311).copy(alpha = 0.56f)
                                )
                            )
                        )
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                DeepObsidian,
                                Color(0xFF100B26),
                                DeepObsidian
                            )
                        )
                    )
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    AliFloatingPillBottomBar(
                        currentRoute = currentRoute,
                        onSelectRoute = navigateToTopDestination,
                        onCenterOrbClick = {
                            if (currentRoute != ROUTE_HUD) {
                                navigateToTopDestination(ROUTE_HUD)
                            }
                            centerOrbTrigger += 1
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MidnightSlate.copy(alpha = 0.94f)) {
                        leonDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopDestination(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = DeepObsidian,
                                    selectedTextColor = AmberCaution,
                                    indicatorColor = AmberCaution,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HUD
                        ) {
                            composable(ROUTE_HUD) {
                                HudDashboardScreen(
                                    viewModel = viewModel,
                                    externalOrbTrigger = centerOrbTrigger,
                                    onOpenChat = { navigateToTopDestination(ROUTE_CHAT) },
                                    onOpenCreateImage = {
                                        navController.navigate(ROUTE_SOCIAL_POSTER) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenWrite = { navigateToTopDestination(ROUTE_MEMORY) },
                                    onOpenSettings = { navigateToTopDestination(ROUTE_SECURITY) },
                                    onOpenControl = {
                                        navController.navigate(ROUTE_CONTROL) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenRadar = {
                                        navController.navigate(ROUTE_RADAR) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenNews = {
                                        navController.navigate(ROUTE_NEWS) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenOfflineVision = {
                                        navController.navigate(ROUTE_OFFLINE_VISION) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenLifeCompass = {
                                        navController.navigate(ROUTE_LIFE_COMPASS) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenCallAssistant = {
                                        navController.navigate(ROUTE_CALL_ASSISTANT) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenLogin = {
                                        navController.navigate(ROUTE_LOGIN) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_CHAT) {
                                ChatScreen(
                                    viewModel = viewModel,
                                    onJumpToVoiceTalk = {
                                        navigateToTopDestination(ROUTE_HUD)
                                        centerOrbTrigger += 1
                                    }
                                )
                            }
                            composable(ROUTE_CONTROL) {
                                AutomationScreen(
                                    viewModel = viewModel,
                                    onOpenSocialPoster = {
                                        navController.navigate(ROUTE_SOCIAL_POSTER) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenCallAssistant = {
                                        navController.navigate(ROUTE_CALL_ASSISTANT) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_RADAR) {
                                SixthSenseScreen(viewModel = viewModel)
                            }
                            composable(ROUTE_MEMORY) {
                                MemoryScreen(
                                    viewModel = viewModel,
                                    onOpenNews = {
                                        navController.navigate(ROUTE_NEWS) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenOfflineVision = {
                                        navController.navigate(ROUTE_OFFLINE_VISION) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenSocialPoster = {
                                        navController.navigate(ROUTE_SOCIAL_POSTER) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenLifeCompass = {
                                        navController.navigate(ROUTE_LIFE_COMPASS) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenCallAssistant = {
                                        navController.navigate(ROUTE_CALL_ASSISTANT) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_SECURITY) {
                                PermissionsScreen(
                                    viewModel = viewModel,
                                    onOpenLogin = {
                                        navController.navigate(ROUTE_LOGIN) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_NEWS) {
                                NewsScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_OFFLINE_VISION) {
                                OfflineVisionScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_SOCIAL_POSTER) {
                                SocialPosterScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_LIFE_COMPASS) {
                                LifeCompassScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_CALL_ASSISTANT) {
                                CallAssistantScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_LOGIN) {
                                AccountLoginScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenMemoryVault = { navigateToTopDestination(ROUTE_MEMORY) }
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
private fun AliFloatingPillBottomBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
    onCenterOrbClick: () -> Unit
) {
    val activeGold = Color(0xFFF5A623)
    val inactiveSlate = Color(0xFF8C87AD)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF0E091E).copy(alpha = 0.78f),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFA855F7).copy(alpha = 0.58f),
                        Color(0xFF6366F1).copy(alpha = 0.42f),
                        Color(0xFFC084FC).copy(alpha = 0.58f)
                    )
                )
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leftItems = leonDestinations.take(2)
                val rightItems = leonDestinations.drop(2)

                leftItems.forEach { dest ->
                    PillNavItem(
                        dest = dest,
                        selected = currentRoute == dest.route,
                        activeGold = activeGold,
                        inactiveColor = inactiveSlate,
                        onClick = { onSelectRoute(dest.route) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.width(74.dp))

                rightItems.forEach { dest ->
                    PillNavItem(
                        dest = dest,
                        selected = currentRoute == dest.route,
                        activeGold = activeGold,
                        inactiveColor = inactiveSlate,
                        onClick = { onSelectRoute(dest.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Elevated fiery dragon-eye orb protruding above center
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(76.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF6B00).copy(alpha = 0.34f),
                            Color(0xFFDC2626).copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
                .clip(CircleShape)
                .clickable(onClick = onCenterOrbClick)
                .semantics { contentDescription = "Talk to ALI AI Cosmic Core" }
                .testTag("nav_center_orb"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ali_fiery_eye_orb),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun PillNavItem(
    dest: LeonNavDestination,
    selected: Boolean,
    activeGold: Color,
    inactiveColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(dest.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
            contentDescription = dest.label,
            tint = if (selected) activeGold else inactiveColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = dest.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.1.sp
            ),
            color = if (selected) activeGold else inactiveColor,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        if (selected) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(activeGold)
            )
        } else {
            Spacer(modifier = Modifier.height(3.dp))
        }
    }
}
