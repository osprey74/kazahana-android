package com.kazahana.app.ui.common

import androidx.compose.runtime.compositionLocalOf

/**
 * Opens the composer with the given hashtag already typed in.
 *
 * Hashtags are rendered deep inside post text, DM bubbles and profile bios, so the
 * action travels as a composition local instead of a parameter on every screen that
 * draws rich text. The navigation host provides it; the default is a no-op so
 * previews and tests need no setup.
 */
val LocalPostWithHashtag = compositionLocalOf<(String) -> Unit> { {} }
