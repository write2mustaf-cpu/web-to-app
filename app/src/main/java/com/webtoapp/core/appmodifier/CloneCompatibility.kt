package com.webtoapp.core.appmodifier

import android.os.Build
import java.util.Locale

enum class CloneStrategy {
    FULL,
    IDENTITY_ONLY
}

enum class CloneInstallRoute {
    IN_APP_INSTALLER,
    SYSTEM_FILE_MANAGER
}

enum class CloneCompatWarning {
    UNKNOWN_SOURCES_REQUIRED,
    VENDOR_INSTALL_GUARD,
    RESTRICTED_SETTINGS,
    SIDELOAD_HARDENING
}

data class CloneEnvironment(
    val sdkInt: Int,
    val manufacturer: String,
    val brand: String,
    val model: String
) {

    val isMiui: Boolean
        get() = isAnyOf("xiaomi", "redmi", "poco")

    val isEmui: Boolean
        get() = isAnyOf("huawei", "honor")

    val isColorOs: Boolean
        get() = isAnyOf("oppo", "realme", "oneplus")

    val isVivo: Boolean
        get() = isAnyOf("vivo", "iqoo")

    val hasVendorInstallGuard: Boolean
        get() = isMiui || isEmui || isColorOs || isVivo

    private fun isAnyOf(vararg tokens: String): Boolean {
        val haystack = "${manufacturer.lowercase(Locale.US)} ${brand.lowercase(Locale.US)}"
        return tokens.any { haystack.contains(it) }
    }
}

data class CloneCompatibilityPlan(
    val environment: CloneEnvironment,
    val strategies: List<CloneStrategy>,
    val installRoute: CloneInstallRoute,
    val warnings: List<CloneCompatWarning>
)

object CloneCompatibility {

    fun environment(
        sdkInt: Int = Build.VERSION.SDK_INT,
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty(),
        model: String = Build.MODEL.orEmpty()
    ): CloneEnvironment = CloneEnvironment(
        sdkInt = sdkInt,
        manufacturer = manufacturer,
        brand = brand,
        model = model
    )

    fun plan(
        hasEnhancements: Boolean,
        canInstallInApp: Boolean,
        environment: CloneEnvironment = environment()
    ): CloneCompatibilityPlan = CloneCompatibilityPlan(
        environment = environment,
        strategies = strategies(hasEnhancements),
        installRoute = if (canInstallInApp) {
            CloneInstallRoute.IN_APP_INSTALLER
        } else {
            CloneInstallRoute.SYSTEM_FILE_MANAGER
        },
        warnings = warnings(environment, canInstallInApp)
    )

    fun strategies(hasEnhancements: Boolean): List<CloneStrategy> =
        if (hasEnhancements) {
            listOf(CloneStrategy.FULL, CloneStrategy.IDENTITY_ONLY)
        } else {
            listOf(CloneStrategy.IDENTITY_ONLY)
        }

    fun warnings(environment: CloneEnvironment, canInstallInApp: Boolean): List<CloneCompatWarning> {
        val warnings = mutableListOf<CloneCompatWarning>()
        if (!canInstallInApp) warnings += CloneCompatWarning.UNKNOWN_SOURCES_REQUIRED
        if (environment.hasVendorInstallGuard) warnings += CloneCompatWarning.VENDOR_INSTALL_GUARD
        if (environment.sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            warnings += CloneCompatWarning.RESTRICTED_SETTINGS
        }
        if (environment.sdkInt >= Build.VERSION_CODES.R) {
            warnings += CloneCompatWarning.SIDELOAD_HARDENING
        }
        return warnings
    }
}
