package com.deseneplay.domain.models

/**
 * The rules every profile must pass. Pure Kotlin, so the creation form and the
 * repository agree on what a valid name or avatar is.
 */
object ProfileRules {

    const val MaxNameLength = 24
    const val MaxProfiles = 6
    const val AvatarCount = 6

    fun isNameValid(name: String): Boolean = name.trim().length in 1..MaxNameLength

    fun isAvatarValid(avatarIndex: Int): Boolean = avatarIndex in 0 until AvatarCount
}
