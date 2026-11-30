package com.shunyx.os.data.apps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.shunyx.os.service.CyberOverlayService
import java.util.concurrent.ConcurrentHashMap

sealed interface LaunchOutcome {
    data object Launched : LaunchOutcome
    data object NotInstalled : LaunchOutcome
    data object AppDisabled : LaunchOutcome
    data object NoLaunchActivity : LaunchOutcome
    data class Failed(val reason: String) : LaunchOutcome
}

interface AppLaunchManager {
    fun launchApp(packageName: String): LaunchOutcome
}

class AndroidAppLaunchManager(
    context: Context
) : AppLaunchManager {

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val launchIntentCache = ConcurrentHashMap<String, Intent>()

    override fun launchApp(packageName: String): LaunchOutcome {
        val cachedIntent = launchIntentCache[packageName]
        if (cachedIntent != null) {
            return try {
                CyberOverlayService.start(appContext, packageName)
                appContext.startActivity(Intent(cachedIntent))
                LaunchOutcome.Launched
            } catch (_: ActivityNotFoundException) {
                launchIntentCache.remove(packageName)
                LaunchOutcome.NoLaunchActivity
            } catch (_: SecurityException) {
                LaunchOutcome.Failed("Security exception while starting activity.")
            }
        }
        val appInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            return LaunchOutcome.NotInstalled
        } catch (_: SecurityException) {
            return LaunchOutcome.Failed("Package visibility restricted by OS.")
        }

        if (!appInfo.enabled) {
            return LaunchOutcome.AppDisabled
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: return LaunchOutcome.NoLaunchActivity

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        launchIntentCache[packageName] = Intent(launchIntent)

        return try {
            CyberOverlayService.start(appContext, packageName)
            appContext.startActivity(launchIntent)
            LaunchOutcome.Launched
        } catch (_: ActivityNotFoundException) {
            LaunchOutcome.NoLaunchActivity
        } catch (_: SecurityException) {
            LaunchOutcome.Failed("Security exception while starting activity.")
        } catch (e: Exception) {
            LaunchOutcome.Failed(e.message ?: "Unable to launch application.")
        }
    }
}
