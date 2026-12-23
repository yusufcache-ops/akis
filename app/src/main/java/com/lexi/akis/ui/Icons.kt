package com.lexi.akis.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Temadaki çizgi ikon tarzı: 24 ızgara, 1.8 çizgi, yuvarlak uçlar. Renk tint ile verilir. */
private fun lineIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach {
            addPath(
                pathData = addPathNodes(it),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

/** Dolu ikon (Tara simgesiyle aynı set: Material, 24 ızgara). */
private fun filledIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
    }.build()

object LgIcons {
    // Bara: tasarımdaki simgeler
    val Home = lineIcon("ana", "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z")
    val ListIcon = lineIcon("liste2", "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01")
    val Alert = lineIcon("uyari", "M12 9v4M12 17h.01", "M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z")
    val Bell = lineIcon("zil", "M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9", "M10.3 21a1.94 1.94 0 0 0 3.4 0")
    val Bolt = lineIcon("simsek", "M13 2 3 14h9l-1 8 10-12h-9z")
    val Flask = lineIcon("test", "M9 3h6M10 3v6l-5 9a2 2 0 0 0 1.7 3h10.6A2 2 0 0 0 19 18l-5-9V3", "M7.5 14h9")
    val Gauge = lineIcon("olcu", "M12 14l4-4", "M3.5 18a9 9 0 1 1 17 0")
    val Swap = lineIcon("manevra", "M7 7h13l-4-4", "M17 17H4l4 4")
    val Book = lineIcon("defter", "M4 19.5A2.5 2.5 0 0 1 6.5 17H20V3H6.5A2.5 2.5 0 0 0 4 5.5z", "M4 19.5V21h16")
    val Logout = lineIcon("cikis", "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4", "M16 17l5-5-5-5", "M21 12H9")
    val Eye = lineIcon("goz", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", "M12 9a3 3 0 1 0 0.01 0z")
    val EyeOff = lineIcon("goz-kapali", "M2 12s3.5-7 10-7c2 0 3.7.6 5.1 1.5M22 12s-3.5 7-10 7c-2 0-3.7-.6-5.1-1.5", "M9.9 9.9a3 3 0 0 0 4.2 4.2", "M3 3l18 18")
    val Users = lineIcon("ekip", "M9 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8z", "M2 21a7 7 0 0 1 14 0", "M16 4.5a4 4 0 0 1 0 7", "M18 14a6 6 0 0 1 4 7")
    val Chart = lineIcon("grafik", "M4 19h16", "M4 15l5-5 4 4 7-7")
    val Calendar = lineIcon("takvim", "M5 5h14a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z", "M4 10h16", "M8 3v4M16 3v4")
    val Folder = lineIcon("klasor", "M3 6.5A1.5 1.5 0 0 1 4.5 5H9l2 2.5h8.5A1.5 1.5 0 0 1 21 9v9.5a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 18.5z")
    val FileDoc = lineIcon("dosya", "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z", "M14 3v5h5", "M9 13h6M9 17h6")
    val Upload = lineIcon("yukle", "M12 16V4", "M7 9l5-5 5 5", "M5 20h14")
    val Download = lineIcon("indir", "M12 4v12", "M7 11l5 5 5-5", "M5 20h14")
    val Lock = lineIcon("kilit", "M6 11h12a1 1 0 0 1 1 1v8a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-8a1 1 0 0 1 1-1z", "M8 11V7a4 4 0 0 1 8 0v4")
    val Dots = lineIcon("noktalar", "M12 5h.01", "M12 12h.01", "M12 19h.01")
    val Camera = lineIcon("kamera", "M4 8h3l2-3h6l2 3h3a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z", "M12 10a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z")
    val ChevronDown = lineIcon("asagi", "M6 9l6 6 6-6")
    val ChevronUp = lineIcon("yukari", "M6 15l6-6 6 6")
    val Menu = lineIcon("menu", "M4 7h16M4 12h16M4 17h16")
    val Close = lineIcon("kapat", "M6 6l12 12M18 6 6 18")

    /** Küp (kaynak/davranış paketi, sürüm) */
    val Cube = lineIcon("kup", "M12 2.5 21 7v10l-9 4.5L3 17V7z", "M3 7l9 4.5L21 7M12 11.5v10")

    /** Yapboz parçası (eklenti) */
    val Puzzle = lineIcon(
        "yapboz",
        "M10 3h4v3a2 2 0 1 0 4 0V3h3v7h-3a2 2 0 1 0 0 4h3v7h-7v-3a2 2 0 1 0-4 0v3H3v-7h3a2 2 0 1 0 0-4H3V3h7z",
    )

    /** Dünya */
    val Globe = lineIcon("dunya", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z", "M3 12h18", "M12 3c2.5 2.6 3.8 5.6 3.8 9s-1.3 6.4-3.8 9c-2.5-2.6-3.8-5.6-3.8-9S9.5 5.6 12 3z")

    /** Minecraft'a aktar: çizgiye inen dolu ok */
    val SendToGame = filledIcon("oyuna-aktar", "M5 20h14v-2H5v2zM19 9h-4V3H9v6H5l7 7 7-7z")

    /** Artı (ekle) */
    val Plus = lineIcon("arti", "M12 5v14", "M5 12h14")

    /** Paylaş (dolu) */
    val Share = filledIcon(
        "paylas",
        "M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92 1.61 0 2.92-1.31 2.92-2.92s-1.31-2.92-2.92-2.92z",
    )

    /** Sil (dolu çöp kutusu) */
    val Trash = filledIcon("sil", "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z")

    /** Onay işareti */
    val Check = lineIcon("onay", "M20 6 9 17l-5-5")

    /** Kişi (profil) */
    val User = lineIcon("kisi", "M12 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8z", "M4 21a8 8 0 0 1 16 0")

    /** Kayıt noktası */
    val Record = filledIcon("kayit", "M12 5a7 7 0 1 0 0.01 0z")

    /** Duraklat */
    val Pause = filledIcon("duraklat", "M6 5h4v14H6zM14 5h4v14h-4z")

    /** Durdur */
    val Stop = filledIcon("durdur", "M6 6h12v12H6z")

    /** Oynat */
    val Play = filledIcon("oynat", "M8 5v14l11-7z")

    /** Kalem (yeniden adlandır) */
    val Edit = filledIcon("kalem", "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04a1 1 0 0 0 0-1.41l-2.34-2.34a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z")

    // --- Ayarlar satırları (çizgi) ---
    val Video = lineIcon("video", "M5 6h9a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", "M16 10l5-3v10l-5-3")
    /** Hoparlör (sesli okuma açık / kapalı) */
    val Volume = lineIcon("hoparlor", "M4 9h4l5-4v14l-5-4H4z", "M16 9a4 4 0 0 1 0 6", "M18.5 6.5a8 8 0 0 1 0 11")
    val VolumeOff = lineIcon("hoparlor-kapali", "M4 9h4l5-4v14l-5-4H4z", "M16.5 9.5l5 5M21.5 9.5l-5 5")
    val Mic = lineIcon("mikrofon", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5 11a7 7 0 0 0 14 0", "M12 18v3")
    val MicOff = lineIcon("mikrofon-kapali", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5 11a7 7 0 0 0 14 0", "M12 18v3", "M3 3l18 18")
    val Cup = lineIcon("fincan", "M4 9h13v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5V9z", "M17 11h1.5a2.5 2.5 0 0 1 0 5H17", "M8 3v2", "M12 3v2")
    val Flag = lineIcon("bayrak", "M5 21V4", "M5 4h11l-2 4 2 4H5")
    val Layers = lineIcon("katmanlar", "M12 3l9 5-9 5-9-5 9-5z", "M3 13l9 5 9-5")
    val Monitor = lineIcon("ekran", "M5.5 4h13a2.5 2.5 0 0 1 2.5 2.5v8a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 14.5v-8A2.5 2.5 0 0 1 5.5 4z", "M8 21h8")
    val Timer = lineIcon("sayac", "M12 5a8 8 0 1 0 0.01 0z", "M12 9v4l2.5 2", "M9 2h6")
    val Moon = lineIcon("ay", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z")
    val Sun = lineIcon("gunes", "M12 8a4 4 0 1 0 0.01 0z", "M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4")
    val Cloud = lineIcon("bulut", "M7 18h10a4 4 0 0 0 0-8 6 6 0 0 0-11.5 2A3 3 0 0 0 7 18z")
    val Rain = lineIcon("yagmur", "M7 15h10a4 4 0 0 0 0-8 6 6 0 0 0-11.5 2A3 3 0 0 0 7 15z", "M8 18l-1 3M12 18l-1 3M16 18l-1 3")
    val Snow = lineIcon("kar", "M7 14h10a4 4 0 0 0 0-8 6 6 0 0 0-11.5 2A3 3 0 0 0 7 14z", "M8 18h.01M12 20h.01M16 18h.01M10 22h.01M14 22h.01")
    val Fog = lineIcon("sis", "M4 9h16M6 13h12M4 17h16")
    val Shield = lineIcon("kalkan", "M12 3l7 3v5c0 5-3 8.5-7 10-4-1.5-7-5-7-10V6z")
    val Info = lineIcon("bilgi", "M12 3a9 9 0 1 0 0.01 0z", "M12 11v5", "M12 8h.01")
    val Star = lineIcon("yildiz", "M12 3l2.4 5 5.6.8-4 3.9.9 5.5L12 15.6 7.1 18.2l.9-5.5-4-3.9 5.6-.8z")
    val ChevronRight = lineIcon("ileri", "M9 6l6 6-6 6")
    val Search = lineIcon("ara", "M11 4a7 7 0 1 0 0.01 0z", "M20 20l-4-4")
    val Grid = lineIcon("izgara", "M5 4h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", "M14 4h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", "M5 13h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z", "M14 13h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z")
    val Rows = lineIcon("liste", "M4 6h4M4 12h4M4 18h4", "M11 6h9M11 12h9M11 18h9")
    val Settings = lineIcon("ayarlar",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M12 9a3 3 0 1 0 0.01 0z")
    val Cast = lineIcon("yayin", "M2 8V6a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-6", "M2 12a9 9 0 0 1 8 8", "M2 16a5 5 0 0 1 4 4", "M2 20h.01")
    val Back = lineIcon("geri", "M15 6l-6 6 6 6")
    val Refresh = lineIcon("yenile", "M20 12a8 8 0 1 1-2.34-5.66", "M20 4v5h-5")
    /** Canlı yayın: ortada nokta, iki yanda dalgalar */
    val Broadcast = lineIcon("yayin", "M12 10.5a1.5 1.5 0 1 0 0.01 0z", "M8.5 15.5a5 5 0 0 1 0-7", "M15.5 8.5a5 5 0 0 1 0 7", "M5.6 18.4a9 9 0 0 1 0-12.8", "M18.4 5.6a9 9 0 0 1 0 12.8")
}
