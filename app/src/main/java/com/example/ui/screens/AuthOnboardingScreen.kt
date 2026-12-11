package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.theme.LocalNeoTokens
import com.example.ui.theme.NeoThemeMode

@Composable
fun AuthOnboardingScreen(
    themeMode: NeoThemeMode,
    onSelectTheme: (NeoThemeMode) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Stay on interactive sign-in screen */ },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tokens.background,
                        tokens.surfaceInset
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Instant Day/Night theme switcher pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeoStatusPill(
                    label = if (tokens.isDark) "NEO NIGHT" else "NEO DAY",
                    color = tokens.primary
                )
                NeoCard(
                    style = NeoSurfaceStyle.RAISED,
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = {
                        onSelectTheme(
                            if (tokens.isDark) NeoThemeMode.SOFT_LIGHT else NeoThemeMode.OBSIDIAN_DARK
                        )
                    },
                    modifier = Modifier.testTag("auth_theme_toggle")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (tokens.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Switch theme",
                            tint = tokens.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (tokens.isDark) "Preview Day" else "Preview Night",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // Brand Emblem with subtle violet-cyan halo
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(tokens.primary, tokens.secondary)),
                        shape = RoundedCornerShape(28.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.neo_launcher_icon_1796901904603),
                    contentDescription = "NEO Launcher emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "NEO Launcher",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Your Intelligent Android Home • Dual Neumorphic Dashboard • Cloud Sync",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(26.dp))

            // Feature highlights grid
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OnboardingFeatureRow(
                    icon = Icons.Rounded.Home,
                    title = "Full Android Launcher",
                    description = "Discover installed apps, pin shortcuts & folders, and set NEO as Default Home."
                )
                OnboardingFeatureRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "NEO Intelligence Engine",
                    description = "Gemini streaming chat, voice commands, search grounding, and vision analysis."
                )
                OnboardingFeatureRow(
                    icon = Icons.Rounded.CloudSync,
                    title = "Encrypted Cloud Sync",
                    description = "Sync themes, hydration, countdowns, habits, and AI memories across devices."
                )
                OnboardingFeatureRow(
                    icon = Icons.Rounded.Shield,
                    title = "Smart Permission Center",
                    description = "Transparent, feature-by-feature permissions with full local fallback."
                )
            }

            Spacer(Modifier.height(28.dp))

            if (authError != null) {
                NeoCard(
                    style = NeoSurfaceStyle.INSET,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Text(
                        text = authError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.error
                    )
                }
            }

            if (isSigningIn) {
                NeoCard(
                    style = NeoSurfaceStyle.RAISED,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = tokens.primary,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Signing in with Google…",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                    }
                }
            } else {
                NeoButton(
                    text = "Sign in with Google",
                    icon = Icons.Rounded.CloudSync,
                    primary = true,
                    onClick = {
                        authError = null
                        isSigningIn = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isSigningIn = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                authError = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isSigningIn = false
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button")
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "Protected by Firebase Authentication & zero-trust user isolation.",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    description: String
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.RAISED,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tokens.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tokens.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}
