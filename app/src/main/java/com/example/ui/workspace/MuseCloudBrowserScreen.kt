package com.example.ui.workspace

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.theme.MuseBlue
import com.example.ui.theme.museColors
import java.net.URI

/**
 * Full-screen Cloud Browser matching Batch 2 Pages 23-24:
 * - Dark header bar ("×", "Cloud browser" + domain, "•••")
 * - Light browser tab + address bar
 * - Interactive WebView
 * - Floating bottom pill ("Muse's using the browser" + "Take over" <-> "You're in control" + "Hand back")
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MuseCloudBrowserScreen(
  initialUrl: String,
  isUserInControl: Boolean,
  onUrlChanged: (String) -> Unit,
  onToggleControl: () -> Unit,
  onAskMuse: (String) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)
  var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
  var addressInput by remember(initialUrl) { mutableStateOf(initialUrl) }
  var pageTitle by remember { mutableStateOf("Cloud tab") }
  var menuOpen by remember { mutableStateOf(false) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current
  val host = remember(currentUrl) { runCatching { URI(currentUrl).host ?: currentUrl }.getOrDefault(currentUrl) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF111214))
      .windowInsetsPadding(WindowInsets.statusBars),
  ) {
    // Dark Header Bar (Pages 23-24)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        onClick = onClose,
        shape = CircleShape,
        color = Color(0xFF282A30),
        modifier = Modifier
          .size(40.dp)
          .testTag("cloud_browser_close"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(Icons.Rounded.Close, contentDescription = "Close cloud browser", tint = Color.White, modifier = Modifier.size(20.dp))
        }
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 12.dp),
      ) {
        Text(
          text = if (isUserInControl) "You're in control" else "Cloud browser",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        Text(
          text = if (isUserInControl) host else "Completed · $host",
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFA0A5B0),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Box {
        Surface(
          onClick = { menuOpen = true },
          shape = CircleShape,
          color = Color(0xFF282A30),
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = "Browser menu", tint = Color.White, modifier = Modifier.size(20.dp))
          }
        }
        DropdownMenu(
          expanded = menuOpen,
          onDismissRequest = { menuOpen = false },
          containerColor = MaterialTheme.museColors.cardWhite,
        ) {
          DropdownMenuItem(
            text = { Text("Ask Muse about this page") },
            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
            onClick = { menuOpen = false; onAskMuse(currentUrl) },
          )
          DropdownMenuItem(
            text = { Text("Copy URL") },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
            onClick = { menuOpen = false; clipboard.setText(AnnotatedString(currentUrl)) },
          )
          DropdownMenuItem(
            text = { Text("Open in device browser") },
            leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, contentDescription = null) },
            onClick = {
              menuOpen = false
              runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
              }
            },
          )
        }
      }
    }

    // Browser Chrome (Tab Strip + Address Bar)
    Surface(color = Color(0xFFF5F6F8), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            modifier = Modifier.weight(1f, fill = false),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = pageTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF111214),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(140.dp),
              )
              Icon(
                Icons.Rounded.Close,
                contentDescription = "Reset tab",
                tint = Color(0xFF686C75),
                modifier = Modifier.size(14.dp),
              )
            }
          }
          IconButton(
            onClick = {
              currentUrl = "https://muse.ai"
              addressInput = currentUrl
              webViewRef?.loadUrl(currentUrl)
            },
            modifier = Modifier.size(30.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "New tab", tint = Color(0xFF111214), modifier = Modifier.size(18.dp))
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color(0xFF111214), modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = { webViewRef?.goForward() }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", tint = Color(0xFF111214), modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = Color(0xFF111214), modifier = Modifier.size(18.dp))
          }

          Surface(
            shape = CircleShape,
            color = Color.White,
            modifier = Modifier
              .weight(1f)
              .border(1.dp, Color(0xFFE0E2E7), CircleShape),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFF686C75), modifier = Modifier.size(14.dp))
              BasicTextField(
                value = addressInput,
                onValueChange = { addressInput = it },
                singleLine = true,
                textStyle = TextStyle(color = Color(0xFF111214), fontSize = 13.sp),
                cursorBrush = SolidColor(MuseBlue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                  val normalized = if (addressInput.startsWith("http")) addressInput else "https://$addressInput"
                  currentUrl = normalized
                  onUrlChanged(normalized)
                  webViewRef?.loadUrl(normalized)
                }),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    }

    // Main WebView + Floating Bottom Take-Over Pill (Pages 23-24)
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .background(Color.White),
    ) {
      AndroidView(
        factory = { ctx ->
          WebView(ctx).apply {
            CookieManager.getInstance().setAcceptCookie(true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
              override fun onPageFinished(view: WebView?, url: String?) {
                if (!url.isNullOrBlank()) {
                  currentUrl = url
                  addressInput = url
                  onUrlChanged(url)
                }
                pageTitle = view?.title?.takeIf { it.isNotBlank() } ?: host
              }
            }
            loadUrl(currentUrl)
            webViewRef = this
          }
        },
        modifier = Modifier.fillMaxSize(),
      )

      Column(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (isUserInControl) {
          Surface(
            shape = CircleShape,
            color = Color(0xFF1D1F24),
            shadowElevation = 6.dp,
          ) {
            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
              IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.NearMe, contentDescription = "Pointer mode", tint = Color.White, modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { clipboard.setText(AnnotatedString(currentUrl)) }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy URL", tint = Color.White, modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = {
                  val pasted = clipboard.getText()?.text
                  if (!pasted.isNullOrBlank()) {
                    val normalized = if (pasted.startsWith("http")) pasted else "https://$pasted"
                    currentUrl = normalized
                    addressInput = normalized
                    webViewRef?.loadUrl(normalized)
                  }
                },
                modifier = Modifier.size(38.dp),
              ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste URL", tint = Color.White, modifier = Modifier.size(18.dp))
              }
            }
          }
        }

        Surface(
          shape = CircleShape,
          color = Color(0xFF1D1F24),
          shadowElevation = 6.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Image(
                painter = painterResource(R.drawable.ic_muse_avatar),
                contentDescription = "Muse",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape),
              )
              Text(
                text = if (isUserInControl) "You're in control" else "Muse's using the browser",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White,
              )
            }
            Surface(
              onClick = onToggleControl,
              shape = CircleShape,
              color = MuseBlue,
              modifier = Modifier.testTag("cloud_browser_takeover_button"),
            ) {
              Text(
                text = if (isUserInControl) "Hand back" else "Take over",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
              )
            }
          }
        }
      }
    }
  }
}
