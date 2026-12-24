package app.hyperlpa.remote

import android.app.Notification
import android.content.pm.ApplicationInfo
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat

class PhoneNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(notification: StatusBarNotification) {
        if (notification.packageName == packageName) return
        val post = notification.notification
        if (isServicePost(post.flags, post.category)) return
        val extras = post.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        val appLabel = runCatching {
            val info = BundleCompat.getParcelable(extras, "android.appInfo", ApplicationInfo::class.java)
                ?: packageManager.getApplicationInfo(notification.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault("")
        if (isBackgroundNotice(title, text, appLabel)) return
        (application as app.hyperlpa.HyperLpaApplication).remoteDevices.recordPhoneNotification(
            notification.packageName, notification.key, title, text, notification.postTime, appLabel,
        )
    }
}
