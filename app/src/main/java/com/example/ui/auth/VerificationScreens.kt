package com.example.ui.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.network.auth.AuthSelectableAccountJson

@Composable
fun OtpVerificationScreen(
  uiState: AuthUiState,
  onBack: () -> Unit,
  onOtpChange: (String) -> Unit,
  onRememberDeviceChange: (Boolean) -> Unit,
  onVerifyOtp: () -> Unit,
  onResendOtp: () -> Unit,
  onUsePassword: () -> Unit,
  onDismissError: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  BackHandler(onBack = onBack)
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)

      Text(stringResource(R.string.otp_heading), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      Text(
        text = "Sent to ${uiState.effectiveContactPoint}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedTextField(
        value = uiState.otpInput,
        onValueChange = onOtpChange,
        label = { Text(stringResource(R.string.otp_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onVerifyOtp() }),
        modifier = Modifier.fillMaxWidth().testTag("otp_input"),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable { onRememberDeviceChange(!uiState.rememberDevice) },
      ) {
        Checkbox(
          checked = uiState.rememberDevice,
          onCheckedChange = onRememberDeviceChange,
          modifier = Modifier.testTag("remember_device_checkbox"),
        )
        Text(stringResource(R.string.remember_device_label), style = MaterialTheme.typography.bodyMedium)
      }

      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Button(
        onClick = onVerifyOtp,
        enabled = !uiState.isLoading,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("verify_otp_button"),
      ) {
        if (uiState.isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
          Spacer(Modifier.width(8.dp))
        }
        Text(stringResource(R.string.btn_verify_otp))
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onResendOtp, enabled = !uiState.isLoading, modifier = Modifier.testTag("resend_otp_button")) {
          Text(stringResource(R.string.btn_resend_otp))
        }
        if (uiState.passwordLoginAvailable) {
          TextButton(onClick = onUsePassword, enabled = !uiState.isLoading, modifier = Modifier.testTag("switch_password_button")) {
            Text("Use Password")
          }
        }
      }
    }
  }
}

@Composable
fun PasswordVerificationScreen(
  uiState: AuthUiState,
  onBack: () -> Unit,
  onPasswordChange: (String) -> Unit,
  onSubmitPassword: () -> Unit,
  onDismissError: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  BackHandler(onBack = onBack)
  var showPassword by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)

      Text(stringResource(R.string.password_heading), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      Text(uiState.effectiveContactPoint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

      OutlinedTextField(
        value = uiState.passwordInput,
        onValueChange = onPasswordChange,
        label = { Text("Password") },
        singleLine = true,
        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
          IconButton(onClick = { showPassword = !showPassword }) {
            Icon(
              if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
              contentDescription = "Toggle password visibility",
            )
          }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmitPassword() }),
        modifier = Modifier.fillMaxWidth().testTag("password_input"),
      )

      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Button(
        onClick = onSubmitPassword,
        enabled = !uiState.isLoading,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_password_button"),
      ) {
        Text("Sign In")
      }
    }
  }
}

@Composable
fun TwoFactorScreen(
  uiState: AuthUiState,
  onBack: () -> Unit,
  onSendTwoFactorCode: (String) -> Unit,
  onCodeChange: (String) -> Unit,
  onConfirmCode: () -> Unit,
  onDismissError: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  BackHandler(onBack = onBack)
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.two_factor_heading), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.twoFactorMethods.forEach { method ->
          FilterChip(
            selected = uiState.selectedTwoFactorMethod == method,
            onClick = { onSendTwoFactorCode(method) },
            label = { Text(method) },
            modifier = Modifier.testTag("2fa_method_$method"),
          )
        }
      }

      OutlinedTextField(
        value = uiState.twoFactorCodeInput,
        onValueChange = onCodeChange,
        label = { Text("2FA Security Code") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onConfirmCode() }),
        modifier = Modifier.fillMaxWidth().testTag("2fa_code_input"),
      )

      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Button(
        onClick = onConfirmCode,
        enabled = !uiState.isLoading,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("2fa_confirm_button"),
      ) {
        Text("Verify 2FA Code")
      }
    }
  }
}

@Composable
fun AccountSelectionScreen(
  uiState: AuthUiState,
  onBack: () -> Unit,
  onSelectAccount: (AuthSelectableAccountJson) -> Unit,
  onDismissError: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  BackHandler(onBack = onBack)
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)

      Text(stringResource(R.string.account_select_heading), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      uiState.selectableAccounts.forEach { account ->
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = !uiState.isLoading) { onSelectAccount(account) }
            .testTag("select_account_${account.resolvedId}"),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (!account.profilePictureUrl.isNullOrBlank()) {
              AsyncImage(
                model = account.profilePictureUrl,
                contentDescription = account.resolvedName,
                modifier = Modifier.size(44.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
              )
            } else {
              Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Rounded.Person, contentDescription = null)
                }
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(account.resolvedName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
              val sub = account.username ?: account.email ?: account.resolvedId
              Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
  }
}

@Composable
fun RegisterCompletionScreen(
  uiState: AuthUiState,
  onBack: () -> Unit,
  onFirstNameChange: (String) -> Unit,
  onLastNameChange: (String) -> Unit,
  onDobChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onTosAcceptedChange: (Boolean) -> Unit,
  onSubmit: () -> Unit,
  onDismissError: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  BackHandler(onBack = onBack)
  var showTosDialog by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)
      Text(stringResource(R.string.register_heading), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

      OutlinedTextField(
        value = uiState.firstNameInput,
        onValueChange = onFirstNameChange,
        label = { Text(stringResource(R.string.first_name_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("first_name_input"),
      )
      OutlinedTextField(
        value = uiState.lastNameInput,
        onValueChange = onLastNameChange,
        label = { Text(stringResource(R.string.last_name_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("last_name_input"),
      )
      OutlinedTextField(
        value = uiState.dobInput,
        onValueChange = onDobChange,
        label = { Text(stringResource(R.string.dob_label)) },
        placeholder = { Text("1998-06-15") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("dob_input"),
      )
      OutlinedTextField(
        value = uiState.passwordInput,
        onValueChange = onPasswordChange,
        label = { Text("Password (optional)") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth().testTag("reg_password_input"),
      )

      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
          checked = uiState.tosAccepted,
          onCheckedChange = onTosAcceptedChange,
          modifier = Modifier.testTag("tos_checkbox"),
        )
        Text(
          text = "I accept Terms (${uiState.tosVersion})",
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f).clickable { onTosAcceptedChange(!uiState.tosAccepted) },
        )
        TextButton(onClick = { showTosDialog = true }) {
          Text("Read TOS")
        }
      }

      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Button(
        onClick = onSubmit,
        enabled = !uiState.isLoading,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("complete_signup_button"),
      ) {
        Text(stringResource(R.string.btn_complete_signup))
      }
    }
  }

  if (showTosDialog) {
    AlertDialog(
      onDismissRequest = { showTosDialog = false },
      title = { Text("Muse Terms of Service (${uiState.tosVersion})") },
      text = { Text(uiState.tosSummary) },
      confirmButton = {
        Button(onClick = {
          onTosAcceptedChange(true)
          showTosDialog = false
        }) { Text("Accept") }
      },
      dismissButton = {
        TextButton(onClick = { showTosDialog = false }) { Text("Close") }
      },
    )
  }
}

@Composable
fun CancelDeletionDialog(
  onConfirmCancelDeletion: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Account Pending Deletion") },
    text = { Text("Your Muse account is scheduled for deletion. Cancel deletion now to restore full access?") },
    confirmButton = {
      Button(onClick = onConfirmCancelDeletion, modifier = Modifier.testTag("confirm_cancel_deletion")) {
        Text("Restore Account")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CheckpointWebViewDialog(
  url: String,
  onClose: () -> Unit,
) {
  Dialog(
    onDismissRequest = onClose,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    BackHandler(onBack = onClose)
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Account Verification Checkpoint") },
          navigationIcon = {
            IconButton(onClick = onClose) {
              Icon(Icons.Rounded.Close, contentDescription = "Close checkpoint")
            }
          },
        )
      },
    ) { padding ->
      AndroidView(
        factory = { ctx ->
          WebView(ctx).apply {
            CookieManager.getInstance().setAcceptCookie(true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
            loadUrl(url)
          }
        },
        modifier = Modifier.fillMaxSize().padding(padding),
      )
    }
  }
}

@Composable
private fun AuthTopRow(
  onBack: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(onClick = onBack, modifier = Modifier.testTag("auth_back_button")) {
      Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
    }
    IconButton(onClick = onOpenInspector, modifier = Modifier.testTag("auth_inspector_button")) {
      Icon(Icons.Rounded.Http, contentDescription = stringResource(R.string.cd_open_inspector))
    }
  }
}
