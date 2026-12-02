package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.crypto.E2eeCryptoManager
import com.example.data.model.DarkModePreset
import com.example.data.preferences.LocalAppearancePrefs
import com.example.data.preferences.ThemePreferencesStore
import com.example.data.repository.VesperRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.main.VesperMainShell
import com.example.ui.main.VesperViewModel
import com.example.ui.theme.VesperTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      VesperAppRoot()
    }
  }
}

@Composable
fun VesperAppRoot() {
  val context = LocalContext.current
  val view = LocalView.current
  val prefsStore = remember(context) { ThemePreferencesStore(context.applicationContext) }
  val appearance by prefsStore.preferences.collectAsStateWithLifecycle(
    initialValue = LocalAppearancePrefs()
  )

  val isLightTheme = appearance.darkModePreset == DarkModePreset.LIGHT
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = isLightTheme
        controller.isAppearanceLightNavigationBars = isLightTheme
      }
    }
  }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  VesperTheme(
    darkModePreset = appearance.darkModePreset,
    accentPreset = appearance.accentPreset,
  ) {
    val user = currentUser
    if (user == null) {
      AuthScreen(
        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
      )
    } else {
      val uid = user.uid
      key(uid) {
        val mainViewModel: VesperViewModel = viewModel(
          key = uid,
          factory = viewModelFactory {
            initializer {
              val app = checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
              val databaseId = app.getString(R.string.firestore_database_id)
              val db = FirebaseFirestore.getInstance(databaseId)
              val repo = VesperRepository(
                db = db,
                crypto = E2eeCryptoManager(app),
              )
              VesperViewModel(
                repository = repo,
                prefsStore = ThemePreferencesStore(app),
                currentUserId = uid,
              )
            }
          },
        )
        VesperMainShell(
          viewModel = mainViewModel,
          activeDarkMode = appearance.darkModePreset,
          activeAccent = appearance.accentPreset,
          activeE2eeDefault = appearance.e2eeDefault,
        )
      }
    }
  }
}
