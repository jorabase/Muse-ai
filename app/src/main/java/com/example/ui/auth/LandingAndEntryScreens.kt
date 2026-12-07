package com.example.ui.auth

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.network.auth.AuthSavedAccountJson
import com.example.network.auth.AuthTransportMode

@Composable
fun MuseLandingScreen(
  uiState: AuthUiState,
  onGetStarted: () -> Unit,
  onGoogleSignIn: () -> Unit,
  onPasskeySignIn: () -> Unit,
  onSavedAccountClick: (AuthSavedAccountJson) -> Unit,
  onOpenInspector: () -> Unit,
) {
  val scrollState = rememberScrollState()
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainerLowest,
          )
        )
      ),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxSize()
        .verticalScroll(scrollState)
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        ) {
          Text(
            text = "MUSE • CONFIDENTIAL AI",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
        IconButton(
          onClick = onOpenInspector,
          modifier = Modifier.testTag("landing_inspector_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Http,
            contentDescription = stringResource(R.string.cd_open_inspector),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(Modifier.height(20.dp))

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
          modifier = Modifier
            .size(112.dp)
            .clip(CircleShape)
            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape),
        ) {
          Image(
            painter = painterResource(R.drawable.ic_muse_avatar),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Spacer(Modifier.height(20.dp))
        Text(
          text = stringResource(R.string.landing_title),
          style = MaterialTheme.typography.headlineLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text = stringResource(R.string.landing_subtitle),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }

      if (uiState.savedAccounts.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "SAVED ACCOUNTS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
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

      Spacer(Modifier.height(24.dp))

      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(
          message = uiState.errorMessage,
          onDismiss = {},
        )
        Spacer(Modifier.height(12.dp))
      }

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Button(
          onClick = onGetStarted,
          enabled = !uiState.isLoading,
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("landing_get_started_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          if (uiState.isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(10.dp))
          }
          Text(stringResource(R.string.btn_get_started), style = MaterialTheme.typography.titleMedium)
        }

        OutlinedButton(
          onClick = onGoogleSignIn,
          enabled = !uiState.isLoading,
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("landing_google_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.btn_continue_google))
        }

        OutlinedButton(
          onClick = onPasskeySignIn,
          enabled = !uiState.isLoading,
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("landing_passkey_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.btn_continue_passkey))
        }

        if (!uiState.statusMessage.isNullOrBlank()) {
          Text(
            text = uiState.statusMessage,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }
}

@Composable
fun ContactEntryScreen(
  uiState: AuthUiState,
  onBack: () -> Unit,
  onSetContactType: (ContactInputType) -> Unit,
  onEmailChange: (String) -> Unit,
  onPhoneChange: (String) -> Unit,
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
  var countryMenuExpanded by remember { mutableStateOf(false) }
  val scrollState = rememberScrollState()

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize()
        .verticalScroll(scrollState)
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("contact_back_button")) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
        }
        IconButton(onClick = onOpenInspector, modifier = Modifier.testTag("contact_inspector_button")) {
          Icon(Icons.Rounded.Http, contentDescription = stringResource(R.string.cd_open_inspector))
        }
      }

      Text(
        text = stringResource(R.string.auth_entry_title),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = stringResource(R.string.auth_entry_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // Transport Mode Selector (Native Hatch vs Muse Web Bridge)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AuthTransportMode.entries.forEach { mode ->
          FilterChip(
            selected = uiState.transportMode == mode,
            onClick = { onTransportModeChange(mode) },
            leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = {
              Text(
                if (mode == AuthTransportMode.NATIVE_HATCH) "Native Hatch" else "Muse Web",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            modifier = Modifier.testTag("transport_chip_${mode.id}"),
          )
        }
      }

      // Email vs Phone Segmented Selector
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = uiState.contactInputType == ContactInputType.EMAIL,
          onClick = { onSetContactType(ContactInputType.EMAIL) },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          icon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("segment_email"),
        ) {
          Text("Email")
        }
        SegmentedButton(
          selected = uiState.contactInputType == ContactInputType.PHONE,
          onClick = { onSetContactType(ContactInputType.PHONE) },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          icon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
          modifier = Modifier.testTag("segment_phone"),
        ) {
          Text("Phone")
        }
      }

      if (uiState.contactInputType == ContactInputType.EMAIL) {
        OutlinedTextField(
          value = uiState.emailInput,
          onValueChange = onEmailChange,
          label = { Text(stringResource(R.string.contact_email_label)) },
          placeholder = { Text("name@example.com") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { onSendOtp() }),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("email_input"),
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box {
            OutlinedButton(
              onClick = { countryMenuExpanded = true },
              modifier = Modifier.height(56.dp).testTag("country_code_button"),
            ) {
              Text("${uiState.countryOption.regionCode} ${uiState.countryOption.dialCode}")
              Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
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

          OutlinedTextField(
            value = uiState.phoneInput,
            onValueChange = onPhoneChange,
            label = { Text(stringResource(R.string.contact_phone_label)) },
            placeholder = { Text("5551234567") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSendOtp() }),
            modifier = Modifier
              .weight(1f)
              .testTag("phone_input"),
          )
        }
      }

      if (!uiState.errorMessage.isNullOrBlank()) {
        InlineAuthErrorCard(message = uiState.errorMessage, onDismiss = onDismissError)
      }

      Button(
        onClick = onSendOtp,
        enabled = !uiState.isLoading,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("send_otp_button"),
      ) {
        if (uiState.isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
          Spacer(Modifier.width(8.dp))
        }
        Text(stringResource(R.string.btn_send_otp))
      }

      if (uiState.transportMode == AuthTransportMode.NATIVE_HATCH) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onOpenPassword,
            enabled = !uiState.isLoading,
            modifier = Modifier.weight(1f).testTag("use_password_button"),
          ) {
            Text("Password")
          }
          OutlinedButton(
            onClick = onPasskeySignIn,
            enabled = !uiState.isLoading,
            modifier = Modifier.weight(1f).testTag("use_passkey_button"),
          ) {
            Text("Passkey")
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        OutlinedButton(
          onClick = onGoogleSignIn,
          enabled = !uiState.isLoading,
          modifier = Modifier.fillMaxWidth().testTag("entry_google_button"),
        ) {
          Text(stringResource(R.string.btn_continue_google))
        }
      }
    }
  }
}

@Composable
private fun SavedAccountRow(
  account: AuthSavedAccountJson,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(enabled = enabled, onClick = onClick)
      .testTag("saved_account_${account.accountId ?: "unknown"}"),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (!account.profilePictureUrl.isNullOrBlank()) {
        AsyncImage(
          model = account.profilePictureUrl,
          contentDescription = account.displayName ?: "Account avatar",
          modifier = Modifier.size(40.dp).clip(CircleShape),
          contentScale = ContentScale.Crop,
        )
      } else {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) {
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
    }
  }
}

@Composable
fun InlineAuthErrorCard(
  message: String,
  onDismiss: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(16.dp))
      }
    }
  }
}
