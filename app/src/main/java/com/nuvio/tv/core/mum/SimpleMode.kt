package com.nuvio.tv.core.mum

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Noble fork: whether the profile on screen uses simple mode (Mum mode). */
val LocalSimpleMode = staticCompositionLocalOf { false }

/**
 * Noble fork: Mum mode. Simple mode is switched on per profile and kept on this TV only: bigger tiles, a thick
 * coloured focus border, no side menu and no profile switching, and Back always leads home. Holding Back for about
 * three seconds opens Settings, the one way out for whoever looks after the TV.
 */
object SimpleMode {
    private const val PREFS = "noble_simple_mode"
    private const val KEY_PROFILES = "profiles"
    private const val KEY_OPEN_ON_BOOT = "open_on_boot"

    @Volatile private var prefs: SharedPreferences? = null
    private val _profiles = MutableStateFlow<Set<Int>>(emptySet())
    val profiles: StateFlow<Set<Int>> = _profiles.asStateFlow()

    private val _escape = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Fires when Back has been held long enough to open Settings in simple mode. */
    val escape: SharedFlow<Unit> = _escape.asSharedFlow()

    /** The profile on screen, kept up to date by MainActivity so key handling outside Compose can read it. */
    @Volatile var activeProfileId: Int = -1

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _profiles.value = p.getStringSet(KEY_PROFILES, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun isOn(profileId: Int): Boolean = profileId in _profiles.value

    val isActive: Boolean get() = isOn(activeProfileId)

    fun set(profileId: Int, on: Boolean) {
        val next = if (on) _profiles.value + profileId else _profiles.value - profileId
        _profiles.value = next
        prefs?.edit()?.putStringSet(KEY_PROFILES, next.map { it.toString() }.toSet())?.apply()
    }

    fun requestEscape() {
        _escape.tryEmit(Unit)
    }

    var openOnBoot: Boolean
        get() = prefs?.getBoolean(KEY_OPEN_ON_BOOT, false) ?: false
        set(value) {
            prefs?.edit()?.putBoolean(KEY_OPEN_ON_BOOT, value)?.apply()
        }
}
