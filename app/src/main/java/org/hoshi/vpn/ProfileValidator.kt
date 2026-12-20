package org.hoshi.vpn

import java.nio.charset.StandardCharsets

/**
 * Pure validation boundary shared by profile persistence and tests.
 * The caller supplies the pinned sing-box parser, keeping this class JVM-testable.
 */
internal object ProfileValidator {
    const val MAX_PROFILE_BYTES = 1024 * 1024

    fun validate(config: String, checkConfig: (String) -> Unit) {
        require(config.isNotBlank()) { "Profile is empty" }
        require(config.toByteArray(StandardCharsets.UTF_8).size <= MAX_PROFILE_BYTES) {
            "Profile exceeds the 1 MiB safety limit"
        }
        checkConfig(config)
    }
}
