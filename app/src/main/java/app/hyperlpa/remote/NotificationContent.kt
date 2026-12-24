package app.hyperlpa.remote

import android.app.Notification

/** Skip Android's bookkeeping posts before a notification can reach storage or a peer. */
internal fun isServicePost(flags: Int, category: String?): Boolean {
    if (flags and Notification.FLAG_GROUP_SUMMARY != 0) return true
    if (category == Notification.CATEGORY_MESSAGE) return false
    return flags and Notification.FLAG_FOREGROUND_SERVICE != 0 ||
        category == Notification.CATEGORY_SERVICE || category == Notification.CATEGORY_PROGRESS
}

private val backgroundSuffixes = listOf(
    " is doing work in the background",
    " is running in the background",
    " is running",
    " is still running",
)

// Saved entries and older peers lack Android flags. Require a whole status line and
// an app heading, so the same words in an SMS from a named sender stay visible.
internal fun isBackgroundNotice(title: String, text: String, appLabel: String): Boolean {
    fun String.clean() = trim().trim('"', '\'', '“', '”', '‘', '’', '.', '…').trim()
    val app = appLabel.clean()
    val heading = title.clean()
    val body = text.clean()
    fun isApp(name: String) = name.isNotEmpty() && (
        name.equals(app, true) || name.equals("Messages", true) || name.equals("Messaging", true)
    )
    fun matches(line: String): Boolean {
        if (line.equals("Doing work in the background", true) || line.equals("Running in the background", true)) return true
        val suffix = backgroundSuffixes.firstOrNull { line.endsWith(it, ignoreCase = true) } ?: return false
        return isApp(line.dropLast(suffix.length).clean())
    }
    if (matches(heading)) {
        return body.isEmpty() || isApp(body) || matches(body) ||
            body.equals("Tap for more information", true) ||
            body.equals("Tap for more information or to stop the app", true)
    }
    return (heading.isEmpty() || isApp(heading)) && matches(body)
}

internal fun PhoneNotificationEntry.isBackgroundNotice() = isBackgroundNotice(title, text, appLabel)
