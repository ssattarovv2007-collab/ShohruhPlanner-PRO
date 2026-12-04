package uz.shohruh.planner

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import java.time.LocalDate
import java.time.ZoneId

object Usage {
    // Bugungi ilova vaqti, daqiqada: paket -> daqiqa
    fun todayMinutes(ctx: Context): Map<String, Long> {
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        return usm.queryAndAggregateUsageStats(start, now)
            .mapValues { it.value.totalTimeInForeground / 60000 }
            .filterValues { it > 0 }
    }

    // Har kuni uchun jami telefon vaqti (o'zimizning ilovadan tashqari), daqiqada
    fun dailyMinutes(ctx: Context, days: List<String>): List<Pair<String, Long>> {
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val zone = ZoneId.systemDefault()
        return days.map { d ->
            val date = LocalDate.parse(d)
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis())
            val sum = usm.queryAndAggregateUsageStats(start, end)
                .filterKeys { it != ctx.packageName }
                .values.sumOf { it.totalTimeInForeground } / 60000
            d.substring(5) to sum
        }
    }

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        return ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    fun blockerEnabled(ctx: Context): Boolean {
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains(ComponentName(ctx, BlockerService::class.java).flattenToString())
    }

    // Ishga tushadigan ilovalar: (paket, nomi)
    fun launchableApps(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != ctx.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }
}
