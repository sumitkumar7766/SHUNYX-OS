package com.shunyx.os.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.shunyx.os.domain.model.DiscoveryResult
import com.shunyx.os.domain.model.InstalledAppInfo
import com.shunyx.os.domain.model.PackageVisibilityStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

interface ApplicationDiscoveryRepository {
    val discoveryFlow: StateFlow<DiscoveryResult>
    suspend fun refreshInstalledApps(force: Boolean = false)
    fun isPackageInstalledAndEnabled(packageName: String): Boolean
    fun getAppIcon(packageName: String): Drawable?
}

class AndroidApplicationDiscoveryRepository(
    context: Context
) : ApplicationDiscoveryRepository {

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val selfPackageName = appContext.packageName
    private val iconCache = LruCache<String, Drawable>(128)

    private val _discoveryFlow = MutableStateFlow(DiscoveryResult())
    override val discoveryFlow: StateFlow<DiscoveryResult> = _discoveryFlow.asStateFlow()

    @Volatile
    private var hasLoadedOnce = false

    override suspend fun refreshInstalledApps(force: Boolean) {
        if (hasLoadedOnce && !force) return
        val result = withContext(Dispatchers.IO) {
            queryLaunchableApps()
        }
        hasLoadedOnce = true
        _discoveryFlow.value = result
    }

    override fun isPackageInstalledAndEnabled(packageName: String): Boolean {
        return runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            appInfo.enabled && packageManager.getLaunchIntentForPackage(packageName) != null
        }.getOrDefault(false)
    }

    override fun getAppIcon(packageName: String): Drawable? {
        iconCache.get(packageName)?.let { return it }
        val loaded = runCatching {
            packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        iconCache.put(packageName, loaded)
        return loaded
    }

    private fun queryLaunchableApps(): DiscoveryResult {
        return try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(launcherIntent, 0)
            }

            val seenPackages = HashSet<String>(resolveInfos.size)
            val discovered = ArrayList<InstalledAppInfo>(resolveInfos.size)

            for (info in resolveInfos) {
                val activityInfo = info.activityInfo ?: continue
                val pkg = activityInfo.packageName ?: continue
                if (pkg == selfPackageName || !seenPackages.add(pkg)) continue

                val appInfo = activityInfo.applicationInfo
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val label = runCatching {
                    info.loadLabel(packageManager).toString().trim()
                }.getOrDefault(pkg).ifEmpty { pkg }

                discovered.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        appName = label,
                        isSystemApp = isSystem,
                        isLaunchable = true,
                        isEnabled = appInfo.enabled
                    )
                )
            }

            discovered.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.appName })

            val visibility = if (discovered.isEmpty()) {
                PackageVisibilityStatus.RESTRICTED_OR_EMPTY
            } else {
                PackageVisibilityStatus.OK
            }

            DiscoveryResult(
                apps = discovered,
                visibilityStatus = visibility,
                errorMessage = if (visibility == PackageVisibilityStatus.RESTRICTED_OR_EMPTY) {
                    "No launchable external applications reported by Android package visibility."
                } else {
                    null
                }
            )
        } catch (e: SecurityException) {
            DiscoveryResult(
                apps = emptyList(),
                visibilityStatus = PackageVisibilityStatus.RESTRICTED_OR_EMPTY,
                errorMessage = "Package discovery restricted by Android OS permissions."
            )
        } catch (e: Exception) {
            DiscoveryResult(
                apps = emptyList(),
                visibilityStatus = PackageVisibilityStatus.RESTRICTED_OR_EMPTY,
                errorMessage = "Unable to query installed applications."
            )
        }
    }
}
