package com.devminton.club.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration

/** Tablet-class device: navigation rail instead of a bottom bar, rotation allowed. */
const val TABLET_MIN_SW_DP = 600

@Composable
@ReadOnlyComposable
fun isTablet(): Boolean = LocalConfiguration.current.smallestScreenWidthDp >= TABLET_MIN_SW_DP

/** Wide enough for side-by-side panes (tablet in landscape). */
@Composable
@ReadOnlyComposable
fun isWide(): Boolean = LocalConfiguration.current.screenWidthDp >= 840
