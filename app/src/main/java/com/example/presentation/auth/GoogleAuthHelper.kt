package com.example.presentation.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"

    fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        addAuthStateListener(listener)
        awaitClose { removeAuthStateListener(listener) }
    }

    suspend fun attemptAutoSignIn(
        context: Context,
        onLoading: (Boolean) -> Unit = {},
        onError: (String?) -> Unit = {}
    ) {
        if (Firebase.auth.currentUser != null) return
        val webClientId = runCatching { context.getString(R.string.default_web_client_id) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return

        onLoading(true)
        try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(context = context, request = request)
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(cred.data)
                val firebaseCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                Firebase.auth.signInWithCredential(firebaseCredential).await()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: NoCredentialException) {
            // No previously authorized account — wait for explicit Google Sign-In tap.
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auto sign-in cancelled by user", e)
        } catch (e: Exception) {
            Log.w(TAG, "Silent auto sign-in skipped", e)
            onError(null)
        } finally {
            onLoading(false)
        }
    }

    suspend fun onGoogleSignInClicked(
        context: Context,
        onLoading: (Boolean) -> Unit,
        onError: (String?) -> Unit
    ) {
        val webClientId = runCatching { context.getString(R.string.default_web_client_id) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        if (webClientId == null) {
            onError("إعدادات Google Sign-In غير مكتملة (default_web_client_id مفقود).")
            return
        }

        onLoading(true)
        onError(null)
        try {
            val credentialManager = CredentialManager.create(context)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = credentialManager.getCredential(context = context, request = request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                Firebase.auth.signInWithCredential(firebaseCredential).await()
            } else {
                onError("تعذر قراءة بيانات حساب جوجل. يرجى المحاولة مرة أخرى.")
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "User cancelled Google Sign-In", e)
            onError(
                "لم يكتمل تسجيل الدخول عبر جوجل. إذا أُغلقت نافذة جوجل تلقائياً، فتأكد من تسجيل بصمة SHA-1 لتوقيع التطبيق في Firebase."
            )
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google accounts available", e)
            onError("لم يتم العثور على حساب جوجل مفعّل على الجهاز. أضف حساب جوجل ثم أعد المحاولة.")
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onError(
                "فشل تسجيل الدخول عبر جوجل: ${e.localizedMessage ?: "تأكد من الاتصال بالإنترنت وإعدادات بصمة التطبيق"}"
            )
        } finally {
            onLoading(false)
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching {
                val credentialManager = CredentialManager.create(context)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
            runCatching {
                Firebase.auth.signOut()
            }
        }
    }
}
