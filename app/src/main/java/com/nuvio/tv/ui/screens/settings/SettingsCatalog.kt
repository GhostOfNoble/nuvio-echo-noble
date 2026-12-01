package com.nuvio.tv.ui.screens.settings

internal enum class SettingsRailGroup {
    YOU,
    WATCH,
    LOOK,
    SERVICES,
    SYSTEM
}

internal enum class SettingsCategory(val group: SettingsRailGroup) {
    // Noble fork (1 Dec): the usual TV settings order. Who's watching first, then watching, then the look,
    // connected services, and the system (Accessibility, Advanced, About) last, as on Google TV.
    ACCOUNT(SettingsRailGroup.YOU),
    PROFILES(SettingsRailGroup.YOU),
    PLAYBACK(SettingsRailGroup.WATCH),
    NOBLE(SettingsRailGroup.WATCH),
    CONTENT_DISCOVERY(SettingsRailGroup.WATCH),
    APPEARANCE(SettingsRailGroup.LOOK),
    LAYOUT(SettingsRailGroup.LOOK),
    TRACKING(SettingsRailGroup.SERVICES),
    INTEGRATION(SettingsRailGroup.SERVICES),
    ACCESSIBILITY(SettingsRailGroup.SYSTEM),
    ADVANCED(SettingsRailGroup.SYSTEM),
    ABOUT(SettingsRailGroup.SYSTEM),
    DEBUG(SettingsRailGroup.SYSTEM),
    EXPERIENCE(SettingsRailGroup.SYSTEM)
}

internal fun visibleSettingsCategories(
    isPrimaryProfile: Boolean,
    isEssentialMode: Boolean,
    isDebugBuild: Boolean
): List<SettingsCategory> = SettingsCategory.entries.filter { category ->
    when (category) {
        SettingsCategory.ACCOUNT,
        SettingsCategory.PROFILES -> isPrimaryProfile
        SettingsCategory.DEBUG -> isDebugBuild && !isEssentialMode
        SettingsCategory.EXPERIENCE -> false
        else -> true
    }
}

internal fun List<SettingsCategory>.startsNewGroup(index: Int): Boolean =
    index > 0 && this[index - 1].group != this[index].group
