package com.neuroos.app

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Build

data class AppInfo(
    val label: CharSequence,
    val packageName: String,
    val icon: Drawable,
    val category: Int = -1
)

fun isDistracting(app: AppInfo): Boolean {
    // Android categories: 0=Game, 1=Audio, 2=Video, 3=Image, 4=Social, 5=News, 6=Maps, 7=Productivity
    val distractingCategories = setOf(0, 4, 5)
    return app.category in distractingCategories
}

fun getInstalledApps(context: Context): List<AppInfo> {
    val pm = context.packageManager
    val mainIntent = Intent(Intent.ACTION_MAIN, null)
    mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)

    val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
    return resolveInfos.map { resolveInfo ->
        val appInfo = resolveInfo.activityInfo.applicationInfo
        val category = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appInfo.category
        } else {
            -1
        }

        AppInfo(
            label = resolveInfo.loadLabel(pm),
            packageName = resolveInfo.activityInfo.packageName,
            icon = resolveInfo.loadIcon(pm),
            category = category
        )
    }.sortedBy { it.label.toString().lowercase() }
}

fun launchApp(context: Context, packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent != null) {
        context.startActivity(launchIntent)
    }
}
