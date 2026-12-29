package com.aftab234.yakitate.ui.components

import androidx.annotation.DrawableRes
import com.aftab234.yakitate.R
import com.aftab234.yakitate.domain.wellness.CompanionOutfit

@DrawableRes
fun CompanionOutfit.avatarRes(): Int = when (this) {
    CompanionOutfit.CLASSIC -> R.drawable.mascot_avatar
    CompanionOutfit.NEW_YEAR -> R.drawable.mascot_avatar_new_year
    CompanionOutfit.CHRISTMAS -> R.drawable.mascot_avatar_christmas
    CompanionOutfit.BOLOGNA_AUTUMN -> R.drawable.mascot_avatar_bologna_autumn
    CompanionOutfit.MATCHA_SPRING -> R.drawable.mascot_avatar_matcha_spring
    CompanionOutfit.STARLIGHT -> R.drawable.mascot_avatar_starlight
}
