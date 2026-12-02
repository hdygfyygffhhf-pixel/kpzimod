package com.example.kpzi

import com.example.kpzi.ui.i18n.AppLanguage

/** The stages the existing launch waits for. Optional background refreshes do not block launch. */
internal enum class SplashStartupPhase {
    READING_SETTINGS,
    READING_LOGS,
    RESTORING_PLAYTIME,
    READING_BACKUPS,
    READY,
}

internal data class SplashStartupState(
    val phase: SplashStartupPhase = SplashStartupPhase.READING_SETTINGS,
    val language: AppLanguage? = null,
    val minimumDisplayElapsed: Boolean = false,
) {
    val visible: Boolean get() = phase != SplashStartupPhase.READY || !minimumDisplayElapsed
    val progress: Float get() = phase.ordinal.toFloat() / SplashStartupPhase.READY.ordinal
}
