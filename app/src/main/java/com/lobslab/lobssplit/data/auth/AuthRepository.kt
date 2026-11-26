package com.lobslab.lobssplit.data.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val isEmailVerified: Boolean
)

@Singleton
class AuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) {
    val currentUser: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.toAuthUser())
        }
        firebaseAuth.addAuthStateListener(listener)
        trySend(firebaseAuth.currentUser?.toAuthUser())
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    fun getCurrentUserSnapshot(): AuthUser? = firebaseAuth.currentUser?.toAuthUser()

    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> = runCatching {
        val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error("Usuário não retornado pelo Firebase Auth.")
        user.toAuthUser()
    }

    suspend fun registerWithEmail(email: String, password: String): Result<AuthUser> = runCatching {
        val result = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error("Falha ao criar usuário no Firebase Auth.")
        user.sendEmailVerification().await()
        user.toAuthUser()
    }

    suspend fun sendVerificationEmail(): Result<Unit> = runCatching {
        val user = firebaseAuth.currentUser ?: error("Nenhum usuário autenticado.")
        user.sendEmailVerification().await()
    }

    suspend fun reloadCurrentUser(): Result<AuthUser?> = runCatching {
        val user = firebaseAuth.currentUser ?: return@runCatching null
        user.reload().await()
        firebaseAuth.currentUser?.toAuthUser()
    }

    fun signOut() {
        firebaseAuth.signOut()
    }

    private fun FirebaseUser.toAuthUser(): AuthUser {
        val resolvedEmail = email.orEmpty()
        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: resolvedEmail.substringBefore("@").ifBlank { "Casal" }
        return AuthUser(
            uid = uid,
            email = resolvedEmail,
            displayName = resolvedName,
            isEmailVerified = isEmailVerified
        )
    }
}
