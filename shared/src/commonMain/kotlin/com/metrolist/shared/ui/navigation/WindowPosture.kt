package com.metrolist.shared.ui.navigation

import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

val LocalPlatformWindowPosture = compositionLocalOf<Posture?> { null }

@Composable
fun currentWindowPosture(): Posture = LocalPlatformWindowPosture.current ?: currentWindowAdaptiveInfoV2().windowPosture
