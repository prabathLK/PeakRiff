package com.prabath.peakriff.core.ui.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.ui.R

enum class TopLevelDestination(
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(
        labelRes = R.string.nav_home,
        selectedIcon = PeakRiffIcons.HomeFilled,
        unselectedIcon = PeakRiffIcons.HomeOutlined,
    ),
    EXPLORE(
        labelRes = R.string.nav_explore,
        selectedIcon = PeakRiffIcons.ExploreFilled,
        unselectedIcon = PeakRiffIcons.ExploreOutlined,
    ),
    LIBRARY(
        labelRes = R.string.nav_library,
        selectedIcon = PeakRiffIcons.LibraryFilled,
        unselectedIcon = PeakRiffIcons.LibraryOutlined,
    ),
    SETTINGS(
        labelRes = R.string.nav_settings,
        selectedIcon = PeakRiffIcons.SettingsFilled,
        unselectedIcon = PeakRiffIcons.SettingsOutlined,
    ),
}
