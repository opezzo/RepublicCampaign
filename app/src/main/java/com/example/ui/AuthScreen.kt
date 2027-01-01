package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.drawPosterStarfield
import com.example.ui.components.drawStarburstFlare
import com.example.ui.components.rememberPosterGrainBrush
import com.example.ui.theme.ArchivoBlackFamily
import com.example.ui.theme.BarlowFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.PosterAgedCream
import com.example.ui.theme.PosterAtmosphericBlue
import com.example.ui.theme.PosterCreamRule
import com.example.ui.theme.PosterElectricCobalt
import com.example.ui.theme.PosterGoldHighlight
import com.example.ui.theme.PosterIceFlare
import com.example.ui.theme.PosterMutedCream
import com.example.ui.theme.PosterSeparatistDanger
import com.example.ui.theme.PosterStarburstCore
import com.example.ui.theme.PosterStarfieldBlack
import com.example.ui.theme.PosterSteelBlue
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (token.isBlank()) {
                    onUnauthenticated()
                    return@launch
                }
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                if (authResult.user != null || Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Silent auto sign-in skipped (${e::class.java.simpleName}): ${e.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In configuration invalid: default_web_client_id is blank")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (token.isBlank()) {
                    onAuthError("Google Sign-In returned an empty ID token.")
                    return@launch
                }
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                if (authResult.user != null || Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    Log.e("Auth", "Firebase signInWithCredential completed with null user")
                    onAuthError("Firebase Authentication completed without an active user session.")
                }
            } else {
                Log.e("Auth", "Unexpected credential type: ${cred.type}")
                onAuthError("Unexpected credential type: ${cred.type}")
            }
        } catch (e: GetCredentialCancellationException) {
            val detail = e.message?.trim().orEmpty()
            Log.w("Auth", "Google Sign-In cancelled (${e.type}): $detail", e)
            val msg = if (detail.isNotEmpty()) {
                "Google Sign-In did not complete (${e.type}: $detail). If this happened after choosing an account, verify this APK's SHA-1 fingerprint is registered in Firebase."
            } else {
                "Google Sign-In was cancelled (${e.type}). If this happened after choosing an account, verify this APK's SHA-1 fingerprint is registered in Firebase."
            }
            onAuthCancelled()
            onAuthError(msg)
        } catch (e: NoCredentialException) {
            val detail = e.message?.trim().orEmpty()
            Log.e("Auth", "No Google credentials available (${e.type}): $detail", e)
            onAuthError("No Google credential available (${e.type}${if (detail.isNotEmpty()) ": $detail" else ""}). Verify device Google account, Play services, and Firebase SHA-1.")
        } catch (e: GetCredentialException) {
            val detail = e.message?.trim().orEmpty()
            Log.e("Auth", "Credential Manager failed (${e.type}): $detail", e)
            onAuthError("Google Sign-In error (${e.type}${if (detail.isNotEmpty()) ": $detail" else ""}). Verify Web OAuth Client ID and Firebase SHA-1.")
        } catch (e: FirebaseAuthException) {
            Log.e("Auth", "Firebase Auth failed (${e.errorCode}): ${e.message}", e)
            onAuthError("Firebase Auth failed (${e.errorCode}): ${e.localizedMessage ?: "Ensure Google provider is enabled in Firebase Console."}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed (${e::class.java.simpleName})", e)
            onAuthError("${e::class.java.simpleName}: ${e.localizedMessage ?: "Sign in failed"}")
        }
    }
}

fun signOutCommand(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    val grainBrush = rememberPosterGrainBrush()
    val helmetPath = remember { Path() }
    val fleetPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_fleet_silver_1798846890020) else null
    val campaignPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_campaign_silver_1798846921868) else null

    val infiniteTransition = rememberInfiniteTransition(label = "poster_twinkle")
    val flarePulse by infiniteTransition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flare_pulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PosterStarfieldBlack),
    ) {
        // FULL-BLEED VERTICAL MOVIE COVER COLLAGE (Fleet Armada + Looming Helmet + Trooper Ensemble Ridge)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(alpha = 0.99f),
        ) {
            // Upper Sky: Painted Venator Armada & Glowing Cobalt Battle-Station Sphere
            AsyncImage(
                model = R.drawable.img_fleet_silver_1798846890020,
                contentDescription = "Republic orbital fleet armada",
                placeholder = fleetPreview,
                error = fleetPreview,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 11f)
                    .align(Alignment.TopCenter),
            )

            // Subtle cobalt-lit looming Phase I/II T-visor helmet silhouette & starry blend overlay
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 13f)
                    .align(Alignment.TopCenter),
            ) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to PosterStarfieldBlack.copy(alpha = 0.35f),
                        0.45f to Color.Transparent,
                        0.78f to PosterStarfieldBlack.copy(alpha = 0.82f),
                        1.0f to PosterStarfieldBlack,
                    ),
                )
                drawLoomingCobaltHelmetHalo(
                    centerX = size.width * 0.56f,
                    topY = size.height * 0.08f,
                    scale = size.minDimension * 0.0029f,
                    path = helmetPath,
                )
            }

            // Mid-Section Hero Montage: Diverse Clone Trooper Divisions, Gunships, Domed Citadel & Jedi Flare
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10.6f)
                    .align(Alignment.Center)
                    .padding(top = 18.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_campaign_silver_1798846921868,
                    contentDescription = "Republic trooper divisions and commander on sunlit ridge",
                    placeholder = campaignPreview,
                    error = campaignPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Feather top into upper cosmos armada and bottom into pure solid pitch-black movie title band
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to PosterStarfieldBlack,
                            0.20f to PosterStarfieldBlack.copy(alpha = 0.35f),
                            0.36f to Color.Transparent,
                            0.74f to Color.Transparent,
                            0.94f to PosterStarfieldBlack.copy(alpha = 0.94f),
                            1.0f to PosterStarfieldBlack,
                        ),
                    )
                }
            }

            // Ambient Oil-Canvas Grain, Starfield Dust, and Pulsing Starburst Flares
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPosterStarfield(
                    seedStart = 197705,
                    starCount = 95,
                    flareCount = 4,
                    maxHeightRatio = 0.62f,
                )
                // Radiant upper-left cosmic sparkle echoing classic Silver Screen star glints
                drawStarburstFlare(
                    center = Offset(size.width * 0.14f, size.height * 0.16f),
                    outerRadius = 15.dp.toPx() * flarePulse,
                    glowColor = PosterSteelBlue,
                    coreColor = PosterIceFlare,
                    rays = 4,
                    alpha = 0.85f,
                )
                // Subtle golden halo sparkle echoing the commander's raised blade flare
                drawStarburstFlare(
                    center = Offset(size.width * 0.69f, size.height * 0.44f),
                    outerRadius = 22.dp.toPx() * flarePulse,
                    glowColor = PosterGoldHighlight,
                    coreColor = PosterStarburstCore,
                    rays = 8,
                    alpha = 0.50f,
                )
                // Deep pure pitch-black movie billing band covering the lower 34%
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.56f to Color.Transparent,
                        0.68f to PosterStarfieldBlack.copy(alpha = 0.92f),
                        0.76f to PosterStarfieldBlack,
                        1.0f to PosterStarfieldBlack,
                    ),
                )
                drawRect(brush = grainBrush)
            }
        }

        // FOREGROUND: Iconic Movie Title Billing + Integrated Google Sign-In
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            // Subtle Top Theatrical Framing Crest
            Text(
                text = "A  GRAND  ARMY  SAGA",
                fontFamily = BarlowFamily,
                fontWeight = FontWeight.Light,
                fontSize = 11.sp,
                letterSpacing = 3.8.sp,
                color = PosterIceFlare.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.weight(1f).height(260.dp))

            // Iconic Lower Movie Title Block (pure black ground, crisp stacked white lettering)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
            ) {
                Text(
                    text = "REPUBLIC",
                    fontFamily = ArchivoBlackFamily,
                    fontSize = 42.sp,
                    lineHeight = 40.sp,
                    letterSpacing = 2.6.sp,
                    color = PosterAgedCream,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "COMMANDER",
                    fontFamily = ArchivoBlackFamily,
                    fontSize = 36.sp,
                    lineHeight = 36.sp,
                    letterSpacing = 1.8.sp,
                    color = PosterAgedCream,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SILVER SCREEN EDITION",
                    fontFamily = BarlowFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 13.sp,
                    letterSpacing = 4.6.sp,
                    color = PosterIceFlare.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "PHASE I  ·  PHASE II  ·  ARC  ·  COMMANDOS  ·  FLEET",
                    fontFamily = OswaldFamily,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.6.sp,
                    color = PosterGoldHighlight.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center,
                )

                errorMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = PosterSeparatistDanger.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, PosterSeparatistDanger),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = PosterAgedCream,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        isLoading = true
                        errorMessage = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = { isLoading = false },
                        )
                    },
                    enabled = !isLoading,
                    shape = MaterialTheme.shapes.extraSmall,
                    border = BorderStroke(1.2.dp, PosterIceFlare.copy(alpha = 0.85f)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PosterAtmosphericBlue,
                        contentColor = PosterAgedCream,
                        disabledContainerColor = PosterAtmosphericBlue.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("google_sign_in_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = PosterAgedCream,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = "SIGN IN WITH GOOGLE",
                            fontFamily = OswaldFamily,
                            fontSize = 15.sp,
                            letterSpacing = 2.2.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosterAgedCream,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "REPUBLIC COMMAND  ·  CLOUD CAMPAIGN UPLINK",
                    fontFamily = BarlowFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 9.5.sp,
                    letterSpacing = 2.0.sp,
                    color = PosterMutedCream.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Draws the subtle looming electric-cobalt armored trooper helmet halo echoing the giant
 * background helmet motif from the 1977 Silver Screen movie poster.
 */
private fun DrawScope.drawLoomingCobaltHelmetHalo(
    centerX: Float,
    topY: Float,
    scale: Float,
    path: Path,
) {
    val h = 215f * scale
    val w = 185f * scale
    val haloColor = PosterElectricCobalt

    // Translucent outer cobalt aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                haloColor.copy(alpha = 0.28f),
                PosterAtmosphericBlue.copy(alpha = 0.12f),
                Color.Transparent,
            ),
            center = Offset(centerX, topY + h * 0.44f),
            radius = w * 0.85f,
        ),
        radius = w * 0.85f,
        center = Offset(centerX, topY + h * 0.44f),
    )

    // Helmet outer contour silhouette
    path.reset()
    path.moveTo(centerX, topY)
    path.lineTo(centerX - w * 0.34f, topY + h * 0.16f)
    path.lineTo(centerX - w * 0.42f, topY + h * 0.62f)
    path.lineTo(centerX - w * 0.22f, topY + h * 0.78f)
    path.lineTo(centerX, topY + h * 0.82f)
    path.lineTo(centerX + w * 0.22f, topY + h * 0.78f)
    path.lineTo(centerX + w * 0.42f, topY + h * 0.62f)
    path.lineTo(centerX + w * 0.34f, topY + h * 0.16f)
    path.close()
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(
                PosterSteelBlue.copy(alpha = 0.26f),
                haloColor.copy(alpha = 0.16f),
                Color.Transparent,
            ),
            startY = topY,
            endY = topY + h * 0.85f,
        ),
    )
    drawPath(
        path = path,
        color = PosterIceFlare.copy(alpha = 0.24f),
        style = Stroke(width = 1.6f * scale),
    )

    // Upper clone helmet fin crest highlight
    drawLine(
        color = PosterIceFlare.copy(alpha = 0.28f),
        start = Offset(centerX, topY - h * 0.08f),
        end = Offset(centerX, topY + h * 0.24f),
        strokeWidth = 3.2f * scale,
    )

    // Iconic faint T-visor silhouette
    path.reset()
    path.moveTo(centerX - w * 0.28f, topY + h * 0.34f)
    path.lineTo(centerX + w * 0.28f, topY + h * 0.34f)
    path.lineTo(centerX + w * 0.24f, topY + h * 0.43f)
    path.lineTo(centerX + w * 0.06f, topY + h * 0.43f)
    path.lineTo(centerX + w * 0.06f, topY + h * 0.66f)
    path.lineTo(centerX - w * 0.06f, topY + h * 0.66f)
    path.lineTo(centerX - w * 0.06f, topY + h * 0.43f)
    path.lineTo(centerX - w * 0.24f, topY + h * 0.43f)
    path.close()
    drawPath(path = path, color = PosterStarfieldBlack.copy(alpha = 0.48f))
    drawLine(
        color = PosterSteelBlue.copy(alpha = 0.34f),
        start = Offset(centerX - w * 0.28f, topY + h * 0.33f),
        end = Offset(centerX + w * 0.28f, topY + h * 0.33f),
        strokeWidth = 1.6f * scale,
    )
}

