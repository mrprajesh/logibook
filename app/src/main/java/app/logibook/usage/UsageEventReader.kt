package app.logibook.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process

/** Thin wrapper over [UsageStatsManager]; everything it reads stays in-process. */
class UsageEventReader(private val context: Context) {

    private val usageStats = context.getSystemService(UsageStatsManager::class.java)

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun readEvents(begin: Long, end: Long): List<RawEvent> {
        val events = usageStats.queryEvents(begin, end) ?: return emptyList()
        val out = ArrayList<RawEvent>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val type = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> RawEvent.Type.FOREGROUND
                UsageEvents.Event.ACTIVITY_PAUSED -> RawEvent.Type.BACKGROUND
                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN -> RawEvent.Type.SCREEN_OFF
                UsageEvents.Event.DEVICE_SHUTDOWN -> RawEvent.Type.SHUTDOWN
                UsageEvents.Event.KEYGUARD_HIDDEN -> RawEvent.Type.UNLOCK
                else -> continue
            }
            out += RawEvent(e.packageName, e.className.orEmpty(), e.timeStamp, type)
        }
        return out
    }

    /** The default launcher; its time is "between apps", not app usage. */
    fun launcherPackages(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val pkg = context.packageManager
            .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        // "android" means the chooser is shown because no default is set.
        return setOfNotNull(pkg?.takeIf { it != "android" })
    }
}
