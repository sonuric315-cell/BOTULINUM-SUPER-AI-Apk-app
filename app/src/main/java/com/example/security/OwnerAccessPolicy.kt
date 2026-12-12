package com.example.security

import com.example.data.local.PlatformPreferences

sealed interface OwnerAccessDecision {
    data object LoadingPreferences : OwnerAccessDecision
    data object Unauthenticated : OwnerAccessDecision
    data class NeedsInitialBinding(val uid: String, val email: String) : OwnerAccessDecision
    data class AuthorizedOwner(val uid: String, val email: String) : OwnerAccessDecision
    data class UnauthorizedBlocked(
        val boundOwnerUid: String,
        val boundOwnerEmail: String,
        val attemptedUid: String,
        val attemptedEmail: String
    ) : OwnerAccessDecision
}

object OwnerAccessPolicy {

    fun evaluate(
        currentUserUid: String?,
        currentUserEmail: String?,
        prefs: PlatformPreferences?
    ): OwnerAccessDecision {
        if (prefs == null) {
            return OwnerAccessDecision.LoadingPreferences
        }
        if (currentUserUid.isNullOrBlank()) {
            return OwnerAccessDecision.Unauthenticated
        }
        val email = currentUserEmail.orEmpty()
        val boundUid = prefs.boundOwnerUid
        return when {
            boundUid.isBlank() -> OwnerAccessDecision.NeedsInitialBinding(
                uid = currentUserUid,
                email = email
            )
            boundUid == currentUserUid -> OwnerAccessDecision.AuthorizedOwner(
                uid = currentUserUid,
                email = email
            )
            else -> OwnerAccessDecision.UnauthorizedBlocked(
                boundOwnerUid = boundUid,
                boundOwnerEmail = prefs.boundOwnerEmail,
                attemptedUid = currentUserUid,
                attemptedEmail = email
            )
        }
    }
}
