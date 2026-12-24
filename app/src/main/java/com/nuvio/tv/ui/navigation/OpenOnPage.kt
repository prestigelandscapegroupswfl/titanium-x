package com.nuvio.tv.ui.navigation

import androidx.annotation.StringRes
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.DiscoverLocation

/** The pages the app can open on (Settings > Advanced > Startup & exit). [name] is the stored value. */
enum class OpenOnPage(val route: String, @param:StringRes val labelRes: Int) {
    HOME(Screen.Home.route, R.string.nav_home),
    LIVE_TV(Screen.LiveTv.route, R.string.nav_live_tv),
    DISCOVER(Screen.Discover.route, R.string.nav_discover),
    SEARCH(Screen.Search.route, R.string.nav_search),
    LIBRARY(Screen.Library.route, R.string.nav_library),
    CALENDAR(Screen.Calendar.route, R.string.nav_calendar);

    companion object {
        fun fromStored(value: String?): OpenOnPage = entries.firstOrNull { it.name == value } ?: HOME

        /** Pages turned off in the layout settings cannot be opened on. */
        fun available(discoverLocation: DiscoverLocation, hideCalendar: Boolean): List<OpenOnPage> =
            entries.filter { page ->
                when (page) {
                    DISCOVER -> discoverLocation != DiscoverLocation.OFF
                    CALENDAR -> !hideCalendar
                    else -> true
                }
            }
    }
}
