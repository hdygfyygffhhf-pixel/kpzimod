package com.example.kpzi.ui.coop

import androidx.annotation.DrawableRes
import com.example.R

// Keep the order stable so each room ID retains its artwork across refreshes.
private val roomCovers = intArrayOf(
    R.drawable.lobby_cover_00, R.drawable.lobby_cover_01, R.drawable.lobby_cover_02, R.drawable.lobby_cover_03, R.drawable.lobby_cover_04, R.drawable.lobby_cover_05,
    R.drawable.lobby_cover_10, R.drawable.lobby_cover_11, R.drawable.lobby_cover_12, R.drawable.lobby_cover_13, R.drawable.lobby_cover_14, R.drawable.lobby_cover_15,
    R.drawable.lobby_cover_20, R.drawable.lobby_cover_21, R.drawable.lobby_cover_22, R.drawable.lobby_cover_23, R.drawable.lobby_cover_24, R.drawable.lobby_cover_25,
    R.drawable.lobby_cover_30, R.drawable.lobby_cover_31, R.drawable.lobby_cover_32, R.drawable.lobby_cover_33, R.drawable.lobby_cover_34, R.drawable.lobby_cover_35,
    R.drawable.lobby_cover_40, R.drawable.lobby_cover_41, R.drawable.lobby_cover_42, R.drawable.lobby_cover_43, R.drawable.lobby_cover_44, R.drawable.lobby_cover_45,
    R.drawable.lobby_cover_50, R.drawable.lobby_cover_51, R.drawable.lobby_cover_52, R.drawable.lobby_cover_53, R.drawable.lobby_cover_54, R.drawable.lobby_cover_55,
)

@DrawableRes
internal fun roomCover(roomId: String): Int = roomCovers[Math.floorMod(roomId.hashCode(), roomCovers.size)]
