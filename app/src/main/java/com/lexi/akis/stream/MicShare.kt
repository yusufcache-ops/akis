package com.lexi.akis.stream

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager

/**
 * Oyunla mikrofon paylaşımı (deneme). Android iki normal uygulamaya aynı anda mikrofon vermez;
 * erişilebilirlik hizmeti olan uygulamaya ses tanıma kaynağıyla ayrıca izin verebilir.
 * Hizmet boştur: ekranı okumaz, olay almaz, hiçbir şeye dokunmaz.
 */
class MicShare : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        /** Kullanıcı hizmeti telefon ayarlarından açtı mı. */
        fun allowed(ctx: Context): Boolean = runCatching {
            ctx.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.packageName == ctx.packageName }
        }.getOrDefault(false)
    }
}
