package com.example.data.checks

import com.example.domain.CheckRunner

data class CheckDescriptor(
    val id: String,
    val title: String,
    val summary: String,
    val runner: CheckRunner
)

object CheckRegistry {
    fun createDefaultDescriptors(): List<CheckDescriptor> = listOf(
        CheckDescriptor(
            id = "play_integrity",
            title = "Google Play Integrity",
            summary = "Checks Basic, Device, and Strong integrity verdicts",
            runner = PlayIntegrityCheck()
        ),
        CheckDescriptor(
            id = "developer_options",
            title = "Developer Options",
            summary = "Detects whether Android Developer options are enabled",
            runner = DeveloperOptionsCheck()
        ),
        CheckDescriptor(
            id = "usb_debugging",
            title = "USB & Wireless Debugging",
            summary = "Detects active ADB USB or wireless debugging",
            runner = UsbDebuggingCheck()
        ),
        CheckDescriptor(
            id = "root_access",
            title = "Root & Custom ROM",
            summary = "Best-effort scan for su binaries, Magisk/SuperSU, and test-keys",
            runner = RootCheck()
        ),
        CheckDescriptor(
            id = "mock_location",
            title = "Mock Location",
            summary = "Checks for active GPS spoofing or selected mock location app",
            runner = MockLocationCheck()
        ),
        CheckDescriptor(
            id = "vpn_active",
            title = "Active VPN Connection",
            summary = "Checks for an active VPN network transport",
            runner = VpnCheck()
        ),
        CheckDescriptor(
            id = "accessibility_services",
            title = "Accessibility Services",
            summary = "Flags third-party apps with accessibility screen access",
            runner = AccessibilityServicesCheck()
        ),
        CheckDescriptor(
            id = "overlay_apps",
            title = "Overlay Apps",
            summary = "Finds non-system apps allowed to draw over other apps",
            runner = OverlayAppsCheck()
        ),
        CheckDescriptor(
            id = "remote_control_apps",
            title = "Remote Control Apps",
            summary = "Detects AnyDesk, TeamViewer, RustDesk, AirDroid, and similar apps",
            runner = RemoteControlAppsCheck()
        ),
        CheckDescriptor(
            id = "sideloaded_apps",
            title = "Sideloaded Apps",
            summary = "Flags user apps installed outside Google Play or OEM stores",
            runner = SideloadedAppsCheck()
        ),
        CheckDescriptor(
            id = "system_update",
            title = "System & Play Services Updates",
            summary = "Checks Android security patch age and Google Play versions",
            runner = SystemUpdateCheck()
        ),
        CheckDescriptor(
            id = "screen_recording",
            title = "Screen Recording & Mirroring",
            summary = "Detects active screen capture virtual displays or Cast sessions",
            runner = ScreenRecordingCheck()
        )
    )

    fun createDefaultRunners(): List<CheckRunner> =
        createDefaultDescriptors().map { it.runner }
}
