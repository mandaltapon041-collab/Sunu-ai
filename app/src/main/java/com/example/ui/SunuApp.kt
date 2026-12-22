package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PendingPhoneAction
import com.example.data.PhoneActionType
import com.example.data.signOutUser
import com.example.ui.components.SunuAtmosphere
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.SunuTheme
import com.example.ui.theme.SunuThemePreset
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class SunuTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("HOME", Icons.Rounded.Home, Icons.Outlined.Home),
    CHAT("CHAT", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    STUDIO("STUDIO", Icons.Rounded.Palette, Icons.Outlined.Palette),
    TOOLS("TOOLS", Icons.Rounded.Build, Icons.Outlined.Build),
    SETTINGS("SETTINGS", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun SunuApp(wakeTriggerToken: Int) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        SunuTheme {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val user = currentUser!!
        key(user.uid) {
            AuthenticatedSunuShell(
                uid = user.uid,
                defaultDisplayName = user.displayName ?: "Friend",
                wakeTriggerToken = wakeTriggerToken
            )
        }
    }
}

@Composable
private fun AuthenticatedSunuShell(
    uid: String,
    defaultDisplayName: String,
    wakeTriggerToken: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SunuViewModel = viewModel(
        key = uid,
        factory = SunuViewModel.provideFactory(context, uid, defaultDisplayName)
    )

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingPhoneAction.collectAsStateWithLifecycle()

    val themePreset = remember(profile?.selectedTheme) {
        SunuThemePreset.fromId(profile?.selectedTheme ?: "obsidian_violet")
    }

    var currentTab by remember { mutableStateOf(SunuTab.HOME) }
    var studioInitialTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(wakeTriggerToken) {
        if (wakeTriggerToken > 0) {
            currentTab = SunuTab.HOME
            viewModel.onWakePhraseActivated()
        }
    }

    BackHandler(enabled = currentTab != SunuTab.HOME) {
        currentTab = SunuTab.HOME
    }

    val needsOnboarding = profile != null && profile?.onboardingCompleted == false && !localPrefs.localOnboardingDone

    SunuTheme(preset = themePreset) {
        if (needsOnboarding) {
            OnboardingScreen(
                onComplete = { lang, provider, wake, endpoint, key, model ->
                    viewModel.completeOnboarding(lang, provider, wake, endpoint, key, model)
                }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                tonalElevation = 8.dp,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                SunuTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    SunuAtmosphere {
                        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                    modifier = Modifier.fillMaxHeight().statusBarsPadding()
                                ) {
                                    Spacer(Modifier.size(12.dp))
                                    SunuTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                when (currentTab) {
                                    SunuTab.HOME -> HomeScreen(
                                        viewModel = viewModel,
                                        onOpenChat = { m ->
                                            viewModel.setChatMode(m)
                                            currentTab = SunuTab.CHAT
                                        },
                                        onOpenConversation = { id ->
                                            viewModel.selectConversation(id)
                                            currentTab = SunuTab.CHAT
                                        },
                                        onOpenStudio = { tabIdx ->
                                            studioInitialTab = tabIdx
                                            currentTab = SunuTab.STUDIO
                                        },
                                        onOpenTools = { currentTab = SunuTab.TOOLS },
                                        onOpenSettings = { currentTab = SunuTab.SETTINGS }
                                    )
                                    SunuTab.CHAT -> ChatScreen(viewModel = viewModel)
                                    SunuTab.STUDIO -> StudioScreen(viewModel = viewModel, initialTab = studioInitialTab)
                                    SunuTab.TOOLS -> ToolsScreen(viewModel = viewModel)
                                    SunuTab.SETTINGS -> SettingsScreen(
                                        viewModel = viewModel,
                                        onLogout = {
                                            viewModel.stopVoice()
                                            signOutUser(credentialManager, scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            pendingAction?.let { action ->
                PhoneActionConfirmationDialog(
                    action = action,
                    onConfirm = { viewModel.confirmPhoneAction() },
                    onDismiss = { viewModel.dismissPhoneAction() }
                )
            }
        }
    }
}

@Composable
private fun PhoneActionConfirmationDialog(
    action: PendingPhoneAction,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val heading = when (action.type) {
        PhoneActionType.CALL -> "Confirm Call"
        PhoneActionType.SMS -> "Confirm Message"
        PhoneActionType.OPEN_APP -> "Open App"
        PhoneActionType.OPEN_REELS -> "Open Instagram Reels"
        PhoneActionType.OPEN_WHATSAPP_CHAT -> "Prepare WhatsApp Message"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            Column {
                Text("Target: ${action.targetName}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(6.dp))
                Text(action.targetDetail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (action.messageBody.isNotBlank()) {
                    Spacer(Modifier.size(8.dp))
                    Text("Message: \"${action.messageBody}\"", style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Confirm") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
