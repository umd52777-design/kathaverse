package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import com.example.auth.configureAppCheck
import com.example.auth.signOutGoogle
import com.example.data.ThemePreferences
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.KathaVerseTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check BEFORE setContent, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val themePrefs = ThemePreferences(this)
        val isFirebaseReady = FirebaseApp.getApps(this).isNotEmpty()

        setContent {
            var themeMode by remember { mutableStateOf(themePrefs.loadThemeMode()) }
            val context = LocalContext.current
            val scope = rememberCoroutineScope()

            KathaVerseTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (!isFirebaseReady) {
                        HomeScreen(
                            currentUserId = "",
                            userEmail = null,
                            themeMode = themeMode,
                            onThemeModeChange = { next ->
                                themeMode = next
                                themePrefs.saveThemeMode(next)
                            },
                            onSignOut = {},
                        )
                    } else {
                        val auth = remember { Firebase.auth }
                        var currentUser by remember { mutableStateOf(auth.currentUser) }

                        DisposableEffect(auth) {
                            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                                currentUser = firebaseAuth.currentUser
                            }
                            auth.addAuthStateListener(listener)
                            onDispose { auth.removeAuthStateListener(listener) }
                        }

                        val activeUser = currentUser
                        if (activeUser == null) {
                            AuthScreen(
                                onAuthSuccess = { currentUser = auth.currentUser },
                            )
                        } else {
                            // Keyed by UID so switching accounts tears down and recreates state cleanly.
                            key(activeUser.uid) {
                                HomeScreen(
                                    currentUserId = activeUser.uid,
                                    userEmail = activeUser.email,
                                    themeMode = themeMode,
                                    onThemeModeChange = { next ->
                                        themeMode = next
                                        themePrefs.saveThemeMode(next)
                                    },
                                    onSignOut = {
                                        val cm = CredentialManager.create(context)
                                        signOutGoogle(cm, scope) {
                                            currentUser = null
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
