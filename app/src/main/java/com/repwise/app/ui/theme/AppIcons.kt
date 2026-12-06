package com.repwise.app.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.repwise.app.R
import com.repwise.app.engine.tr

/**
 * Alternate app icons (Account → Appearance). Each icon is a launcher alias in the manifest; exactly one is enabled.
 * Switching keeps the app running (DONT_KILL_APP); some launchers take a moment to show the new icon.
 */
object AppIcons {
    enum class Icon(val alias: String, private val labelEn: String, val preview: Int) {
        CLASSIC("IconClassic", "Classic", R.drawable.ic_logo_tile),
        MIDNIGHT("IconMidnight", "Midnight", R.drawable.ic_icon_preview_midnight),
        TEAL("IconTeal", "Teal", R.drawable.ic_icon_preview_teal),
        PURPLE("IconPurple", "Purple", R.drawable.ic_icon_preview_purple),
        SUNSET("IconSunset", "Sunset", R.drawable.ic_icon_preview_sunset);

        val label: String get() = tr(labelEn)
    }

    /** Aliases are declared under the code namespace, not the application id. */
    private fun component(context: Context, icon: Icon) = ComponentName(context.packageName, "com.repwise.app.${icon.alias}")

    fun current(context: Context): Icon {
        val pm = context.packageManager
        return Icon.entries.firstOrNull { icon ->
            when (pm.getComponentEnabledSetting(component(context, icon))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == Icon.CLASSIC // the manifest default
                else -> false
            }
        } ?: Icon.CLASSIC
    }

    fun set(context: Context, icon: Icon) {
        if (current(context) == icon) return
        val pm = context.packageManager
        // Turn the new one on first, so there's never a moment with no launcher entry.
        pm.setComponentEnabledSetting(component(context, icon), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        Icon.entries.filter { it != icon }.forEach {
            pm.setComponentEnabledSetting(component(context, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
