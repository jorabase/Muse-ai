package com.example.ui.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.network.auth.AuthSelectableAccountJson
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseDisabledBlue
import com.example.ui.theme.museColors
import java.util.Calendar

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
  val digitsOnly = uiState.otpInput.filter { it.isDigit() }.take(6)
  val isConfirmEnabled = digitsOnly.length >= 6 && !uiState.isLoading

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)

      Spacer(Modifier.height(16.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        MuseBrandMarkM(size = 42.dp)
      }
      Spacer(Modifier.height(20.dp))

      Text(
        text = stringResource(R.string.otp_heading),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(Modifier.height(8.dp))

      Text(
        text = "Enter the 6-digit code we sent to ${uiState.effectiveContactPoint}. Check your spam folder if you don't see it.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = stringResource(R.string.btn_resend_otp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
          .clickable(enabled = !uiState.isLoading, onClick = onResendOtp)
          .padding(vertical = 4.dp)
          .testTag("resend_otp_button"),
      )

      Spacer(Modifier.height(24.dp))

      // 6 separate digit boxes matching Page 03
      SixDigitOtpField(
        code = digitsOnly,
        onCodeChange = { onOtpChange(it) },
        onDone = { if (isConfirmEnabled) onVerifyOtp() },
        modifier = Modifier.testTag("otp_input"),
      )

      Spacer(Modifier.height(20.dp))

      // Circular Remember this device row matching Page 03
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable { onRememberDeviceChange(!uiState.rememberDevice) }
          .padding(vertical = 6.dp)
          .testTag("remember_device_checkbox"),
      ) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (uiState.rememberDevice) MuseBlue else Color.Transparent)
            .border(
              width = 1.5.dp,
              color = if (uiState.rememberDevice) MuseBlue else MaterialTheme.colorScheme.outline,
              shape = CircleShape,
            ),
          contentAlignment = Alignment.Center,
        ) {
          if (uiState.rememberDevice) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        Text(
          text = stringResource(R.string.remember_device_label),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      if (!uiState.errorMessage.isNullOrBlank()) {
        Spacer(Modifier.height(14.dp))
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Spacer(Modifier.height(24.dp))

      Button(
        onClick = onVerifyOtp,
        enabled = isConfirmEnabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
          containerColor = MuseBlue,
          contentColor = Color.White,
          disabledContainerColor = MuseDisabledBlue,
          disabledContentColor = Color.White,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("verify_otp_button"),
      ) {
        if (uiState.isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
          Spacer(Modifier.width(8.dp))
        }
        Text(stringResource(R.string.btn_verify_otp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }

      if (uiState.passwordLoginAvailable) {
        Spacer(Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          TextButton(
            onClick = onUsePassword,
            enabled = !uiState.isLoading,
            modifier = Modifier.testTag("switch_password_button"),
          ) {
            Text("Use password instead", color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

@Composable
private fun SixDigitOtpField(
  code: String,
  onCodeChange: (String) -> Unit,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cursorTransition = rememberInfiniteTransition(label = "otp_cursor")
  val cursorAlpha by cursorTransition.animateFloat(
    initialValue = 1f,
    targetValue = 0.15f,
    animationSpec = infiniteRepeatable(animation = tween(550), repeatMode = RepeatMode.Reverse),
    label = "otp_cursor_alpha",
  )

  Box(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      for (index in 0 until 6) {
        val char = code.getOrNull(index)
        val isFocusedBox = index == code.length.coerceAtMost(5) && code.length < 6
        val borderColor = if (isFocusedBox || char != null) MuseBlue else MaterialTheme.colorScheme.outlineVariant
        val borderWidth = if (isFocusedBox) 2.dp else 1.dp

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.museColors.cardWhite,
          modifier = Modifier
            .weight(1f)
            .height(56.dp)
            .border(borderWidth, borderColor, RoundedCornerShape(14.dp)),
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (char != null) {
              Text(
                text = char.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            } else if (isFocusedBox) {
              Box(
                modifier = Modifier
                  .width(2.dp)
                  .height(24.dp)
                  .alpha(cursorAlpha)
                  .background(MuseBlue),
              )
            }
          }
        }
      }
    }

    BasicTextField(
      value = code,
      onValueChange = { incoming ->
        onCodeChange(incoming.filter { it.isDigit() }.take(6))
      },
      singleLine = true,
      cursorBrush = SolidColor(Color.Transparent),
      textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { onDone() }),
      modifier = Modifier
        .matchParentSize()
        .alpha(0.01f),
    )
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
  var showForgotDialog by remember { mutableStateOf(false) }
  val isEnabled = uiState.passwordInput.isNotEmpty() && !uiState.isLoading

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)
      Spacer(Modifier.height(16.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        MuseBrandMarkM(size = 42.dp)
      }
      Spacer(Modifier.height(20.dp))

      Text(
        text = stringResource(R.string.password_heading),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      if (uiState.effectiveContactPoint.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(
          text = uiState.effectiveContactPoint,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(Modifier.height(24.dp))

      OutlinedTextField(
        value = uiState.passwordInput,
        onValueChange = onPasswordChange,
        placeholder = { Text("Password") },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.museColors.cardWhite,
          unfocusedContainerColor = MaterialTheme.museColors.cardWhite,
          focusedBorderColor = MuseBlue,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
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
        keyboardActions = KeyboardActions(onDone = { if (isEnabled) onSubmitPassword() }),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("password_input"),
      )

      Spacer(Modifier.height(8.dp))
      Text(
        text = "Forgot password?",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
          .clickable { showForgotDialog = true }
          .padding(vertical = 4.dp),
      )

      if (!uiState.errorMessage.isNullOrBlank()) {
        Spacer(Modifier.height(12.dp))
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Spacer(Modifier.height(24.dp))

      Button(
        onClick = onSubmitPassword,
        enabled = isEnabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
          containerColor = MuseBlue,
          contentColor = Color.White,
          disabledContainerColor = MuseDisabledBlue,
          disabledContentColor = Color.White,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("confirm_password_button"),
      ) {
        if (uiState.isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
          Spacer(Modifier.width(8.dp))
        }
        Text("Confirm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
    }
  }

  if (showForgotDialog) {
    AlertDialog(
      onDismissRequest = { showForgotDialog = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Reset password", fontWeight = FontWeight.Bold) },
      text = { Text("Return to the previous screen to sign in with a one-time verification code sent to your email or mobile number.") },
      confirmButton = {
        TextButton(onClick = {
          showForgotDialog = false
          onBack()
        }) { Text("Use OTP code") }
      },
      dismissButton = {
        TextButton(onClick = { showForgotDialog = false }) { Text("Close") }
      },
    )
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
  val digitsOnly = uiState.twoFactorCodeInput.filter { it.isDigit() }.take(6)
  val isEnabled = digitsOnly.length >= 6 && !uiState.isLoading

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)
      Spacer(Modifier.height(16.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        MuseBrandMarkM(size = 42.dp)
      }
      Spacer(Modifier.height(20.dp))

      Text(
        text = stringResource(R.string.two_factor_heading),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = "Choose a verification method and enter your 6-digit security code.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(Modifier.height(14.dp))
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

      Spacer(Modifier.height(18.dp))
      SixDigitOtpField(
        code = digitsOnly,
        onCodeChange = onCodeChange,
        onDone = { if (isEnabled) onConfirmCode() },
        modifier = Modifier.testTag("2fa_code_input"),
      )

      if (!uiState.errorMessage.isNullOrBlank()) {
        Spacer(Modifier.height(14.dp))
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Spacer(Modifier.height(24.dp))
      Button(
        onClick = onConfirmCode,
        enabled = isEnabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
          containerColor = MuseBlue,
          contentColor = Color.White,
          disabledContainerColor = MuseDisabledBlue,
          disabledContentColor = Color.White,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("2fa_confirm_button"),
      ) {
        Text("Confirm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }

      Spacer(Modifier.height(20.dp))
      Surface(
        onClick = { onSendTwoFactorCode("SECURITY_KEY") },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
          Column(modifier = Modifier.weight(1f)) {
            Text("Use a security key", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
              text = if (uiState.securityKeyChallenge.isNullOrBlank()) "Hardware USB or NFC passkey" else "Security key challenge ready",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)
      Spacer(Modifier.height(8.dp))

      Text(
        text = stringResource(R.string.account_select_heading),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          uiState.selectableAccounts.forEachIndexed { idx, account ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !uiState.isLoading) { onSelectAccount(account) }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("select_account_${account.resolvedId}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (!account.profilePictureUrl.isNullOrBlank()) {
                AsyncImage(
                  model = account.profilePictureUrl,
                  contentDescription = account.resolvedName,
                  modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape),
                  contentScale = ContentScale.Crop,
                )
              } else {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                  }
                }
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(account.resolvedName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val sub = account.username ?: account.email ?: account.resolvedId
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (idx < uiState.selectableAccounts.lastIndex) {
              HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = MaterialTheme.museColors.softDivider)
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
  var showWhyBirthdayDialog by remember { mutableStateOf(false) }
  var showDatePickerDialog by remember { mutableStateOf(false) }

  val isFormReady = uiState.firstNameInput.isNotBlank() &&
    uiState.lastNameInput.isNotBlank() &&
    Regex("""\d{4}-\d{2}-\d{2}""").matches(uiState.dobInput.trim()) &&
    uiState.tosAccepted &&
    !uiState.isLoading

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
      AuthTopRow(onBack = onBack, onOpenInspector = onOpenInspector)

      Spacer(Modifier.height(16.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        MuseBrandMarkM(size = 42.dp)
      }
      Spacer(Modifier.height(20.dp))

      Text(
        text = stringResource(R.string.register_heading),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(Modifier.height(6.dp))

      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
            append("This information won't be public. ")
          }
          withStyle(SpanStyle(color = MuseBlue, fontWeight = FontWeight.Medium)) {
            append("Why do I need to provide my birthday?")
          }
        },
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.clickable { showWhyBirthdayDialog = true },
      )

      Spacer(Modifier.height(22.dp))

      Text(
        text = "Name",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
      )

      // Side-by-side First name / Last name pill fields (Pages 04-05)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = uiState.firstNameInput,
          onValueChange = onFirstNameChange,
          placeholder = { Text(stringResource(R.string.first_name_label)) },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.museColors.cardWhite,
            unfocusedContainerColor = MaterialTheme.museColors.cardWhite,
            focusedBorderColor = MuseBlue,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("first_name_input"),
        )
        OutlinedTextField(
          value = uiState.lastNameInput,
          onValueChange = onLastNameChange,
          placeholder = { Text(stringResource(R.string.last_name_label)) },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.museColors.cardWhite,
            unfocusedContainerColor = MaterialTheme.museColors.cardWhite,
            focusedBorderColor = MuseBlue,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("last_name_input"),
        )
      }

      Spacer(Modifier.height(16.dp))

      Text(
        text = stringResource(R.string.dob_label),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
      )

      // Wide pill Birthday selector opening 3-column picker (Page 04-05)
      val formattedDob = formatDobForDisplay(uiState.dobInput)
      Surface(
        onClick = { showDatePickerDialog = true },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier
          .fillMaxWidth()
          .border(
            width = if (showDatePickerDialog || formattedDob.isNotBlank()) 1.5.dp else 1.dp,
            color = if (showDatePickerDialog || formattedDob.isNotBlank()) MuseBlue else MaterialTheme.colorScheme.outlineVariant,
            shape = RoundedCornerShape(18.dp),
          )
          .testTag("dob_input"),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
          Text(
            text = formattedDob.ifBlank { "Birthday" },
            style = MaterialTheme.typography.bodyLarge,
            color = if (formattedDob.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      OutlinedTextField(
        value = uiState.passwordInput,
        onValueChange = onPasswordChange,
        placeholder = { Text("Password (optional)") },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.museColors.cardWhite,
          unfocusedContainerColor = MaterialTheme.museColors.cardWhite,
          focusedBorderColor = MuseBlue,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("reg_password_input"),
      )

      Spacer(Modifier.height(16.dp))

      // Consent text with terms & policies links matching Page 05
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (uiState.tosAccepted) MuseBlue else Color.Transparent)
            .border(1.5.dp, if (uiState.tosAccepted) MuseBlue else MaterialTheme.colorScheme.outline, CircleShape)
            .clickable { onTosAcceptedChange(!uiState.tosAccepted) }
            .testTag("tos_checkbox"),
          contentAlignment = Alignment.Center,
        ) {
          if (uiState.tosAccepted) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
          }
        }
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
              append("By tapping Confirm, you create a Meta account and agree to our ")
            }
            withStyle(SpanStyle(color = MuseBlue, fontWeight = FontWeight.Medium)) {
              append("terms")
            }
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
              append(" and ")
            }
            withStyle(SpanStyle(color = MuseBlue, fontWeight = FontWeight.Medium)) {
              append("policies.")
            }
          },
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier
            .weight(1f)
            .clickable { showTosDialog = true },
        )
      }

      if (!uiState.errorMessage.isNullOrBlank()) {
        Spacer(Modifier.height(14.dp))
        InlineAuthErrorCard(uiState.errorMessage, onDismissError)
      }

      Spacer(Modifier.height(22.dp))

      Button(
        onClick = onSubmit,
        enabled = isFormReady,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
          containerColor = MuseBlue,
          contentColor = Color.White,
          disabledContainerColor = MuseDisabledBlue,
          disabledContentColor = Color.White,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("complete_signup_button"),
      ) {
        if (uiState.isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
          Spacer(Modifier.width(8.dp))
        }
        Text(stringResource(R.string.btn_complete_signup), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
    }
  }

  if (showDatePickerDialog) {
    ThreeColumnBirthdayPickerDialog(
      initialDob = uiState.dobInput,
      onDismiss = { showDatePickerDialog = false },
      onConfirm = { isoDate ->
        onDobChange(isoDate)
        showDatePickerDialog = false
      },
    )
  }

  if (showWhyBirthdayDialog) {
    AlertDialog(
      onDismissRequest = { showWhyBirthdayDialog = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Why we ask for your birthday", fontWeight = FontWeight.Bold) },
      text = {
        Text("Your birthday helps ensure age-appropriate AI features and keeps your Meta account secure. It is not shared publicly.")
      },
      confirmButton = {
        TextButton(onClick = { showWhyBirthdayDialog = false }) { Text("Got it") }
      },
    )
  }

  if (showTosDialog) {
    AlertDialog(
      onDismissRequest = { showTosDialog = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("Muse Terms & Policies (${uiState.tosVersion})", fontWeight = FontWeight.Bold) },
      text = { Text(uiState.tosSummary) },
      confirmButton = {
        Button(
          onClick = {
            onTosAcceptedChange(true)
            showTosDialog = false
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
        ) { Text("Accept") }
      },
      dismissButton = {
        TextButton(onClick = { showTosDialog = false }) { Text("Close") }
      },
    )
  }
}

@Composable
private fun ThreeColumnBirthdayPickerDialog(
  initialDob: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
  val currentYear = Calendar.getInstance().get(Calendar.YEAR)
  val years = (1925..(currentYear - 13)).toList()

  val parsedParts = initialDob.split("-")
  val initYear = parsedParts.getOrNull(0)?.toIntOrNull()?.coerceIn(years.first(), years.last()) ?: 2000
  val initMonth = (parsedParts.getOrNull(1)?.toIntOrNull()?.minus(1))?.coerceIn(0, 11) ?: 0
  val initDay = parsedParts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 31) ?: 15

  var selectedMonthIdx by remember { mutableIntStateOf(initMonth) }
  var selectedDay by remember { mutableIntStateOf(initDay) }
  var selectedYear by remember { mutableIntStateOf(initYear) }

  val maxDays = remember(selectedMonthIdx, selectedYear) {
    val cal = Calendar.getInstance()
    cal.set(Calendar.YEAR, selectedYear)
    cal.set(Calendar.MONTH, selectedMonthIdx)
    cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  }
  val clampedDay = selectedDay.coerceIn(1, maxDays)

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.museColors.cardWhite,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(20.dp)) {
        Text(
          text = "Select birthday",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(14.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WheelPickerColumn(
            items = months,
            selectedIndex = selectedMonthIdx,
            onSelectIndex = { selectedMonthIdx = it },
            modifier = Modifier.weight(1f),
          )
          val daysList = (1..maxDays).map { it.toString() }
          WheelPickerColumn(
            items = daysList,
            selectedIndex = (clampedDay - 1).coerceIn(0, daysList.lastIndex),
            onSelectIndex = { selectedDay = it + 1 },
            modifier = Modifier.weight(0.8f),
          )
          val yearsList = years.map { it.toString() }
          WheelPickerColumn(
            items = yearsList,
            selectedIndex = years.indexOf(selectedYear).coerceAtLeast(0),
            onSelectIndex = { selectedYear = years[it] },
            modifier = Modifier.weight(1f),
          )
        }

        Spacer(Modifier.height(18.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
          Surface(
            onClick = onDismiss,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = "Cancel",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
          }
          Surface(
            onClick = {
              val mStr = (selectedMonthIdx + 1).toString().padStart(2, '0')
              val dStr = clampedDay.toString().padStart(2, '0')
              onConfirm("$selectedYear-$mStr-$dStr")
            },
            shape = CircleShape,
            color = MuseBlue.copy(alpha = 0.14f),
          ) {
            Text(
              text = "Done",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MuseBlue,
              modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WheelPickerColumn(
  items: List<String>,
  selectedIndex: Int,
  onSelectIndex: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedIndex - 1).coerceAtLeast(0))

  LaunchedEffect(selectedIndex) {
    listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
  }

  Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxSize(),
    ) {
      items(items.size) { index ->
        val isSelected = index == selectedIndex
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent)
            .clickable { onSelectIndex(index) },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = items[index],
            style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

private fun formatDobForDisplay(dobIso: String): String {
  val parts = dobIso.trim().split("-")
  if (parts.size != 3) return ""
  val year = parts[0].toIntOrNull() ?: return ""
  val month = parts[1].toIntOrNull() ?: return ""
  val day = parts[2].toIntOrNull() ?: return ""
  val monthNames = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
  )
  val mName = monthNames.getOrNull(month - 1) ?: return dobIso
  return "$mName $day, $year"
}

@Composable
fun CancelDeletionDialog(
  onConfirmCancelDeletion: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.museColors.cardWhite,
    title = { Text("Account Pending Deletion", fontWeight = FontWeight.Bold) },
    text = { Text("Your Muse account is scheduled for deletion. Cancel deletion now to restore full access?") },
    confirmButton = {
      Button(
        onClick = onConfirmCancelDeletion,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = MuseBlue),
        modifier = Modifier.testTag("confirm_cancel_deletion"),
      ) {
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
          title = { Text("Account Verification") },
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
        modifier = Modifier
          .fillMaxSize()
          .padding(padding),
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
    MuseTopCircleButton(
      onClick = onBack,
      contentDescription = stringResource(R.string.cd_back),
      modifier = Modifier.testTag("auth_back_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = stringResource(R.string.cd_back),
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp),
      )
    }
    MuseTopCircleButton(
      onClick = onOpenInspector,
      contentDescription = stringResource(R.string.cd_open_inspector),
      modifier = Modifier.testTag("auth_inspector_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Http,
        contentDescription = stringResource(R.string.cd_open_inspector),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}
