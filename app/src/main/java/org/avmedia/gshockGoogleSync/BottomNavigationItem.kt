package org.avmedia.gshockGoogleSync

import org.avmedia.gshockGoogleSync.ui.common.Sym

import androidx.compose.ui.res.vectorResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import org.avmedia.gshockGoogleSync.ui.common.LocalWatchFeatureManager
import org.avmedia.gshockGoogleSync.utils.Utils

data class BottomNavigationItem(
    val label: String = "",
    val icon: ImageVector = Icons.Filled.Home,
    val selectedIcon: ImageVector = icon,
    val route: String = "",
) {
    @Composable
    fun bottomNavigationItems(): List<BottomNavigationItem> {
        val watchFeatureManager = LocalWatchFeatureManager.current

        val baseItems = mutableListOf(
            BottomNavigationItem(
                label = Utils.shortenString(
                    stringResource(R.string.time), 8
                ),
                icon = ImageVector.vectorResource(R.drawable.sym_schedule_f),
                selectedIcon = ImageVector.vectorResource(R.drawable.sym_schedule_f),
                route = Screens.Time.route
            )
        )

        if (watchFeatureManager.isFeatureSupported("time.step_counter")) {
            baseItems.add(
                BottomNavigationItem(
                    label = Utils.shortenString(
                        stringResource(R.string.health), 8
                    ),
                    icon = ImageVector.vectorResource(R.drawable.sym_favorite_f),
                    selectedIcon = ImageVector.vectorResource(R.drawable.sym_favorite_f),
                    route = Screens.Health.route
                )
            )
        }

        if (watchFeatureManager.isFeatureSupported("alarms")) {
            baseItems.add(
                BottomNavigationItem(
                    label = Utils.shortenString(
                        stringResource(R.string.alarms), 8
                    ),
                    icon = ImageVector.vectorResource(R.drawable.sym_alarm_f),
                    selectedIcon = ImageVector.vectorResource(R.drawable.sym_alarm_f),
                    route = Screens.Alarms.route,
                )
            )
        }

        if (watchFeatureManager.isFeatureSupported("actions.reminders")) {
            baseItems.add(
                BottomNavigationItem(
                    label = Utils.shortenString(
                        stringResource(R.string.events), 8
                    ),
                    icon = ImageVector.vectorResource(R.drawable.sym_event_f),
                    selectedIcon = ImageVector.vectorResource(R.drawable.sym_event_f),
                    route = Screens.Events.route
                )
            )
        }

        // Actions are stored on the watch, so they can only be configured where it has room for them.
        if (watchFeatureManager.isFeatureSupported("actions.configurable")) {
            baseItems.add(
                BottomNavigationItem(
                    label = Utils.shortenString(
                        stringResource(R.string.actions), 8
                    ),
                    icon = ImageVector.vectorResource(R.drawable.sym_bolt_f),
                    selectedIcon = ImageVector.vectorResource(R.drawable.sym_bolt_f),
                    route = Screens.Actions.route
                )
            )
        }

        baseItems.add(
            BottomNavigationItem(
                label = "Profile",
                icon = ImageVector.vectorResource(R.drawable.sym_person_f),
                selectedIcon = ImageVector.vectorResource(R.drawable.sym_person_f),
                route = Screens.Profile.route
            )
        )

        return baseItems
    }
}
