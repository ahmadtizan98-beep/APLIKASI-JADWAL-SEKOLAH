package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.SchoolRepository
import com.example.data.ThemePreferences
import com.example.ui.MainAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.SchoolScheduleProTheme
import com.example.ui.viewmodel.SchoolViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val themePrefs = ThemePreferences(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val darkMode by themePrefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val auth = Firebase.auth
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose {
                    auth.removeAuthStateListener(listener)
                }
            }

            SchoolScheduleProTheme(darkTheme = darkMode) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        val vm: SchoolViewModel = viewModel(
                            key = uid,
                            factory = viewModelFactory {
                                initializer {
                                    val dbId = applicationContext.getString(R.string.firestore_database_id)
                                    val db = FirebaseFirestore.getInstance(dbId)
                                    val repo = SchoolRepository(db = db, auth = Firebase.auth)
                                    SchoolViewModel(
                                        repository = repo,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        MainAppShell(
                            viewModel = vm,
                            darkMode = darkMode,
                            onToggleDarkMode = { enabled ->
                                scope.launch { themePrefs.setDarkMode(enabled) }
                            },
                            onSignedOut = {
                                currentUser = null
                            }
                        )
                    }
                }
            }
        }
    }
}
