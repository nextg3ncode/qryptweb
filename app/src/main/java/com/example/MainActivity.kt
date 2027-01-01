package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.WelcomeScreen
import com.example.crypto.QuantumNetworkGuard
import com.example.crypto.ZeroKnowledgeVault
import com.example.data.LocalVaultStore
import com.example.data.VaultRepository
import com.example.security.AdBlockEngine
import com.example.security.AnonymityScreenGuard
import com.example.security.CookieContainerManager
import com.example.security.NukeProtocol
import com.example.service.QuantumShieldService
import com.example.ui.BrowserScreen
import com.example.ui.BrowserViewModel
import com.example.ui.theme.QryptWebTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private val screenGuard by lazy { AnonymityScreenGuard(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        screenGuard.applyActivityWindowProtections(this, enforceMultiLayerProtection = false)

        setContent {
            QryptWebTheme {
                QryptWebRoot(
                    activity = this,
                    screenGuard = screenGuard,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        screenGuard.registerSystemCallbacks(this) { reason ->
            if (screenGuard.isPrivateTabActive()) {
                screenGuard.lockGuardPage(reason)
            }
        }
    }

    override fun onStop() {
        screenGuard.unregisterSystemCallbacks(this)
        super.onStop()
    }
}

@Composable
private fun QryptWebRoot(
    activity: ComponentActivity,
    screenGuard: AnonymityScreenGuard,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var hasStartedNavigation by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (!hasStartedNavigation && user == null) {
        WelcomeScreen(
            onStartNavigation = { hasStartedNavigation = true },
        )
    } else {
        val uid = user?.uid
        val sessionKey = uid ?: "local_zk_session"
        val context = LocalContext.current
        key(sessionKey) {
            val viewModel: BrowserViewModel = viewModel(
                key = sessionKey,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val repo = if (uid != null) {
                            val databaseId = app.getString(R.string.firestore_database_id)
                            VaultRepository(FirebaseFirestore.getInstance(databaseId))
                        } else {
                            null
                        }
                        val vault = ZeroKnowledgeVault()
                        val adBlock = AdBlockEngine()
                        val cookieMgr = CookieContainerManager()
                        val networkGuard = QuantumNetworkGuard()
                        val nuke = NukeProtocol(
                            context = app.applicationContext,
                            cookieContainerManager = cookieMgr,
                            adBlockEngine = adBlock,
                            zeroKnowledgeVault = vault,
                            networkGuard = networkGuard,
                        )
                        BrowserViewModel(
                            repository = repo,
                            localVaultStore = LocalVaultStore(app.applicationContext),
                            zeroKnowledgeVault = vault,
                            adBlockEngine = adBlock,
                            cookieContainerManager = cookieMgr,
                            networkGuard = networkGuard,
                            screenGuard = screenGuard,
                            nukeProtocol = nuke,
                            appContext = app.applicationContext,
                            currentUserId = uid,
                        )
                    }
                },
            )

            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val enforceWindowShield = uiState.activeTab.isAnonymityTab && uiState.vaultProfile.screenShieldEnabled
            LaunchedEffect(enforceWindowShield, uiState.activeTab.isAnonymityTab) {
                screenGuard.setPrivateTabActive(uiState.activeTab.isAnonymityTab)
                screenGuard.applyActivityWindowProtections(
                    activity = activity,
                    enforceMultiLayerProtection = enforceWindowShield,
                )
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, viewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        viewModel.onAppEnteredBackground()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(sessionKey) {
                val app = context.applicationContext as? QryptWebApplication
                app?.memoryTrimEvents?.collect { level ->
                    viewModel.onTrimMemory(level)
                }
            }

            LaunchedEffect(sessionKey) {
                var lastHandled = 0L
                QuantumShieldService.nukeRequestedFromNotification.collect { ts ->
                    if (ts > lastHandled) {
                        lastHandled = ts
                        viewModel.executeNuke()
                    }
                }
            }

            BrowserScreen(viewModel = viewModel)
        }
    }
}
