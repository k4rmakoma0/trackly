package com.trackly.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.trackly.app.ui.TracklyApp
import com.trackly.app.ui.TracklyTab
import com.trackly.app.ui.TracklyViewModel
import com.trackly.app.util.AppLocaleHelper

class MainActivity : ComponentActivity() {

  companion object {
    const val EXTRA_OPEN_DOWNLOADS = "com.trackly.app.EXTRA_OPEN_DOWNLOADS"
  }

  private val viewModel: TracklyViewModel by viewModels()

  override fun attachBaseContext(newBase: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      val lang = AppLocaleHelper.readBootLanguage(newBase)
      super.attachBaseContext(AppLocaleHelper.localizedContext(newBase, lang))
    } else {
      super.attachBaseContext(newBase)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIncomingIntent(intent)
    setContent {
      TracklyApp(viewModel = viewModel)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingIntent(intent)
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent == null) return
    if (intent.getBooleanExtra(EXTRA_OPEN_DOWNLOADS, false)) {
      viewModel.selectTab(TracklyTab.DOWNLOADS)
      return
    }
    if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
      val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
      if (!sharedText.isNullOrBlank()) {
        viewModel.handleSharedText(sharedText)
      }
    }
  }
}
