package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.ai.PsycheAiService
import com.example.data.integration.OAuthCallbackBus
import com.example.data.integration.PinterestIntegration
import com.example.data.integration.SpotifyIntegration
import com.example.data.model.UserProfile
import com.example.data.repository.PsycheRepository
import com.example.ui.components.AcousticWaveformPulse
import com.example.ui.components.ObsidianCard
import com.example.ui.components.SectionEyebrow
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ConversationArchiveScreen
import com.example.ui.screens.MemoryCenterScreen
import com.example.ui.screens.ObservatoryScreen
import com.example.ui.screens.ObsessionEngineScreen
import com.example.ui.screens.OnboardingFlow
import com.example.ui.screens.PinterestDepartmentScreen
import com.example.ui.screens.PsycheAiScreen
import com.example.ui.screens.PsycheDepartment
import com.example.ui.screens.QuotesCollectionScreen
import com.example.ui.screens.SonicForensicsScreen
import com.example.ui.screens.SoulProfileScreen
import com.example.ui.screens.SpotifyDepartmentScreen
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepPlum
import com.example.ui.theme.DustyPink
import com.example.ui.theme.HairlineSilver
import com.example.ui.theme.Lavender
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.ObsidianDepth
import com.example.ui.theme.PlumElevated
import com.example.ui.theme.SageVerified
import com.example.ui.theme.SilverAccent
import com.example.ui.theme.SilverMist
import com.example.ui.theme.SonicPsycheTheme
import com.example.viewmodel.ProfileLoadState
import com.example.viewmodel.PsycheViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must execute first before any Firebase AI Logic or Firestore calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        OAuthCallbackBus.handleRedirectUri(intent?.data)

        setContent {
            SonicPsycheTheme {
                SonicPsycheApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        OAuthCallbackBus.handleRedirectUri(intent.data)
    }
}

@Composable
private fun SonicPsycheApp() {
    val authUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    if (authUser == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = authUser!!.uid
        key(uid) {
            val psycheViewModel: PsycheViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = this[APPLICATION_KEY]!!
                        val firestore = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        PsycheViewModel(
                            repository = PsycheRepository(firestore, Firebase.auth),
                            aiService = PsycheAiService(),
                            spotifyIntegration = SpotifyIntegration(app),
                            pinterestIntegration = PinterestIntegration(app),
                            currentUserId = uid
                        )
                    }
                }
            )

            val profileState by psycheViewModel.profileState.collectAsStateWithLifecycle()

            val handleSignOut: () -> Unit = {
                signOutUser(credentialManager = credentialManager, scope = scope)
            }

            when (val state = profileState) {
                is ProfileLoadState.Loading -> {
                    LoadingVaultScreen()
                }
                is ProfileLoadState.Error -> {
                    ErrorVaultScreen(
                        message = state.message,
                        onSignOut = handleSignOut
                    )
                }
                is ProfileLoadState.Ready -> {
                    val profile = state.profile
                    if (profile == null || !profile.onboardingCompleted) {
                        OnboardingFlow(viewModel = psycheViewModel, profile = profile)
                    } else {
                        SonicPsycheWorkspace(
                            viewModel = psycheViewModel,
                            profile = profile,
                            onSignOut = handleSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingVaultScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(MidnightBlack, DeepPlum.copy(alpha = 0.7f), MidnightBlack))
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .padding(32.dp)
                .widthIn(max = 400.dp)
        ) {
            SectionEyebrow(text = "Opening Personal Vault", accentColor = DustyPink)
            Text(
                text = "SONIC PSYCHE",
                style = MaterialTheme.typography.displayMedium,
                color = SilverMist
            )
            AcousticWaveformPulse(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            )
            Text(
                text = "Synchronizing your acoustic, visual & memory archives...",
                style = MaterialTheme.typography.bodySmall,
                color = SilverAccent
            )
        }
    }
}

@Composable
private fun ErrorVaultScreen(
    message: String,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBlack)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        ObsidianCard(
            accentBorder = true,
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            SectionEyebrow(text = "Workspace Sync Interrupted", accentColor = CrimsonError)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Unable to Open Vault",
                style = MaterialTheme.typography.headlineMedium,
                color = SilverMist
            )
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = SilverAccent)
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, Lavender.copy(alpha = 0.6f)),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("vault_error_sign_out")
            ) {
                Text("SIGN OUT & RE-AUTHENTICATE", color = Lavender, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private val COMPACT_NAV_DEPARTMENTS = listOf(
    PsycheDepartment.OBSERVATORY,
    PsycheDepartment.PSYCHE_AI,
    PsycheDepartment.SONIC_FORENSICS,
    PsycheDepartment.PINTEREST,
    PsycheDepartment.MEMORY
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SonicPsycheWorkspace(
    viewModel: PsycheViewModel,
    profile: UserProfile,
    onSignOut: () -> Unit
) {
    var currentDepartmentName by rememberSaveable { mutableStateOf(PsycheDepartment.OBSERVATORY.name) }
    val currentDepartment = remember(currentDepartmentName) {
        PsycheDepartment.entries.firstOrNull { it.name == currentDepartmentName }
            ?: PsycheDepartment.OBSERVATORY
    }
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val navigateTo: (PsycheDepartment) -> Unit = { dept ->
        currentDepartmentName = dept.name
    }

    val openConversation: (String) -> Unit = { convId ->
        viewModel.selectConversation(convId)
        currentDepartmentName = PsycheDepartment.PSYCHE_AI.name
    }

    val investigateInPsycheAi: (String) -> Unit = { prompt ->
        currentDepartmentName = PsycheDepartment.PSYCHE_AI.name
        viewModel.investigateInPsycheAi(prompt)
    }

    BackHandler(enabled = currentDepartment != PsycheDepartment.OBSERVATORY) {
        currentDepartmentName = PsycheDepartment.OBSERVATORY.name
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(MidnightBlack, ObsidianDepth, MidnightBlack)
                )
            )
    ) {
        val isWideScreen = maxWidth >= 700.dp

        val departmentContent: @Composable (Modifier) -> Unit = { bodyModifier ->
            Column(
                modifier = bodyModifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(MidnightBlack, DeepPlum.copy(alpha = 0.32f), MidnightBlack)
                        )
                    )
            ) {
                if (statusBanner != null) {
                    Surface(
                        color = SageVerified.copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, SageVerified.copy(alpha = 0.5f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = SageVerified,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearStatusBanner() }) {
                                Text("OK", color = SageVerified)
                            }
                        }
                    }
                }
                if (errorBanner != null) {
                    Surface(
                        color = CrimsonContainer,
                        border = BorderStroke(0.75.dp, CrimsonError.copy(alpha = 0.5f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = errorBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonError,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearErrorBanner() }) {
                                Text("DISMISS", color = CrimsonError)
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 860.dp)
                    ) {
                        when (currentDepartment) {
                            PsycheDepartment.OBSERVATORY -> ObservatoryScreen(
                                viewModel = viewModel,
                                profile = profile,
                                onNavigate = navigateTo,
                                onOpenConversation = openConversation
                            )
                            PsycheDepartment.PSYCHE_AI -> PsycheAiScreen(
                                viewModel = viewModel,
                                profile = profile,
                                onOpenArchive = { navigateTo(PsycheDepartment.ARCHIVE) },
                                onOpenMemoryCenter = { navigateTo(PsycheDepartment.MEMORY) }
                            )
                            PsycheDepartment.SOUL_PROFILE -> SoulProfileScreen(
                                viewModel = viewModel,
                                profile = profile
                            )
                            PsycheDepartment.SONIC_FORENSICS -> SonicForensicsScreen(
                                viewModel = viewModel,
                                onOpenSpotifyDept = { navigateTo(PsycheDepartment.SPOTIFY) }
                            )
                            PsycheDepartment.OBSESSION_ENGINE -> ObsessionEngineScreen(
                                viewModel = viewModel
                            )
                            PsycheDepartment.PINTEREST -> PinterestDepartmentScreen(
                                viewModel = viewModel,
                                profile = profile,
                                onInvestigateInPsycheAi = investigateInPsycheAi
                            )
                            PsycheDepartment.SPOTIFY -> SpotifyDepartmentScreen(
                                viewModel = viewModel,
                                profile = profile,
                                onInvestigateInPsycheAi = investigateInPsycheAi
                            )
                            PsycheDepartment.QUOTES -> QuotesCollectionScreen(
                                viewModel = viewModel,
                                onInvestigateInPsycheAi = investigateInPsycheAi
                            )
                            PsycheDepartment.ARCHIVE -> ConversationArchiveScreen(
                                viewModel = viewModel,
                                onOpenConversation = openConversation
                            )
                            PsycheDepartment.MEMORY -> MemoryCenterScreen(
                                viewModel = viewModel
                            )
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = ObsidianDepth,
                    contentColor = SilverMist,
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Spacer(Modifier.height(8.dp))
                        PsycheDepartment.entries.forEach { dept ->
                            val selected = dept == currentDepartment
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dept) },
                                icon = {
                                    Icon(
                                        imageVector = dept.icon,
                                        contentDescription = dept.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = dept.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MidnightBlack,
                                    selectedTextColor = Lavender,
                                    indicatorColor = Lavender,
                                    unselectedIconColor = SilverAccent,
                                    unselectedTextColor = SilverAccent
                                ),
                                modifier = Modifier.testTag("rail_${dept.route}")
                            )
                        }
                    }
                    HorizontalDivider(color = HairlineSilver, modifier = Modifier.padding(horizontal = 12.dp))
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .testTag("rail_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = DustyPink
                        )
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = currentDepartment.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = SilverMist
                                    )
                                    Text(
                                        text = "${profile.username.uppercase()} • ${profile.archetypeName.ifBlank { "SONIC PSYCHE" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Lavender,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MidnightBlack.copy(alpha = 0.92f)
                            )
                        )
                    }
                ) { innerPadding ->
                    departmentContent(Modifier.padding(innerPadding))
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = ObsidianDepth,
                        drawerContentColor = SilverMist,
                        modifier = Modifier.width(304.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SectionEyebrow(text = "SONIC PSYCHE", accentColor = DustyPink)
                                Text(
                                    text = profile.username.ifBlank { "Owner" },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SilverMist
                                )
                                Text(
                                    text = profile.archetypeName.ifBlank { "Personal Intelligence" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Lavender,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HorizontalDivider(
                                color = HairlineSilver,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )

                            PsycheDepartment.entries.forEach { dept ->
                                val selected = dept == currentDepartment
                                NavigationDrawerItem(
                                    label = {
                                        Text(
                                            text = dept.label,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    selected = selected,
                                    onClick = {
                                        navigateTo(dept)
                                        scope.launch { drawerState.close() }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = dept.icon,
                                            contentDescription = dept.label,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = PlumElevated,
                                        selectedIconColor = Lavender,
                                        selectedTextColor = Lavender,
                                        unselectedContainerColor = Color.Transparent,
                                        unselectedIconColor = SilverAccent,
                                        unselectedTextColor = SilverMist
                                    ),
                                    modifier = Modifier
                                        .padding(vertical = 2.dp)
                                        .testTag("drawer_${dept.route}")
                                )
                            }

                            HorizontalDivider(
                                color = HairlineSilver,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )

                            NavigationDrawerItem(
                                label = {
                                    Text(
                                        text = "Sign Out",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    onSignOut()
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Sign out of Sonic Psyche",
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    unselectedContainerColor = Color.Transparent,
                                    unselectedIconColor = DustyPink,
                                    unselectedTextColor = DustyPink
                                ),
                                modifier = Modifier.testTag("drawer_sign_out_button")
                            )
                        }
                    }
                }
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        CenterAlignedTopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_departments_drawer")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Menu,
                                        contentDescription = "Open all 10 departments menu",
                                        tint = SilverMist
                                    )
                                }
                            },
                            title = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = currentDepartment.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = SilverMist,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile.username.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Lavender
                                    )
                                }
                            },
                            actions = {
                                if (currentDepartment != PsycheDepartment.PSYCHE_AI) {
                                    IconButton(
                                        onClick = { navigateTo(PsycheDepartment.PSYCHE_AI) },
                                        modifier = Modifier.testTag("topbar_psyche_ai_shortcut")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = "Open Psyche AI",
                                            tint = Lavender
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MidnightBlack.copy(alpha = 0.94f)
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = ObsidianDepth,
                            tonalElevation = 0.dp
                        ) {
                            COMPACT_NAV_DEPARTMENTS.forEach { dept ->
                                val selected = dept == currentDepartment
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dept) },
                                    icon = {
                                        Icon(
                                            imageVector = dept.icon,
                                            contentDescription = dept.label,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dept.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MidnightBlack,
                                        selectedTextColor = Lavender,
                                        indicatorColor = Lavender,
                                        unselectedIconColor = SilverAccent,
                                        unselectedTextColor = SilverAccent
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${dept.route}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    departmentContent(Modifier.padding(innerPadding))
                }
            }
        }
    }
}
