package com.deseneplay.domain.models

/**
 * One viewer on this device. The app has no server and no account: a profile is
 * just a name and an avatar, and it lives only in the local database.
 */
data class ViewerProfile(
    val id: String,
    val name: String,
    val avatarIndex: Int,
    val kids: Boolean,
) {
    /** Letter drawn in text-only spots. */
    val initial: String get() = name.trim().take(1).uppercase()
}
