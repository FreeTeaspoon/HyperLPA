package app.hyperlpa.ui.screens

import app.hyperlpa.R
import app.hyperlpa.data.activityTitle
import app.hyperlpa.domain.model.LpaOperation
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivitySearchTest {
    @Test fun matchesAppNamesAndPackagesWithoutReorderingResults() {
        val apps = listOf("org.work.sms" to "Messages", "org.personal.chat" to "Messages", "org.home" to "Home")
        assertEquals(apps, searchNotificationApps(apps, "   "))
        assertEquals(apps.take(2), searchNotificationApps(apps, "MESSages"))
        assertEquals(apps.take(1), searchNotificationApps(apps, "  WORK  messages "))
        assertEquals(emptyList<Any>(), searchNotificationApps(apps, "personal sms"))
    }

    @Test fun profileActionsAreDistinguishableWithoutRecordingIdentifiers() {
        assertEquals(R.string.profile_action_enable, LpaOperation.Switching("private", true).activityTitle())
        assertEquals(R.string.profile_action_disable, LpaOperation.Switching("private", false).activityTitle())
        assertEquals(R.string.profile_delete, LpaOperation.Deleting("private").activityTitle())
        assertEquals(R.string.logs_connect, LpaOperation.Connecting("private").activityTitle())
    }
}
