package com.vijays.cortex

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.FlowType
import io.ktor.client.engine.android.Android
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

private const val SUPABASE_URL = "https://badykmqyrcveelncwryn.supabase.co"
private const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_rFKAfgH2S_Zh_M34sVFxhA_7Iq5f5Th"
private const val OAUTH_SCHEME = "com.vijays.cortex"
private const val OAUTH_HOST = "login-callback"
private const val APP_REDIRECT_URL = "$OAUTH_SCHEME://$OAUTH_HOST"
private const val PASSWORD_RESET_REDIRECT_URL = "$APP_REDIRECT_URL?flow=recovery"
private const val AUTH_FLOW_PREFS = "cortex_auth_flow"
private const val PENDING_RECOVERY_AT = "pending_recovery_at"

private val CortexSupabase = createSupabaseClient(
    supabaseUrl = SUPABASE_URL,
    supabaseKey = SUPABASE_PUBLISHABLE_KEY
) {
    httpEngine = Android.create()
    install(Auth) {
        scheme = OAUTH_SCHEME
        host = OAUTH_HOST
        flowType = FlowType.PKCE
    }
}

class MainActivity : ComponentActivity() {
    private var recoveryLink by mutableStateOf(false)
    private var recoverySessionReady by mutableStateOf(false)
    private var recoveryLinkError by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAuthLink(intent)
        setContent {
            CortexApp(
                recoveryLink = recoveryLink,
                recoverySessionReady = recoverySessionReady,
                recoveryLinkError = recoveryLinkError,
                onRecoveryFinished = {
                    recoveryLink = false
                    recoverySessionReady = false
                    recoveryLinkError = ""
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthLink(intent)
    }

    private fun handleAuthLink(intent: Intent?) {
        val callback = intent?.data
        if (callback?.scheme == OAUTH_SCHEME && callback.host == OAUTH_HOST) {
            val flow = callback.getQueryParameter("flow")
            val type = callback.getQueryParameter("type")
            val fragment = callback.fragment.orEmpty()
            val requestedAt = getSharedPreferences(AUTH_FLOW_PREFS, MODE_PRIVATE).getLong(PENDING_RECOVERY_AT, 0L)
            val recentRecoveryRequest = requestedAt > 0 && System.currentTimeMillis() - requestedAt < 24 * 60 * 60 * 1000L
            recoveryLink = flow == "recovery" || type == "recovery" || fragment.contains("type=recovery") || recentRecoveryRequest
            recoverySessionReady = false
            recoveryLinkError = ""
            getSharedPreferences(AUTH_FLOW_PREFS, MODE_PRIVATE).edit().remove(PENDING_RECOVERY_AT).apply()
        }
        intent?.let { callbackIntent ->
            CortexSupabase.handleDeeplinks(
                callbackIntent,
                onSessionSuccess = { session ->
                    if (recoveryLink) {
                        recoverySessionReady = session.accessToken.isNotBlank() && session.accessToken != SUPABASE_PUBLISHABLE_KEY
                        if (!recoverySessionReady) recoveryLinkError = "The reset link didn’t create a secure session. Request a new reset email and try again."
                    }
                },
                onError = {
                    if (recoveryLink) recoveryLinkError = "The reset link couldn’t be verified. Request a new reset email and open it on this phone."
                }
            )
        }
    }
}

private data class ChatMessage(val role: String, val content: String, val provider: String = "")
private data class ChatRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New chat",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList()
)

private val Ink = Color(0xFF0A0B12)
private val Panel = Color(0xFF141522)
private val Raised = Color(0xFF1B1D2B)
private val Muted = Color(0xFFA1A2B5)
private val Violet = Color(0xFF9A83FF)
private val Mint = Color(0xFF8DE5CF)

@Composable
private fun CortexApp(
    recoveryLink: Boolean,
    recoverySessionReady: Boolean,
    recoveryLinkError: String,
    onRecoveryFinished: () -> Unit
) {
    var userEmail by remember { mutableStateOf<String?>(null) }
    var authReady by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            userEmail = withContext(Dispatchers.IO) { CortexSupabase.auth.currentSessionOrNull()?.user?.email }
        } catch (_: Exception) { }
        authReady = true
        CortexSupabase.auth.sessionStatus.collect {
            try {
                userEmail = CortexSupabase.auth.currentSessionOrNull()?.user?.email
            } catch (_: Exception) { userEmail = null }
            authReady = true
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Violet,
            secondary = Mint,
            onBackground = Color(0xFFF5F3FF),
            onSurface = Color(0xFFF5F3FF)
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            when {
                !authReady -> LoadingScreen()
                recoveryLink && !recoverySessionReady -> RecoveryLoadingScreen(error = recoveryLinkError, onBack = onRecoveryFinished)
                recoveryLink -> PasswordUpdateScreen(onSaved = onRecoveryFinished)
                userEmail == null -> AuthScreen(
                    onAuthenticated = { userEmail = it },
                )
                else -> ChatHome(
                    email = userEmail!!,
                    onSignOut = {
                        scope.launch {
                            try { CortexSupabase.auth.signOut() } finally { userEmail = null }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            BrandMark(56)
            Text("CORTEX", color = Color.White, letterSpacing = 4.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BrandMark(size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(size.dp * .34f))
            .background(Brush.linearGradient(listOf(Color(0xFFB3A2FF), Color(0xFF7556E8), Color(0xFF4B36A7)))),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_cortex_mark),
            contentDescription = "Cortex",
            modifier = Modifier.size((size * .78).dp)
        )
    }
}

@Composable
private fun AuthScreen(onAuthenticated: (String) -> Unit) {
    var isSignUp by remember { mutableStateOf(false) }
    var forgotPassword by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val authFlowPrefs = remember(context) { context.getSharedPreferences(AUTH_FLOW_PREFS, 0) }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF151127), Ink, Ink)))) {
        Column(
            Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BrandMark(62)
            Text(
                if (forgotPassword) "Reset your\npassword." else "Your mind,\nwith more room.",
                fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, color = Color.White
            )
            Text(
                if (forgotPassword) "We’ll send a secure reset link to your email." else "Sign in to continue your Cortex conversations.",
                color = Muted, fontSize = 14.sp
            )
            Spacer(Modifier.height(2.dp))
            AuthField("Email address", email, { email = it }, KeyboardType.Email)
            if (!forgotPassword) {
                AuthField("Password", password, { password = it }, KeyboardType.Password, password = true)
                if (!isSignUp) {
                    TextButton(onClick = { forgotPassword = true; message = "" }, modifier = Modifier.align(Alignment.End)) {
                        Text("Forgot password?", color = Violet, fontSize = 13.sp)
                    }
                }
            }
            if (message.isNotBlank()) Text(
                message,
                color = if (message.startsWith("Check") || message.startsWith("If that email")) Mint else Color(0xFFFF9CA7),
                fontSize = 13.sp
            )
            Button(
                onClick = {
                    if (email.isBlank() || (!forgotPassword && password.isBlank())) {
                        message = if (forgotPassword) "Enter your email address." else "Enter your email and password."
                        return@Button
                    }
                    busy = true
                    message = ""
                    scope.launch {
                        try {
                            if (forgotPassword) {
                                CortexSupabase.auth.resetPasswordForEmail(
                                    email = email.trim(),
                                    redirectUrl = PASSWORD_RESET_REDIRECT_URL
                                )
                                authFlowPrefs.edit().putLong(PENDING_RECOVERY_AT, System.currentTimeMillis()).apply()
                                message = "If that email is registered, a reset link is on its way."
                            } else if (isSignUp) {
                                CortexSupabase.auth.signUpWith(Email) { this.email = email.trim(); this.password = password }
                                val current = withContext(Dispatchers.IO) { CortexSupabase.auth.currentSessionOrNull()?.user?.email }
                                if (current != null) onAuthenticated(current) else message = "Check your email to confirm your account, then sign in."
                            } else {
                                CortexSupabase.auth.signInWith(Email) { this.email = email.trim(); this.password = password }
                                authFlowPrefs.edit().remove(PENDING_RECOVERY_AT).apply()
                                onAuthenticated(email.trim())
                            }
                        } catch (error: Exception) { message = error.message ?: "That request didn’t work. Please try again." }
                        finally { busy = false }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(17.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Violet)
            ) {
                Text(
                    if (busy) "Please wait…" else when {
                        forgotPassword -> "Send reset link"
                        isSignUp -> "Create account"
                        else -> "Sign in"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (forgotPassword) {
                TextButton(onClick = { forgotPassword = false; message = "" }) {
                    Text("Back to sign in", color = Muted)
                }
            } else {
                OutlinedButton(
                    onClick = {
                        busy = true
                        message = ""
                        authFlowPrefs.edit().remove(PENDING_RECOVERY_AT).apply()
                        scope.launch {
                            try { CortexSupabase.auth.signInWith(Google, redirectUrl = APP_REDIRECT_URL) }
                            catch (error: Exception) { message = error.message ?: "Google sign-in could not start."; busy = false }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) { Text("G   Continue with Google", fontWeight = FontWeight.Medium) }
                TextButton(onClick = { isSignUp = !isSignUp; message = "" }) {
                    Text(if (isSignUp) "Already have an account?  Sign in" else "New to Cortex?  Create an account", color = Muted)
                }
            }
        }
        Text("PRIVATE • PERSONAL • YOURS", Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp), color = Color(0xFF77788B), fontSize = 10.sp, letterSpacing = 2.sp)
    }
}

@Composable
private fun PasswordUpdateScreen(onSaved: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF151127), Ink, Ink)))) {
        Column(
            Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(17.dp)
        ) {
            BrandMark(62)
            Text("Choose a new\npassword.", fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text("Make it one you haven’t used before.", color = Muted, fontSize = 14.sp)
            AuthField("New password", password, { password = it }, KeyboardType.Password, password = true)
            AuthField("Confirm password", confirmPassword, { confirmPassword = it }, KeyboardType.Password, password = true)
            if (message.isNotBlank()) Text(message, color = Color(0xFFFF9CA7), fontSize = 13.sp)
            Button(
                onClick = {
                    when {
                        password.length < 6 -> message = "Use at least 6 characters."
                        password != confirmPassword -> message = "Those passwords don’t match yet."
                        else -> {
                            busy = true
                            message = ""
                            scope.launch {
                                try {
                                    val session = CortexSupabase.auth.currentSessionOrNull()
                                    if (session == null || session.accessToken.isBlank() || session.accessToken == SUPABASE_PUBLISHABLE_KEY) {
                                        error("The reset link didn’t create a secure session. Request a fresh reset email and open its link again.")
                                    }
                                    CortexSupabase.auth.updateUser { this.password = password }
                                    CortexSupabase.auth.signOut()
                                    onSaved()
                                } catch (error: Exception) { message = error.message ?: "Password could not be updated." }
                                finally { busy = false }
                            }
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(17.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Violet)
            ) { Text(if (busy) "Saving…" else "Save new password", fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun RecoveryLoadingScreen(error: String, onBack: () -> Unit) {
    var timedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(20_000)
        timedOut = true
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF151127), Ink, Ink))), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BrandMark(58)
            if (error.isBlank() && !timedOut) CircularProgressIndicator(color = Violet)
            Text(
                when {
                    error.isNotBlank() -> "This reset link couldn’t be verified."
                    timedOut -> "We couldn’t finish opening the reset link."
                    else -> "Finishing your secure reset…"
                },
                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold
            )
            Text(
                when {
                    error.isNotBlank() -> error
                    timedOut -> "Request a new reset email and open its link on this phone with Cortex installed."
                    else -> "Keep Cortex open for a moment."
                },
                color = Muted, fontSize = 14.sp
            )
            if (timedOut || error.isNotBlank()) TextButton(onClick = onBack) { Text("Back to sign in", color = Violet) }
        }
    }
}

@Composable
private fun AuthField(label: String, value: String, onValue: (String) -> Unit, type: KeyboardType, password: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, color = Muted, fontSize = 12.sp)
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = type),
            visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Violet, unfocusedBorderColor = Color(0xFF343547),
                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                cursorColor = Violet
            )
        )
    }
}

@Composable
private fun ChatHome(email: String, onSignOut: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(email) { context.getSharedPreferences("cortex_chats_$email", 0) }
    var chats by remember(email) { mutableStateOf(readChats(prefs)) }
    var active by remember(email) { mutableStateOf(chats.firstOrNull() ?: ChatRecord()) }
    var messages by remember(active.id) { mutableStateOf(active.messages) }
    var draft by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("requesty") }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    var providerMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    fun store(updated: ChatRecord) {
        val next = (listOf(updated) + chats.filterNot { it.id == updated.id }).take(40)
        chats = next
        prefs.edit().putString("collection", encodeChats(next)).apply()
    }

    fun select(record: ChatRecord) { active = record; messages = record.messages; errorText = "" }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Panel, modifier = Modifier.width(310.dp)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(38)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("Cortex", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(email, color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                    IconButton(onClick = { scope.launch { drawerState.close() } }) { Icon(Icons.Default.Close, "Close", tint = Muted) }
                }
                Button(
                    onClick = { val fresh = ChatRecord(); chats = listOf(fresh) + chats; select(fresh); store(fresh); scope.launch { drawerState.close() } },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(14.dp)
                ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("New conversation") }
                Text("RECENT", Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp), color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                LazyColumn(Modifier.weight(1f)) {
                    items(chats, key = { it.id }) { chat ->
                        Text(
                            chat.title,
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (chat.id == active.id) Raised else Color.Transparent)
                                .clickable { select(chat); scope.launch { drawerState.close() } }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            color = Color(0xFFEAE8F5), maxLines = 1, fontSize = 14.sp
                        )
                    }
                }
                HorizontalDivider(color = Color(0xFF2C2D3B))
                TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    Icon(Icons.Default.Logout, null, tint = Muted); Spacer(Modifier.width(10.dp)); Text("Sign out", color = Muted)
                }
            }
        },
        gesturesEnabled = true
    ) {
        Column(Modifier.fillMaxSize().background(Ink)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, "Open menu", tint = Color.White) }
                Column(Modifier.weight(1f).padding(start = 3.dp)) {
                    Text(active.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("CORTEX  ·  READY", color = Mint, fontSize = 9.sp, letterSpacing = 1.4.sp)
                }
                Box {
                    TextButton(onClick = { providerMenu = true }) {
                        Text(providerLabel(provider), color = Violet, fontSize = 12.sp)
                    }
                    DropdownMenu(expanded = providerMenu, onDismissRequest = { providerMenu = false }, modifier = Modifier.background(Panel)) {
                        listOf("requesty", "groq", "openrouter").forEach { item ->
                            DropdownMenuItem(text = { Text(providerLabel(item), color = Color.White) }, onClick = { provider = item; providerMenu = false })
                        }
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF252634))
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (messages.isEmpty()) item { WelcomeCard(email) }
                items(messages) { msg -> MessageBubble(msg) }
                if (busy) item { TypingIndicator() }
                if (errorText.isNotBlank()) item {
                    Text(errorText, Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF3A202A)).padding(14.dp), color = Color(0xFFFFB3BC), fontSize = 13.sp)
                }
            }
            LaunchedEffect(messages.size, busy) { if (messages.isNotEmpty() || busy) listState.animateScrollToItem((messages.size + if (busy) 1 else 0).coerceAtLeast(0)) }

            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp, top = 6.dp)
                    .clip(RoundedCornerShape(23.dp)).background(Raised).padding(start = 17.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    maxLines = 5,
                    decorationBox = { inner ->
                        Box {
                            if (draft.isEmpty()) Text("Ask Cortex anything…", color = Muted, fontSize = 15.sp)
                            inner()
                        }
                    }
                )
                val sendNow = {
                    val text = draft.trim()
                    if (text.isNotEmpty() && !busy) {
                        draft = ""; errorText = ""
                        val sent = messages + ChatMessage("user", text)
                        messages = sent
                        val title = if (active.title == "New chat") text.take(34).let { if (text.length > 34) "$it…" else it } else active.title
                        active = active.copy(title = title, updatedAt = System.currentTimeMillis(), messages = sent)
                        store(active)
                        busy = true
                        scope.launch {
                            try {
                                val token = withContext(Dispatchers.IO) { CortexSupabase.auth.currentSessionOrNull()?.accessToken }
                                    ?: error("Please sign in again to continue.")
                                val answer = withContext(Dispatchers.IO) { sendChat(text, sent.dropLast(1), provider, token) }
                                val next = messages + ChatMessage("assistant", answer, provider)
                                messages = next
                                active = active.copy(updatedAt = System.currentTimeMillis(), messages = next)
                                store(active)
                            } catch (exception: Exception) {
                                errorText = exception.message ?: "Cortex could not answer. Please try again."
                            } finally { busy = false }
                        }
                    }
                }
                IconButton(
                    onClick = { sendNow() },
                    enabled = draft.isNotBlank() && !busy,
                    modifier = Modifier.size(42.dp).clip(CircleShape).background(if (draft.isNotBlank() && !busy) Violet else Color(0xFF353646))
                ) { Icon(Icons.Default.ArrowUpward, "Send message", tint = Color.White) }
            }
            Text("Cortex can make mistakes. Check important information.", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp), color = Color(0xFF737487), fontSize = 10.sp)
        }
    }
}

@Composable
private fun WelcomeCard(email: String) {
    Column(Modifier.fillMaxWidth().padding(top = 54.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BrandMark(58)
        Spacer(Modifier.height(22.dp))
        Text("A little more clarity.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(9.dp))
        Text("Ask, explore, make something great.", color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(26.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Panel).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(31.dp).clip(CircleShape).background(Color(0xFF272436)), contentAlignment = Alignment.Center) { Text("✦", color = Violet) }
            Column(Modifier.padding(start = 11.dp)) {
                Text("Signed in as", color = Muted, fontSize = 11.sp)
                Text(email, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(18.dp))
        listOf("Explain a tricky idea simply", "Help me write something", "Brainstorm a weekend project").forEach { prompt ->
            Text(prompt, Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(13.dp)).background(Panel).padding(horizontal = 15.dp, vertical = 13.dp), color = Color(0xFFD1CEE1), fontSize = 13.sp)
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val fromUser = message.role == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Top) {
        if (!fromUser) {
            BrandMark(28)
            Spacer(Modifier.width(9.dp))
        }
        Column(Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(if (fromUser) 20.dp else 8.dp, 20.dp, 20.dp, 20.dp))
            .background(if (fromUser) Color(0xFF29213E) else Panel).padding(horizontal = 15.dp, vertical = 12.dp)) {
            if (!fromUser && message.provider.isNotBlank()) {
                Text("CORTEX  ·  ${providerLabel(message.provider).uppercase()}", color = Mint, fontSize = 9.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
            }
            if (fromUser) {
                Text(message.content, color = Color(0xFFF1EFF8), fontSize = 15.sp, lineHeight = 23.sp)
            } else {
                MarkdownAssistantContent(message.content)
            }
        }
    }
}

private enum class MarkdownKind { PARAGRAPH, HEADING, BULLET, NUMBERED, QUOTE, CODE }
private data class MarkdownBlock(val kind: MarkdownKind, val text: String, val level: Int = 0, val prefix: String = "")

private fun parseMarkdownBlocks(source: String): List<MarkdownBlock> {
    val lines = source.replace("\r\n", "\n").replace('\r', '\n').lines()
    val blocks = mutableListOf<MarkdownBlock>()
    var index = 0
    val heading = Regex("^(#{1,6})\\s+(.+)$")
    val bullet = Regex("^\\s*([-*+])\\s+(.+)$")
    val numbered = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")

    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed == "---" || trimmed == "***") { index++; continue }

        if (trimmed.startsWith("```")) {
            val language = trimmed.removePrefix("```").trim()
            index++
            val code = mutableListOf<String>()
            while (index < lines.size && !lines[index].trim().startsWith("```")) {
                code += lines[index]
                index++
            }
            if (index < lines.size) index++
            blocks += MarkdownBlock(MarkdownKind.CODE, code.joinToString("\n"), prefix = language)
            continue
        }

        heading.matchEntire(trimmed)?.let { match ->
            blocks += MarkdownBlock(MarkdownKind.HEADING, match.groupValues[2], match.groupValues[1].length)
            index++
            continue
        }
        bullet.matchEntire(line)?.let { match ->
            blocks += MarkdownBlock(MarkdownKind.BULLET, match.groupValues[2], prefix = match.groupValues[1])
            index++
            continue
        }
        numbered.matchEntire(line)?.let { match ->
            blocks += MarkdownBlock(MarkdownKind.NUMBERED, match.groupValues[2], prefix = "${match.groupValues[1]}.")
            index++
            continue
        }
        if (trimmed.startsWith(">")) {
            blocks += MarkdownBlock(MarkdownKind.QUOTE, trimmed.removePrefix(">").trim())
            index++
            continue
        }

        val paragraph = mutableListOf(line.trim())
        index++
        while (index < lines.size) {
            val next = lines[index]
            val nextTrimmed = next.trim()
            if (nextTrimmed.isEmpty() || nextTrimmed.startsWith("```") || heading.matches(nextTrimmed) || bullet.matches(next) || numbered.matches(next) || nextTrimmed.startsWith(">")) break
            paragraph += next.trim()
            index++
        }
        blocks += MarkdownBlock(MarkdownKind.PARAGRAPH, paragraph.joinToString(" "))
    }
    return blocks
}

@Composable
private fun MarkdownAssistantContent(content: String) {
    val blocks = remember(content) { parseMarkdownBlocks(content) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block.kind) {
                MarkdownKind.HEADING -> Text(
                    inlineMarkdown(block.text),
                    color = Color.White,
                    fontSize = when {
                        block.level <= 2 -> 19.sp
                        block.level <= 4 -> 17.sp
                        else -> 15.sp
                    },
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                MarkdownKind.BULLET, MarkdownKind.NUMBERED -> Row(
                    Modifier.fillMaxWidth().padding(start = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        if (block.kind == MarkdownKind.BULLET) "•" else block.prefix,
                        modifier = Modifier.widthIn(min = 20.dp).padding(end = 7.dp),
                        color = if (block.kind == MarkdownKind.BULLET) Mint else Violet,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(inlineMarkdown(block.text), modifier = Modifier.weight(1f), color = Color(0xFFF1EFF8), fontSize = 15.sp, lineHeight = 23.sp)
                }
                MarkdownKind.QUOTE -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(Raised).padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(Modifier.width(3.dp).heightIn(min = 22.dp).background(Violet))
                    Text(inlineMarkdown(block.text), Modifier.padding(start = 10.dp), color = Color(0xFFD7D2E7), fontSize = 14.sp, lineHeight = 21.sp, fontStyle = FontStyle.Italic)
                }
                MarkdownKind.CODE -> Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0D0E17)).padding(11.dp)
                ) {
                    if (block.prefix.isNotBlank()) {
                        Text(block.prefix.uppercase(), color = Violet, fontSize = 9.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(7.dp))
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        SelectionContainer {
                            Text(block.text, color = Color(0xFFBDE7DC), fontSize = 12.sp, lineHeight = 19.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                MarkdownKind.PARAGRAPH -> Text(
                    inlineMarkdown(block.text),
                    color = Color(0xFFF1EFF8),
                    fontSize = 15.sp,
                    lineHeight = 23.sp
                )
            }
        }
    }
}

private fun inlineMarkdown(text: String): AnnotatedString {
    val token = Regex("\\*\\*.+?\\*\\*|__.+?__|`[^`]+`|\\*[^*\\n]+?\\*|_[^_\\n]+?_")
    return buildAnnotatedString {
        var position = 0
        token.findAll(text).forEach { match ->
            append(text.substring(position, match.range.first))
            val value = match.value
            when {
                value.startsWith("**") || value.startsWith("__") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    append(value.substring(2, value.length - 2))
                }
                value.startsWith("`") -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = Mint, background = Color(0xFF252436))) {
                    append(value.substring(1, value.length - 1))
                }
                value.startsWith("*") || value.startsWith("_") -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(value.substring(1, value.length - 1))
                }
            }
            position = match.range.last + 1
        }
        append(text.substring(position))
    }
}

@Composable
private fun TypingIndicator() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrandMark(28); Spacer(Modifier.width(10.dp))
        Text("Thinking…", color = Muted, fontSize = 13.sp)
    }
}

private fun providerLabel(provider: String) = when (provider) {
    "groq" -> "Groq"
    "openrouter" -> "OpenRouter"
    else -> "Requesty"
}

private fun sendChat(message: String, history: List<ChatMessage>, provider: String, token: String): String {
    val connection = (URL("${BuildConfig.API_BASE_URL.trimEnd('/')}/chat").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 20_000
        readTimeout = 120_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Authorization", "Bearer $token")
    }
    try {
        val payload = JSONObject().apply {
            put("message", message)
            put("provider", provider)
            put("history", JSONArray().apply {
                history.forEach { item -> put(JSONObject().put("role", item.role).put("content", item.content)) }
            })
            put("attachments", JSONArray())
        }
        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        if (code !in 200..299) throw IllegalStateException(json.optString("error", "Chat request failed ($code)."))
        return json.optString("reply").ifBlank { "I couldn't create a reply this time. Please try again." }
    } finally { connection.disconnect() }
}

private fun readChats(prefs: android.content.SharedPreferences): List<ChatRecord> = try {
    val array = JSONArray(prefs.getString("collection", "[]"))
    (0 until array.length()).mapNotNull { index ->
        val row = array.optJSONObject(index) ?: return@mapNotNull null
        val messageArray = row.optJSONArray("messages") ?: JSONArray()
        val messages = (0 until messageArray.length()).mapNotNull { messageIndex ->
            val item = messageArray.optJSONObject(messageIndex) ?: return@mapNotNull null
            val role = item.optString("role")
            if (role != "user" && role != "assistant") return@mapNotNull null
            ChatMessage(role, item.optString("content"), item.optString("provider"))
        }
        ChatRecord(row.optString("id", UUID.randomUUID().toString()), row.optString("title", "New chat"), row.optLong("updatedAt"), messages)
    }.sortedByDescending { it.updatedAt }
} catch (_: Exception) { emptyList() }

private fun encodeChats(chats: List<ChatRecord>): String = JSONArray().apply {
    chats.forEach { chat ->
        put(JSONObject().apply {
            put("id", chat.id); put("title", chat.title); put("updatedAt", chat.updatedAt)
            put("messages", JSONArray().apply {
                chat.messages.takeLast(120).forEach { item ->
                    put(JSONObject().put("role", item.role).put("content", item.content).put("provider", item.provider))
                }
            })
        })
    }
}.toString()
