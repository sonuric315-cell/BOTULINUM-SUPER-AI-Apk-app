package com.example

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.ContextThemeWrapper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlatformPreferences
import com.example.data.local.PreferencesStore
import com.example.security.AuthFailureKind
import com.example.security.OwnerAccessDecision
import com.example.security.OwnerAccessPolicy
import com.example.security.classifyAuthFailure
import com.example.security.findActivity
import com.example.security.formatCancellationMessage
import com.example.security.getInstalledSigningSha1
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.UnauthorizedOwnerLockScreen
import com.example.ui.theme.BotulinumTheme
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerAuthenticationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `firebase and oauth configuration resources resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webClientId = context.getString(R.string.default_web_client_id)
        val firestoreDbId = context.getString(R.string.firestore_database_id)
        val recaptchaKey = context.getString(R.string.recaptcha_site_key)

        assertTrue(webClientId.endsWith(".apps.googleusercontent.com"))
        assertEquals("5467550209-pbtmaorcvctmtvj4mes5igdicrallls6.apps.googleusercontent.com", webClientId)
        assertTrue(firestoreDbId.isNotBlank())
        assertTrue(recaptchaKey.isNotBlank())
    }

    @Test
    fun `first-time owner registration binds uid atomically and authorizes access`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PreferencesStore(context)
        store.resetOwnerBinding()

        // Step 1: While preferences are still loading, policy must withhold app access
        assertEquals(
            OwnerAccessDecision.LoadingPreferences,
            OwnerAccessPolicy.evaluate("owner_uid_1", "owner@gmail.com", null)
        )

        // Step 2: Unauthenticated state routes to AuthGateScreen
        val unloaded = store.preferencesFlow.first()
        assertEquals(
            OwnerAccessDecision.Unauthenticated,
            OwnerAccessPolicy.evaluate(null, null, unloaded)
        )

        // Step 3: First sign-in transitions to NeedsInitialBinding before mounting shell
        val bindingDecision = OwnerAccessPolicy.evaluate("owner_uid_1", "owner@gmail.com", unloaded)
        assertTrue(bindingDecision is OwnerAccessDecision.NeedsInitialBinding)

        // Step 4: Atomic DataStore binding succeeds and returning owner is authorized
        val boundOk = store.bindOwnerIfUnbound("owner_uid_1", "owner@gmail.com")
        assertTrue(boundOk)

        val persisted = store.preferencesFlow.first()
        assertEquals("owner_uid_1", persisted.boundOwnerUid)
        assertEquals("owner@gmail.com", persisted.boundOwnerEmail)

        val returningDecision = OwnerAccessPolicy.evaluate("owner_uid_1", "owner@gmail.com", persisted)
        assertEquals(
            OwnerAccessDecision.AuthorizedOwner("owner_uid_1", "owner@gmail.com"),
            returningDecision
        )
    }

    @Test
    fun `returning owner login succeeds and unauthorized second account is strictly rejected`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PreferencesStore(context)
        store.resetOwnerBinding()
        assertTrue(store.bindOwnerIfUnbound("owner_uid_alpha", "sonuric315@gmail.com"))

        val prefsAfterBind = store.preferencesFlow.first()

        // Returning owner login matches bound UID
        assertEquals(
            OwnerAccessDecision.AuthorizedOwner("owner_uid_alpha", "sonuric315@gmail.com"),
            OwnerAccessPolicy.evaluate("owner_uid_alpha", "sonuric315@gmail.com", prefsAfterBind)
        )

        // Unauthorized account attempt is blocked at policy level AND cannot overwrite DataStore binding
        val intruderDecision = OwnerAccessPolicy.evaluate(
            currentUserUid = "intruder_uid_beta",
            currentUserEmail = "other@gmail.com",
            prefs = prefsAfterBind
        )
        assertEquals(
            OwnerAccessDecision.UnauthorizedBlocked(
                boundOwnerUid = "owner_uid_alpha",
                boundOwnerEmail = "sonuric315@gmail.com",
                attemptedUid = "intruder_uid_beta",
                attemptedEmail = "other@gmail.com"
            ),
            intruderDecision
        )

        val intruderOverwriteAttempt = store.bindOwnerIfUnbound("intruder_uid_beta", "other@gmail.com")
        assertFalse(intruderOverwriteAttempt)

        val finalPrefs = store.preferencesFlow.first()
        assertEquals("owner_uid_alpha", finalPrefs.boundOwnerUid)
        assertEquals("sonuric315@gmail.com", finalPrefs.boundOwnerEmail)
    }

    @Test
    fun `context wrapper unwrapping resolves host activity cleanly`() {
        val activityController = Robolectric.buildActivity(Activity::class.java)
        val activity = activityController.create().get()
        val wrappedOnce = ContextThemeWrapper(activity, android.R.style.Theme_DeviceDefault)
        val wrappedTwice = ContextThemeWrapper(wrappedOnce, android.R.style.Theme_DeviceDefault_Light)

        assertSame(activity, wrappedTwice.findActivity())
        assertEquals(null, (null as Context?).findActivity())
    }

    @Test
    fun `auth failure classifier differentiates cancellation, missing credentials, provider issues, and invalid tokens`() {
        val cancel = classifyAuthFailure(GetCredentialCancellationException("User dismissed bottom sheet"))
        assertTrue(cancel is AuthFailureKind.Cancelled)
        assertEquals("User dismissed bottom sheet", (cancel as AuthFailureKind.Cancelled).diagnostic)
        assertTrue(formatCancellationMessage("16: [28444] Developer console is not set up correctly").contains("28444"))
        assertTrue(formatCancellationMessage("").contains("Alternate One-Tap Sign-In"))

        val reauthMsg = formatCancellationMessage(
            diagnostic = "[16] Account reauth failed.",
            installedSha1 = "30:B7:4D:B3:80:8D:1A:E6:BA:B5:3E:0B:1D:7F:25:23:D4:C2:4E:79"
        )
        assertTrue(reauthMsg.contains("[16] Account reauth failed."))
        assertTrue(reauthMsg.contains("Installed APK SHA-1: 30:B7:4D:B3:80:8D:1A:E6:BA:B5:3E:0B:1D:7F:25:23:D4:C2:4E:79"))
        assertTrue(reauthMsg.contains("Firebase Console"))

        // Safe execution under Robolectric context (may return null in test APK without APK signatures)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val extractedSha1 = getInstalledSigningSha1(context)
        if (extractedSha1 != null) {
            assertTrue(extractedSha1.matches(Regex("([0-9A-F]{2}:){19}[0-9A-F]{2}")))
        }

        val noCred = classifyAuthFailure(NoCredentialException("No credentials available"))
        assertTrue(noCred is AuthFailureKind.NoCredential)
        assertTrue((noCred as AuthFailureKind.NoCredential).message.contains("SHA-1", ignoreCase = true))

        val providerErr = classifyAuthFailure(GetCredentialProviderConfigurationException("GMS missing"))
        assertTrue(providerErr is AuthFailureKind.ProviderUnavailable)

        val tokenErr = classifyAuthFailure(GoogleIdTokenParsingException(RuntimeException("malformed jwt")))
        assertTrue(tokenErr is AuthFailureKind.InvalidToken)
    }

    @Test
    fun `auth gate renders enabled google sign in and one tap buttons when auto sign in skipped after sign out`() {
        composeRule.setContent {
            BotulinumTheme(darkTheme = true) {
                AuthGateScreen(allowAutoSignIn = false, onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        composeRule.onNodeWithText("Sign in with Google (Owner Access)")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("google_onetap_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
    }

    @Test
    fun `unauthorized owner lock screen enforces strict rejection without rebind bypass`() {
        composeRule.setContent {
            BotulinumTheme(darkTheme = true) {
                UnauthorizedOwnerLockScreen(
                    boundEmail = "sonuric315@gmail.com",
                    attemptedEmail = "intruder@gmail.com",
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("unauthorized_owner_lock_card").assertIsDisplayed()
        composeRule.onNodeWithText("Unauthorized Account Blocked").assertIsDisplayed()
        composeRule.onNodeWithTag("lock_sign_out_button").assertIsDisplayed().assertIsEnabled()
        assertEquals(0, composeRule.onAllNodesWithTag("confirm_rebind_button").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Transfer Local Device Binding").fetchSemanticsNodes().size)
    }
}
