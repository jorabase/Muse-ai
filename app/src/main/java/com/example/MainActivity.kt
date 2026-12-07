package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import com.example.network.hatch.VmMediaFetcher
import com.example.network.workspace.WorkspaceTab
import com.example.system.MuseBiometricAuthenticator
import com.example.ui.auth.AccountSelectionScreen
import com.example.ui.auth.AuthRootDestination
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.CancelDeletionDialog
import com.example.ui.auth.CheckpointWebViewDialog
import com.example.ui.auth.ContactEntryScreen
import com.example.ui.auth.MuseLandingScreen
import com.example.ui.auth.OtpVerificationScreen
import com.example.ui.auth.PasswordVerificationScreen
import com.example.ui.auth.RegisterCompletionScreen
import com.example.ui.auth.TwoFactorScreen
import com.example.ui.inspector.LiveApiInspectorPane
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseRed
import com.example.ui.theme.MuseTheme
import com.example.ui.theme.museColors
import com.example.ui.workspace.MuseWorkspaceShell
import com.example.ui.workspace.MuseWorkspaceViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

  private val authViewModel: AuthViewModel by viewModels()
  private val workspaceViewModel: MuseWorkspaceViewModel by viewModels {
    MuseWorkspaceViewModel.Factory(application, authViewModel.authRepository)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val imageLoader = ImageLoader.Builder(applicationContext)
      .okHttpClient { authViewModel.authRepository.httpClient }
      .components {
        add(VmMediaFetcher.UriFactory(workspaceViewModel.repository.gatewayClient, authViewModel.authRepository))
        add(VmMediaFetcher.StringFactory(workspaceViewModel.repository.gatewayClient, authViewModel.authRepository))
      }
      .crossfade(true)
      .build()
    Coil.setImageLoader(imageLoader)

    dispatchExternalIntent(intent)

    setContent {
      val workspaceState by workspaceViewModel.uiState.collectAsStateWithLifecycle()
      val lifecycleOwner = LocalLifecycleOwner.current
      var isBiometricUnlocked by rememberSaveable { mutableStateOf(!workspaceState.appLockRequired) }

      LaunchedEffect(workspaceState.appLockRequired) {
        if (!workspaceState.appLockRequired) {
          isBiometricUnlocked = true
        }
      }

      DisposableEffect(lifecycleOwner, workspaceState.appLockRequired) {
        val observer = LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_STOP && workspaceState.appLockRequired) {
            isBiometricUnlocked = false
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      MuseTheme(
        themeMode = workspaceState.themeMode,
        chatThemeKey = workspaceState.chatThemeKey,
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          MuseRootScreen(
            authViewModel = authViewModel,
            workspaceViewModel = workspaceViewModel,
          )
          if (workspaceState.appLockRequired && !isBiometricUnlocked) {
            MuseAppLockOverlay(
              onUnlocked = { isBiometricUnlocked = true },
            )
          }
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    dispatchExternalIntent(intent)
  }

  private fun dispatchExternalIntent(intent: Intent?) {
    if (intent == null) return
    val targetTab = intent.getStringExtra(MuseAssistActivity.EXTRA_TARGET_TAB)
    val prefillPrompt = intent.getStringExtra(MuseAssistActivity.EXTRA_PREFILL_PROMPT)

    when (targetTab) {
      "VOICE_CALL" -> workspaceViewModel.openVoiceCall(startImmediately = false)
      "FEED" -> workspaceViewModel.selectTab(WorkspaceTab.FEED)
      "GOALS" -> workspaceViewModel.selectTab(WorkspaceTab.GOALS)
      "IDEAS" -> workspaceViewModel.selectTab(WorkspaceTab.IDEAS)
      "LIBRARY" -> workspaceViewModel.selectTab(WorkspaceTab.LIBRARY)
      "SPACES" -> workspaceViewModel.selectTab(WorkspaceTab.SPACES)
      "MAIN_CHAT" -> workspaceViewModel.selectTab(WorkspaceTab.MAIN_CHAT)
    }
    if (!prefillPrompt.isNullOrBlank()) {
      workspaceViewModel.handleIncomingExternalPrompt(prefillPrompt)
    }

    when (intent.action) {
      Intent.ACTION_SEND -> {
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (!sharedText.isNullOrBlank()) {
          workspaceViewModel.handleIncomingExternalPrompt(sharedText)
        }
      }
      Intent.ACTION_PROCESS_TEXT -> {
        val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
        if (!selected.isNullOrBlank()) {
          workspaceViewModel.handleIncomingExternalPrompt("Explain or assist with this text:\n\n$selected")
        }
      }
      Intent.ACTION_VIEW -> {
        val data = intent.data ?: return
        val promptParam = data.getQueryParameter("prompt")
        if (!promptParam.isNullOrBlank()) {
          workspaceViewModel.handleIncomingExternalPrompt(promptParam)
        } else if (data.path?.contains("/peer/accept") == true) {
          workspaceViewModel.handleIncomingExternalPrompt("Open peer invite: $data")
        }
      }
    }
  }
}

@Composable
private fun MuseRootScreen(
  authViewModel: AuthViewModel,
  workspaceViewModel: MuseWorkspaceViewModel,
) {
  val authState by authViewModel.uiState.collectAsStateWithLifecycle()
  val cookies by authViewModel.cookies.collectAsStateWithLifecycle()
  val inspectorEntries by authViewModel.inspectorEntries.collectAsStateWithLifecycle()
  val activityContext = LocalContext.current
  val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
  val coroutineScope = rememberCoroutineScope()

  val errorCount = remember(inspectorEntries) { inspectorEntries.count { it.isError } }
  val isWorkspace = authState.destination == AuthRootDestination.WORKSPACE

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 900.dp

    if (!isExpanded && pagerState.currentPage == 1) {
      BackHandler {
        coroutineScope.launch { pagerState.animateScrollToPage(0) }
      }
    }

    val openInspector: () -> Unit = {
      if (!isExpanded) {
        coroutineScope.launch { pagerState.animateScrollToPage(1) }
      }
    }

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      containerColor = MaterialTheme.colorScheme.background,
      bottomBar = {
        if (!isExpanded && (!isWorkspace || pagerState.currentPage == 1)) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            NavigationBarItem(
              selected = pagerState.currentPage == 0,
              onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
              icon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = stringResource(R.string.nav_muse)) },
              label = { Text(stringResource(R.string.nav_muse)) },
              modifier = Modifier.testTag("bottom_tab_muse"),
            )
            NavigationBarItem(
              selected = pagerState.currentPage == 1,
              onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
              icon = {
                BadgedBox(
                  badge = {
                    if (inspectorEntries.isNotEmpty()) {
                      Badge(
                        containerColor = if (errorCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                      ) {
                        Text("${inspectorEntries.size}")
                      }
                    }
                  }
                ) {
                  Icon(Icons.Rounded.Http, contentDescription = stringResource(R.string.nav_inspector))
                }
              },
              label = { Text(stringResource(R.string.nav_inspector)) },
              modifier = Modifier.testTag("bottom_tab_inspector"),
            )
          }
        }
      },
    ) { innerPadding ->
      val primaryContent: @Composable () -> Unit = {
        when (authState.destination) {
          AuthRootDestination.RESTORING -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
          AuthRootDestination.LANDING -> {
            MuseLandingScreen(
              uiState = authState,
              onSmartContactChange = authViewModel::onSmartContactChanged,
              onCountrySelected = authViewModel::onCountrySelected,
              onTransportModeChange = authViewModel::setTransportMode,
              onContinue = { authViewModel.sendOtp(isResend = false) },
              onOpenPassword = authViewModel::openPasswordStep,
              onGoogleSignIn = { authViewModel.signInWithGoogle(activityContext) },
              onPasskeySignIn = { authViewModel.signInWithPasskey(activityContext) },
              onSavedAccountClick = authViewModel::sendSavedAccountOtp,
              onDismissError = authViewModel::clearError,
              onOpenInspector = openInspector,
            )
          }
          AuthRootDestination.CONTACT_ENTRY -> {
            ContactEntryScreen(
              uiState = authState,
              onBack = authViewModel::navigateToLanding,
              onSmartContactChange = authViewModel::onSmartContactChanged,
              onCountrySelected = authViewModel::onCountrySelected,
              onTransportModeChange = authViewModel::setTransportMode,
              onSendOtp = { authViewModel.sendOtp(isResend = false) },
              onOpenPassword = authViewModel::openPasswordStep,
              onGoogleSignIn = { authViewModel.signInWithGoogle(activityContext) },
              onPasskeySignIn = { authViewModel.signInWithPasskey(activityContext) },
              onDismissError = authViewModel::clearError,
              onOpenInspector = openInspector,
            )
          }
          AuthRootDestination.OTP_VERIFY -> {
            OtpVerificationScreen(
              uiState = authState,
              onBack = authViewModel::navigateToContactEntry,
              onOtpChange = authViewModel::onOtpChanged,
              onRememberDeviceChange = authViewModel::onRememberDeviceChanged,
              onVerifyOtp = authViewModel::verifyOtp,
              onResendOtp = { authViewModel.sendOtp(isResend = true) },
              onUsePassword = authViewModel::openPasswordStep,
              onDismissError = authViewModel::clearError,
              onOpenInspector = openInspector,
            )
          }
          AuthRootDestination.PASSWORD_VERIFY -> {
            PasswordVerificationScreen(
              uiState = authState,
              onBack = authViewModel::navigateToContactEntry,
              onPasswordChange = authViewModel::onPasswordChanged,
              onSubmitPassword = authViewModel::confirmPassword,
              onDismissError = authViewModel::clearError,
              onOpenInspector = openInspector,
            )
          }
          AuthRootDestination.TWO_FACTOR -> {
            TwoFactorScreen(
              uiState = authState,
              onBack = authViewModel::navigateToContactEntry,
              onSendTwoFactorCode = authViewModel::sendTwoFactorCode,
              onCodeChange = authViewModel::onTwoFactorCodeChanged,
              onConfirmCode = authViewModel::confirmTwoFactorCode,
              onDismissError = authViewModel::clearError,
              onOpenInspector = openInspector,
            )
          }
          AuthRootDestination.ACCOUNT_SELECT -> {
            AccountSelectionScreen(
              uiState = authState,
              onBack = authViewModel::navigateToContactEntry,
              onSelectAccount = authViewModel::selectAccount,
              onDismissError = authViewModel::clearError,
              onOpenInspector = openInspector,
            )
          }
          AuthRootDestination.REGISTER_COMPLETION -> {
            RegisterCompletionScreen(
              uiState = authState,
              onBack = authViewModel::navigateToContactEntry,
              onFirstNameChange = authViewModel::onFirstNameChanged,
              onLastNameChange = authViewModel::onLastNameChanged,
              onDobChange = authViewModel::onDobChanged,
              onPasswordChange = authViewModel::onPasswordChanged,
              onTosAcceptedChange = authViewModel::onTosAcceptedChanged,
              onSubmit = authViewModel::submitRegistrationCompletion,
              onDismissError = authViewModel::clearError,
              onOpenInspector = openInspector,
            )
          }
          AuthRootDestination.WORKSPACE -> {
            MuseWorkspaceShell(
              authState = authState,
              workspaceViewModel = workspaceViewModel,
              cookies = cookies,
              showInspectorShortcut = !isExpanded,
              onRefreshPostLogin = authViewModel::runPostLoginPipeline,
              onSignOut = authViewModel::signOutAndReset,
              onOpenInspector = openInspector,
            )
          }
        }
      }

      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isExpanded) {
          Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1.1f).fillMaxHeight()) {
              primaryContent()
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(modifier = Modifier.weight(0.9f).fillMaxHeight()) {
              LiveApiInspectorPane(
                entries = inspectorEntries,
                onClearLogs = authViewModel::clearInspectorLogs,
              )
            }
          }
        } else {
          HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            userScrollEnabled = !isWorkspace || pagerState.currentPage == 1,
            modifier = Modifier.fillMaxSize(),
          ) { page ->
            if (page == 0) {
              primaryContent()
            } else {
              LiveApiInspectorPane(
                entries = inspectorEntries,
                onClearLogs = authViewModel::clearInspectorLogs,
              )
            }
          }
        }
      }
    }
  }

  if (authState.pendingDeletionPrompt) {
    CancelDeletionDialog(
      onConfirmCancelDeletion = authViewModel::cancelAccountDeletion,
      onDismiss = authViewModel::dismissPendingDeletion,
    )
  }

  authState.checkpointUrl?.let { url ->
    CheckpointWebViewDialog(
      url = url,
      onClose = authViewModel::dismissCheckpoint,
    )
  }
}

@Composable
private fun MuseAppLockOverlay(
  onUnlocked: () -> Unit,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  var authError by remember { mutableStateOf<String?>(null) }

  val triggerPrompt: () -> Unit = {
    if (activity != null) {
      authError = null
      MuseBiometricAuthenticator.authenticate(
        activity = activity,
        onSuccess = onUnlocked,
        onError = { msg -> authError = msg },
      )
    } else {
      onUnlocked()
    }
  }

  LaunchedEffect(Unit) {
    triggerPrompt()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.museColors.cardWhite,
      shadowElevation = 6.dp,
      modifier = Modifier
        .widthIn(max = 380.dp)
        .fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Image(
          painter = painterResource(R.drawable.ic_muse_avatar),
          contentDescription = stringResource(R.string.app_name),
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape),
        )
        Text(
          text = stringResource(R.string.app_lock_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = stringResource(R.string.app_lock_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        authError?.let { err ->
          Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = MuseRed,
            textAlign = TextAlign.Center,
          )
        }
        Spacer(Modifier.height(4.dp))
        Button(
          onClick = triggerPrompt,
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue, contentColor = Color.White),
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("app_lock_unlock_button"),
        ) {
          Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(Modifier.size(8.dp))
          Text(stringResource(R.string.app_lock_unlock_cta), fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}
