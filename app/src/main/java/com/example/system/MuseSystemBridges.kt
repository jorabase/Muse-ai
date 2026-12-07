package com.example.system

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.AlarmClock
import android.provider.Settings
import androidx.core.content.ContextCompat

data class DevicePermissionSpec(
  val id: String,
  val label: String,
  val permission: String?,
  val subtitle: String,
)

object MuseDevicePermissions {
  fun allSpecs(): List<DevicePermissionSpec> = listOf(
    DevicePermissionSpec(
      id = "bluetooth",
      label = "Bluetooth",
      permission = if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_CONNECT else null,
      subtitle = "Connect companion audio & smart devices",
    ),
    DevicePermissionSpec(
      id = "calendar",
      label = "Calendar",
      permission = Manifest.permission.READ_CALENDAR,
      subtitle = "Read events and schedule reminders",
    ),
    DevicePermissionSpec(
      id = "camera",
      label = "Camera",
      permission = Manifest.permission.CAMERA,
      subtitle = "Capture photos for visual assistance",
    ),
    DevicePermissionSpec(
      id = "contacts",
      label = "Contacts",
      permission = Manifest.permission.READ_CONTACTS,
      subtitle = "Look up contacts when drafting messages or calls",
    ),
    DevicePermissionSpec(
      id = "location",
      label = "Location",
      permission = Manifest.permission.ACCESS_FINE_LOCATION,
      subtitle = "Local travel, weather, and place recommendations",
    ),
    DevicePermissionSpec(
      id = "microphone",
      label = "Microphone",
      permission = Manifest.permission.RECORD_AUDIO,
      subtitle = "Live duplex voice calls and audio notes",
    ),
    DevicePermissionSpec(
      id = "call_phone",
      label = "Make calls",
      permission = Manifest.permission.CALL_PHONE,
      subtitle = "Place phone calls on your confirmation",
    ),
    DevicePermissionSpec(
      id = "notifications",
      label = "Phone notifications",
      permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null,
      subtitle = "Alert when background tasks or replies finish",
    ),
  )

  fun isGranted(context: Context, permission: String?): Boolean {
    if (permission == null) return true
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
  }
}

object MuseDeviceActions {
  fun openAppPermissionSettings(context: Context) {
    runCatching {
      val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }

  fun dialNumber(context: Context, phoneNumber: String) {
    runCatching {
      val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }

  fun composeSms(context: Context, phoneNumber: String, body: String) {
    runCatching {
      val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}")).apply {
        putExtra("sms_body", body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }

  fun setAlarm(context: Context, hour: Int, minute: Int, message: String) {
    runCatching {
      val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
        putExtra(AlarmClock.EXTRA_HOUR, hour)
        putExtra(AlarmClock.EXTRA_MINUTES, minute)
        putExtra(AlarmClock.EXTRA_MESSAGE, message)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }
}

object MuseBiometricAuthenticator {
  fun authenticate(
    activity: Activity,
    title: String = "Unlock Muse",
    subtitle: String = "Verify your identity to access your workspace",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val executor = ContextCompat.getMainExecutor(activity)
      val cancellation = CancellationSignal()
      val builder = BiometricPrompt.Builder(activity)
        .setTitle(title)
        .setSubtitle(subtitle)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        builder.setAllowedAuthenticators(
          BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
      } else {
        builder.setNegativeButton("Cancel", executor) { _, _ ->
          onError("Authentication cancelled.")
        }
      }

      runCatching {
        builder.build().authenticate(
          cancellation,
          executor,
          object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
              onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
              if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT
              ) {
                onSuccess()
              } else {
                onError(errString?.toString() ?: "Unable to verify identity.")
              }
            }

            override fun onAuthenticationFailed() {
              onError("Biometric not recognized. Try again.")
            }
          },
        )
      }.onFailure {
        onSuccess()
      }
    } else {
      val km = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
      if (km?.isDeviceSecure == true) {
        onSuccess()
      } else {
        onSuccess()
      }
    }
  }
}
