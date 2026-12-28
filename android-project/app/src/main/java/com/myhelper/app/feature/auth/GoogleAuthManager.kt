package com.myhelper.app.feature.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.myhelper.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SignedInAccount(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String,
    val refreshToken: String
)

object GoogleAuthManager {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun signInWithGoogle(context: Context): Result<SignedInAccount> {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        val firebaseKey = BuildConfig.FIREBASE_API_KEY
        if (webClientId.isBlank() || firebaseKey.isBlank()) {
            return Result.failure(IllegalStateException("Google Sign-In is not configured in this build."))
        }

        return try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(context, request)
            val cred = result.credential
            if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return Result.failure(IllegalStateException("Unexpected credential type returned."))
            }

            val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
            val idToken = googleCred.idToken

            // Exchange Google ID token for Firebase Auth session
            val firebaseAccount = exchangeWithFirebase(firebaseKey, idToken, googleCred)
            Result.success(firebaseAccount)
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Sign-in cancelled."))
        } catch (e: GetCredentialException) {
            Result.failure(
                IllegalStateException(
                    e.errorMessage?.toString()?.take(180)
                        ?: "Google Sign-In needs this APK's SHA-1 fingerprint registered in Firebase Console."
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun exchangeWithFirebase(
        apiKey: String,
        googleIdToken: String,
        fallback: GoogleIdTokenCredential
    ): SignedInAccount = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("postBody", "id_token=$googleIdToken&providerId=google.com")
            put("requestUri", "http://localhost")
            put("returnIdpCredential", true)
            put("returnSecureToken", true)
        }
        val req = Request.Builder()
            .url("https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=$apiKey")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                // Keep Google account profile locally even if Firebase endpoint rejects IDP temporarily
                return@use SignedInAccount(
                    uid = fallback.id,
                    email = fallback.id,
                    displayName = fallback.displayName ?: fallback.id.substringBefore('@'),
                    photoUrl = fallback.profilePictureUri?.toString().orEmpty(),
                    refreshToken = ""
                )
            }
            val json = JSONObject(raw)
            SignedInAccount(
                uid = json.optString("localId", fallback.id),
                email = json.optString("email", fallback.id),
                displayName = json.optString("displayName", fallback.displayName ?: fallback.id.substringBefore('@')),
                photoUrl = json.optString("photoUrl", fallback.profilePictureUri?.toString().orEmpty()),
                refreshToken = json.optString("refreshToken", "")
            )
        }
    }

    suspend fun signOut(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
