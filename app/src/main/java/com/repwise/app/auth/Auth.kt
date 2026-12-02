package com.repwise.app.auth

import com.repwise.app.engine.tr

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.repwise.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Account(val email: String, val name: String?, val photoUrl: String?)

/** Remembers who is signed in on this phone. */
class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("account", Context.MODE_PRIVATE)
    private val _account = MutableStateFlow(load())
    val account: StateFlow<Account?> = _account.asStateFlow()

    /** True once the user chose "Continue without an account" (so the login screen isn't shown again). */
    private val _skipped = MutableStateFlow(prefs.getBoolean("skipped", false))
    val skipped: StateFlow<Boolean> = _skipped.asStateFlow()

    fun skip() {
        prefs.edit().putBoolean("skipped", true).apply()
        _skipped.value = true
    }

    private fun load(): Account? {
        val email = prefs.getString("email", null) ?: return null
        return Account(email, prefs.getString("name", null), prefs.getString("photo", null))
    }

    fun save(a: Account) {
        prefs.edit().putString("email", a.email).putString("name", a.name).putString("photo", a.photoUrl).apply()
        _account.value = a
    }

    /** The Ironcue account id (from the server). */
    var userId: String?
        get() = prefs.getString("userId", null)
        set(v) { prefs.edit().putString("userId", v).apply() }

    /** Ironcue server session (null if the server couldn't be reached at sign-in). Kept out of backups. */
    // Encrypted with a key that lives in the phone's Android Keystore (it can't be copied off the phone).
    // An older plain value is moved to the encrypted one the first time it's read.
    var sessionToken: String?
        get() {
            prefs.getString("session_enc", null)?.let { return TokenSeal.open(it) }
            val plain = prefs.getString("session", null) ?: return null
            TokenSeal.seal(plain)?.let { prefs.edit().putString("session_enc", it).remove("session").apply() }
            return plain
        }
        set(v) {
            val sealed = v?.let { TokenSeal.seal(it) }
            prefs.edit().apply {
                if (v == null) { remove("session_enc"); remove("session") }
                else if (sealed != null) { putString("session_enc", sealed); remove("session") }
                else putString("session", v) // Keystore unavailable on this phone: app-private storage only
            }.apply()
        }

    /** Sign out: back to the login screen. */
    fun clear() {
        prefs.edit().clear().apply()
        _account.value = null
        _skipped.value = false
    }
}

/** AES-256-GCM with a non-exportable Android Keystore key. */
internal object TokenSeal {
    private const val ALIAS = "ironcue_session_v1"

    private fun key(): javax.crypto.SecretKey? = runCatching {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? javax.crypto.SecretKey) ?: javax.crypto.KeyGenerator.getInstance(
            android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore",
        ).apply {
            init(
                android.security.keystore.KeyGenParameterSpec.Builder(
                    ALIAS, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build(),
            )
        }.generateKey()
    }.getOrNull()

    fun seal(text: String): String? = runCatching {
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, key() ?: return null)
        val out = c.iv + c.doFinal(text.toByteArray(Charsets.UTF_8))
        android.util.Base64.encodeToString(out, android.util.Base64.NO_WRAP)
    }.getOrNull()

    fun open(sealed: String): String? = runCatching {
        val raw = android.util.Base64.decode(sealed, android.util.Base64.NO_WRAP)
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.DECRYPT_MODE, key() ?: return null, javax.crypto.spec.GCMParameterSpec(128, raw, 0, 12))
        String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    }.getOrNull()
}

sealed interface SignInResult {
    data class Success(val account: Account, val idToken: String) : SignInResult
    data object Cancelled : SignInResult
    data class Failed(val message: String, val detail: String = message) : SignInResult
}

/**
 * Sign in with Google via Android Credential Manager.
 *
 * Setup (one time, see README): create an OAuth client of type "Web application" in Google Cloud
 * and paste its client ID into res/values/strings.xml → google_web_client_id. Also create an
 * "Android" OAuth client with this app's package name and your signing SHA-1.
 *
 * The ID token is sent once to api.ironcue.app, which verifies it with Google and returns an Ironcue
 * session. Workouts stay on the phone.
 */
object GoogleAuth {

    fun webClientId(context: Context): String = context.getString(R.string.google_web_client_id).trim()

    fun isConfigured(context: Context): Boolean = webClientId(context).isNotEmpty()

    /** [activityContext] must be an Activity so the Google sheet can be shown. */
    suspend fun signIn(activityContext: Context): SignInResult {
        val clientId = webClientId(activityContext)
        if (clientId.isEmpty()) {
            return SignInResult.Failed(
                tr("Google sign-in isn't connected yet: this build needs its Google client ID (see README, \"Google sign-in setup\"). ") +
                    tr("You can continue without an account for now and sign in later from Settings."),
            )
        }
        // 1) The "Sign in with Google" sheet. 2) If Google refuses it (e.g. "[16] Account reauth failed"),
        // the account-picker flow (GetGoogleIdOption), which some devices and accounts accept instead.
        val (first, refused) = attempt(activityContext, GetSignInWithGoogleOption.Builder(clientId).build())
        if (!refused) return first
        val picker = GetGoogleIdOption.Builder()
            .setServerClientId(clientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val (second, refusedAgain) = attempt(activityContext, picker)
        if (second is SignInResult.Success || second is SignInResult.Cancelled && !refusedAgain) return second
        val detail = listOf(first, second).mapNotNull { (it as? SignInResult.Failed)?.detail }.joinToString(" / ")
        val who = "${activityContext.packageName} · SHA-1 ${signingSha1s(activityContext).joinToString(" | ")}"
        return SignInResult.Failed(tr("Google didn't allow the sign-in ({0}). The app's Google setup needs a fix.", "$detail · $who"), detail)
    }

    /** The certificate fingerprints this installed copy is signed with: what Google compares with the Android OAuth clients. */
    fun signingSha1s(context: Context): List<String> = try {
        val pm = context.packageManager
        val certs: List<android.content.pm.Signature> = if (android.os.Build.VERSION.SDK_INT >= 28) {
            val info = pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            when {
                info == null -> emptyList()
                info.hasMultipleSigners() -> info.apkContentsSigners.toList()
                else -> info.signingCertificateHistory.toList().reversed()   // current signer first
            }
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES).signatures?.toList().orEmpty()
        }
        certs.map { sig ->
            java.security.MessageDigest.getInstance("SHA-1").digest(sig.toByteArray()).joinToString(":") { "%02X".format(it) }
        }
    } catch (e: Exception) {
        listOf("unknown (${e.javaClass.simpleName})")
    }

    /** Runs one Credential Manager request. The Boolean is true when Google refused rather than the user cancelling. */
    private suspend fun attempt(activityContext: Context, option: androidx.credentials.CredentialOption): Pair<SignInResult, Boolean> {
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val result = CredentialManager.create(activityContext).getCredential(activityContext, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val google = GoogleIdTokenCredential.createFrom(cred.data)
                SignInResult.Success(
                    Account(google.id, google.displayName, google.profilePictureUri?.toString()),
                    google.idToken,
                ) to false
            } else {
                SignInResult.Failed(tr("Unexpected sign-in response. Please try again."), "unexpected ${cred.type}") to true
            }
        } catch (e: GetCredentialCancellationException) {
            // Google also reports a refused sign-in as a "cancellation" (e.g. "[16] Account reauth failed").
            // Only a real tap on "cancel" stays silent.
            val msg = e.message.orEmpty()
            if (Regex("""\[\d+]""").containsMatchIn(msg) || msg.contains("reauth", ignoreCase = true)) {
                SignInResult.Failed(tr("Google didn't allow the sign-in ({0}). The app's Google setup needs a fix.", msg), msg) to true
            } else {
                SignInResult.Cancelled to false
            }
        } catch (e: NoCredentialException) {
            SignInResult.Failed(tr("No Google account found on this phone. Add one in Settings → Accounts."), "no credential: ${e.message}") to true
        } catch (e: GoogleIdTokenParsingException) {
            SignInResult.Failed(tr("Couldn't read the Google sign-in response. Try again."), "parse") to false
        } catch (e: GetCredentialException) {
            val detail = "${e.type}: ${e.message}"
            SignInResult.Failed(tr("Sign-in failed: {0}", e.message ?: e.type), detail) to true
        }
    }

    suspend fun signOut(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Clearing is best-effort; the local account is removed either way.
        }
    }
}
