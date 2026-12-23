package com.lexi.akis.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lexi.akis.data.Settings
import com.lexi.akis.stream.MicShare

/** Oyunla mikrofon paylaşımı anahtarı ve telefon ayarlarındaki iznin durumu. */
@Composable
internal fun MicShareRow(s: Settings, set: (Settings) -> Unit) {
    val c = Lg.c
    val ctx = LocalContext.current
    var allowed by remember { mutableStateOf(MicShare.allowed(ctx)) }
    LifecycleResumeEffect(Unit) { allowed = MicShare.allowed(ctx); onPauseOrDispose {} }
    ToggleRow("Mikrofonu oyunla paylaş (deneme)", s.micShare, desc = "Oyunda sesli sohbet açıkken sesin yayına da gitsin") { set(s.copy(micShare = it)) }
    if (!s.micShare) return
    Text(
        if (allowed) "İzin verildi. Sonraki yayında geçerli olur"
        else "İzin gerekli: Erişilebilirlik > Yüklü uygulamalar > Akış mikrofon paylaşımı'nı aç. \"Kısıtlanmış ayar\" uyarısı çıkarsa Uygulama bilgisi'nde sağ üstteki üç noktadan izin ver, sonra yeniden dene",
        style = LgType.bodySm, color = if (allowed) c.successText else c.warningText, modifier = Modifier.padding(top = Lg.space2),
    )
    if (!allowed) Row(Modifier.padding(top = Lg.space3), horizontalArrangement = Arrangement.spacedBy(Lg.space2)) {
        LgButton("İzni aç", { runCatching { ctx.startActivity(Intent(ACTION_ACCESSIBILITY_SETTINGS)) } }, Modifier.weight(1f), kind = BtnKind.GLASS)
        LgButton("Uygulama bilgisi", { runCatching { ctx.startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) } }, Modifier.weight(1f), kind = BtnKind.GLASS)
    }
}
