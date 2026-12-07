package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.network.auth.AuthSavedAccountJson
import com.example.network.auth.AuthTransportMode
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.MuseDisabledBlue
import com.example.ui.theme.museColors

@Composable
fun MuseBrandMarkM(
  modifier: Modifier = Modifier,
  size: Dp = 44.dp,
) {
  val brandBlue = MaterialTheme.colorScheme.primary
  Box(
    modifier = modifier.size(size),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = this.size.width
      val h = this.size.height
      val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
      val path = Path().apply {
        moveTo(w * 0.16f, h * 0.80f)
        lineTo(w * 0.16f, h * 0.25f)
        lineTo(w * 0.50f, h * 0.62f)
        lineTo(w * 0.84f, h * 0.25f)
        lineTo(w * 0.84f, h * 0.80f)
      }
      drawPath(path = path, color = brandBlue, style = stroke)
      drawCircle(
        color = brandBlue,
        radius = w * 0.06f,
        center = Offset(w * 0.50f, h * 0.82f),
      )
    }
  }
}

@Composable
fun MuseTopCircleButton(
  onClick: () -> Unit,
  contentDescription: String,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = MaterialTheme.museColors.cardWhite,
    shadowElevation = 2.dp,
    modifier = modifier.size(44.dp),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
      content()
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MuseLandingScreen(
  uiState: AuthUiState,
  onSmartContactChange: (String) -> Unit,
  onCountrySelected: (CountryOption) -> Unit,
  onTransportModeChange: (AuthTransportMode) -> Unit,
  onContinue: () -> Unit,
  onOpenPassword: () -> Unit,
  onGoogleSignIn: () -> Unit,
  onPasskeySignIn: () -> Unit,
  onSavedAccountClick: (AuthSavedAccountJson) -> Unit,
  onDismissError: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  var showAuthSettingsSheet by remember { mutableStateOf(false) }
  var showSmsLearnMore by remember { mutableStateOf(false) }
  var countryMenuExpanded by remember { mutableStateOf(false) }
  var fieldFocused by remember { mutableStateOf(false) }

  val contactValue = uiState.smartContactInput
  val isContinueEnabled = contactValue.isNotBlank() && !uiState.isLoading
  val scrollState = rememberScrollState()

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
        .verticalScroll(scrollState)
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top right Gear button matching Page 01-02
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        MuseTopCircleButton(
          onClick = { showAuthSettingsSheet = true },
          contentDescription = stringResource(R.string.cd_auth_settings),
          modifier = Modifier.testTag("landing_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.cd_auth_settings),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Spacer(Modifier.height(28.dp))

      // Centered Blue M Logo + Title ("Welcome to Muse")
      MuseBrandMarkM(size = 44.dp)
      Spacer(Modifier.height(16.dp))
      Text(
        text = stringResource(R.string.landing_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(32.dp))

      // Unified single pill field: "Mobile number or email" (Page 01 & 02)
      val borderColor = if (fieldFocused || contactValue.isNotEmpty()) {
        MaterialTheme.colorScheme.primary
      } else {
        MaterialTheme.colorScheme.outlineVariant
      }
      val borderWidth = if (fieldFocused || contactValue.isNotEmpty()) 1.5.dp else 1.dp

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.museColors.cardWhite,
        modifier = Modifier
          .fillMaxWidth()
          .border(borderWidth, borderColor, RoundedCornerShape(18.dp)),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (uiState.isLikelyPhoneInput) {
            Box {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                  .clickable { countryMenuExpanded = true }
                  .testTag("landing_country_code_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "${uiState.countryOption.regionCode} ${uiState.countryOption.dialCode}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = "Select country",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              DropdownMenu(
                expanded = countryMenuExpanded,
                onDismissRequest = { countryMenuExpanded = false },
              ) {
                AuthUiState.SUPPORTED_COUNTRIES.forEach { option ->
                  DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                      onCountrySelected(option)
                      countryMenuExpanded = false
                    },
                  )
                }
              }
            }
          }

          Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (contactValue.isEmpty()) {
              Text(
                text = stringResource(R.string.contact_input_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            BasicTextField(
              value = contactValue,
              onValueChange = onSmartContactChange,
              singleLine = true,
              textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
              ),
              cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
              ),
              keyboardActions = KeyboardActions(onDone = {
                if (isContinueEnabled) onContinue()
              }),
              modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { fieldFocused = it.isFocused }
                .testTag("landing_contact_input"),
            )
          }

          if (contactValue.isNotEmpty()) {
            Surface(
              onClick = { onSmartContactChange("") },
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier
                .size(26.dp)
                .testTag("landing_clear_contact_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Clear",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(15.dp),
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(14.dp))

      // SMS notifications helper + Learn more link (Page 01-02)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp),
      ) {
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
              append(stringResource(R.string.sms_notification_note))
              append(" ")
            }
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)) {
              append(stringResource(R.string.learn_more))
            }
          },
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.clickable { showSmsLearnMore = true },
        )
      }

      if (!uiState.errorMessage.isNullOrBlank()) {
        Spacer(Modifier.height(14.dp))
        InlineAuthErrorCard(message = uiState.errorMessage, onDismiss = onDismissError)
      }

      Spacer(Modifier.height(22.dp))

      // Full-pill "Continue" CTA (#A8CAF7 disabled, #0064E0 active)
      Button(
        onClick = onContinue,
        enabled = isContinueEnabled,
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
          .testTag("landing_get_started_button"),
      ) {
        if (uiState.isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = Color.White,
          )
          Spacer(Modifier.width(10.dp))
        }
        Text(
          text = stringResource(R.string.btn_continue),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      }

      // Saved accounts returned by /hatch/auth/saved_accounts
      if (uiState.savedAccounts.isNotEmpty()) {
        Spacer(Modifier.height(24.dp))
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Saved accounts",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
          uiState.savedAccounts.forEach { acc ->
            SavedAccountRow(
              account = acc,
              enabled = !uiState.isLoading,
              onClick = { onSavedAccountClick(acc) },
            )
          }
        }
      }

      Spacer(Modifier.weight(1f, fill = true))
      Spacer(Modifier.height(24.dp))

      // Secondary authentic sign-in options subtly presented at bottom
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        OutlinedButton(
          onClick = onGoogleSignIn,
          enabled = !uiState.isLoading,
          shape = CircleShape,
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.museColors.cardWhite,
            contentColor = MaterialTheme.colorScheme.onSurface,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("landing_google_button"),
        ) {
          Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.btn_continue_google), fontWeight = FontWeight.Medium)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onPasskeySignIn,
            enabled = !uiState.isLoading,
            shape = CircleShape,
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = MaterialTheme.museColors.cardWhite,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier
              .weight(1f)
              .height(46.dp)
              .testTag("landing_passkey_button"),
          ) {
            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Passkey", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }

          OutlinedButton(
            onClick = onOpenPassword,
            enabled = !uiState.isLoading,
            shape = CircleShape,
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = MaterialTheme.museColors.cardWhite,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier
              .weight(1f)
              .height(46.dp)
              .testTag("use_password_button"),
          ) {
            Text("Password", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        if (!uiState.statusMessage.isNullOrBlank()) {
          Text(
            text = uiState.statusMessage,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }
    }
  }

  if (showAuthSettingsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showAuthSettingsSheet = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Connection & Auth Options",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Choose how Muse authenticates with Hatch & Meta endpoints.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AuthTransportMode.entries.forEach { mode ->
          val selected = uiState.transportMode == mode
          Surface(
            onClick = {
              onTransportModeChange(mode)
              showAuthSettingsSheet = false
            },
            shape = RoundedCornerShape(16.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("transport_chip_${mode.id}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (mode == AuthTransportMode.NATIVE_HATCH) "Native Hatch API" else "Muse Web Bridge",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = if (mode == AuthTransportMode.NATIVE_HATCH) "Direct /hatch/auth/* protocol" else "Web CSRF & browser session",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
              }
            }
          }
        }

        HorizontalDivider()

        Surface(
          onClick = {
            showAuthSettingsSheet = false
            onOpenInspector()
          },
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("landing_inspector_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Rounded.Http, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Column(modifier = Modifier.weight(1f)) {
              Text("Live API Inspector", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text("Inspect live Hatch & Muse HTTP requests", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }

  if (showSmsLearnMore) {
    AlertDialog(
      onDismissRequest = { showSmsLearnMore = false },
      containerColor = MaterialTheme.museColors.cardWhite,
      title = { Text("SMS Notifications", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "When you enter a mobile number, Muse sends one-time verification codes and security alerts via SMS. Standard carrier message rates may apply.",
        )
      },
      confirmButton = {
        TextButton(onClick = { showSmsLearnMore = false }) { Text("OK") }
      },
    )
  }
}

@Composable
fun ContactEntryScreen(
  uiState: AuthUiState,
  onBack: () -> Unit,
  onSmartContactChange: (String) -> Unit,
  onCountrySelected: (CountryOption) -> Unit,
  onTransportModeChange: (AuthTransportMode) -> Unit,
  onSendOtp: () -> Unit,
  onOpenPassword: () -> Unit,
  onGoogleSignIn: () -> Unit,
  onPasskeySignIn: () -> Unit,
  onDismissError: () -> Unit,
  onOpenInspector: () -> Unit,
) {
  BackHandler(onBack = onBack)
  MuseLandingScreen(
    uiState = uiState,
    onSmartContactChange = onSmartContactChange,
    onCountrySelected = onCountrySelected,
    onTransportModeChange = onTransportModeChange,
    onContinue = onSendOtp,
    onOpenPassword = onOpenPassword,
    onGoogleSignIn = onGoogleSignIn,
    onPasskeySignIn = onPasskeySignIn,
    onSavedAccountClick = {},
    onDismissError = onDismissError,
    onOpenInspector = onOpenInspector,
  )
}

@Composable
private fun SavedAccountRow(
  account: AuthSavedAccountJson,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.museColors.cardWhite,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("saved_account_${account.accountId ?: "unknown"}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (!account.profilePictureUrl.isNullOrBlank()) {
        AsyncImage(
          model = account.profilePictureUrl,
          contentDescription = account.displayName ?: "Account avatar",
          modifier = Modifier
            .size(42.dp)
            .clip(CircleShape),
          contentScale = ContentScale.Crop,
        )
      } else {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
          }
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = account.displayName ?: account.contactPoint ?: "Saved Muse Account",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        if (!account.contactPoint.isNullOrBlank()) {
          Text(
            text = account.contactPoint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun InlineAuthErrorCard(
  message: String,
  onDismiss: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.errorContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
        Icon(
          Icons.Rounded.Close,
          contentDescription = "Dismiss error",
          tint = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}
