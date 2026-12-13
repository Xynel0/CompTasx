package com.example.comptasx.data

import com.example.comptasx.model.PRIVATE_LIST_ID
import com.example.comptasx.model.PRIVATE_LIST_TITLE
import com.example.comptasx.model.UserProfile
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private fun syntheticEmail(normalizedUsername: String): String =
        "$normalizedUsername@comptasx.local"

    suspend fun getActiveProfile(): UserProfile? {
        val user = auth.currentUser ?: return null
        val snap = firestore.collection("users").document(user.uid).get().await()
        return snap.toObject(UserProfile::class.java)?.copy(uid = user.uid)
    }

    suspend fun signUpWithUsernameAndPassword(
        rawUsername: String,
        password: String
    ): Result<UserProfile> {
        val clean = rawUsername.trim()
        val key = clean.lowercase()
        if (key.length < 3 || !key.matches(Regex("^[a-z0-9._-]+$"))) {
            return Result.failure(
                IllegalArgumentException("Use ao menos 3 caracteres (letras, números, ., _ ou -)")
            )
        }
        if (password.length < 6) {
            return Result.failure(
                IllegalArgumentException("A senha deve ter ao menos 6 caracteres")
            )
        }

        return try {
            val authResult = auth.createUserWithEmailAndPassword(syntheticEmail(key), password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Falha ao criar sessão"))

            val now = System.currentTimeMillis()
            val usernameRef = firestore.collection("usernames").document(key)
            val userRef = firestore.collection("users").document(user.uid)
            val defaultListRef = userRef.collection("lists").document()
            val privateListRef = userRef.collection("lists").document(PRIVATE_LIST_ID)
            val profile = UserProfile(
                uid = user.uid,
                username = clean,
                normalizedUsername = key,
                createdAt = now
            )

            try {
                firestore.runTransaction { tx ->
                    val currentUsername = tx.get(usernameRef)
                    if (currentUsername.exists()) {
                        throw IllegalStateException("Nome de usuário já está em uso")
                    }
                    tx.set(usernameRef, mapOf("uid" to user.uid, "username" to clean))
                    tx.set(userRef, profile)
                    tx.set(
                        defaultListRef,
                        mapOf(
                            "id" to defaultListRef.id,
                            "title" to "Geral",
                            "createdAt" to now
                        )
                    )
                    tx.set(
                        privateListRef,
                        mapOf(
                            "id" to PRIVATE_LIST_ID,
                            "title" to PRIVATE_LIST_TITLE,
                            "createdAt" to now + 1,
                            "privateList" to true
                        )
                    )
                }.await()
            } catch (txError: Exception) {
                user.delete().await()
                throw txError
            }

            Result.success(profile)
        } catch (e: FirebaseAuthUserCollisionException) {
            Result.failure(IllegalStateException("Nome de usuário já está em uso"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loginWithUsernameAndPassword(
        rawUsername: String,
        password: String
    ): Result<UserProfile> {
        val clean = rawUsername.trim()
        val key = clean.lowercase()
        if (key.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe o nome de usuário"))
        }
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Informe a senha"))
        }

        return try {
            val authResult = auth.signInWithEmailAndPassword(syntheticEmail(key), password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Falha na autenticação"))

            val userSnap = firestore.collection("users").document(user.uid).get().await()
            val profile = userSnap.toObject(UserProfile::class.java)?.copy(uid = user.uid)
                ?: UserProfile(uid = user.uid, username = clean, normalizedUsername = key)

            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Usuário ou senha inválidos"))
        }
    }

    suspend fun deleteAccount(uid: String, password: String): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sessão não encontrada"))
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe sua senha para confirmar"))
        }

        val targetUid = uid.ifBlank { user.uid }

        return try {
            val userRef = firestore.collection("users").document(targetUid)
            val userSnap = userRef.get().await()
            val normalizedKey = userSnap.getString("normalizedUsername")
                ?.trim()
                ?.lowercase()
                ?.ifBlank { null }
                ?: user.email?.substringBefore("@")?.trim()?.lowercase()?.ifBlank { null }

            val email = user.email
                ?: normalizedKey?.let(::syntheticEmail)
                ?: return Result.failure(IllegalStateException("Não foi possível identificar a conta"))

            val credential = EmailAuthProvider.getCredential(email, password)
            user.reauthenticate(credential).await()

            val listsSnap = userRef.collection("lists").get().await()
            for (listDoc in listsSnap.documents) {
                val tasksSnap = listDoc.reference.collection("tasks").get().await()
                for (taskDoc in tasksSnap.documents) {
                    taskDoc.reference.delete().await()
                }
                listDoc.reference.delete().await()
            }

            try {
                val catsSnap = userRef.collection("categories").get().await()
                for (catDoc in catsSnap.documents) {
                    catDoc.reference.delete().await()
                }
            } catch (_: Exception) {
            }

            if (normalizedKey != null) {
                try {
                    firestore.collection("usernames").document(normalizedKey).delete().await()
                } catch (_: Exception) {
                }
            }
            userRef.delete().await()
            user.delete().await()
            auth.signOut()
            Result.success(Unit)
        } catch (e: com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
            Result.failure(IllegalArgumentException("Senha incorreta"))
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("Confirme sua senha novamente para excluir a conta")
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        auth.signOut()
    }
}