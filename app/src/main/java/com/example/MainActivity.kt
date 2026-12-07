package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import com.example.network.hatch.VmMediaFetcher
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
import com.example.ui.theme.MuseTheme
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
      MuseTheme(
        themeMode = workspaceState.themeMode,
        chatThemeKey = workspaceState.chatThemeKey,
      ) {
        MuseRootScreen(
          authViewModel = authViewModel,
          workspaceViewModel = workspaceViewModel,
        )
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
