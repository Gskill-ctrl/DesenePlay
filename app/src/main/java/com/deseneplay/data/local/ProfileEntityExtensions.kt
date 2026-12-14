package com.deseneplay.data.local

import com.deseneplay.data.local.entities.ProfileEntity
import com.deseneplay.domain.models.ViewerProfile

/** Room row → domain profile. */
fun ProfileEntity.toDomain(): ViewerProfile = ViewerProfile(
    id = id,
    name = name,
    avatarIndex = avatarIndex,
    kids = kids,
)
