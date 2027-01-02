package com.awd.telescreen.ui

/**
 * Keputusan layout responsif TeleScreen (satu APK untuk TV + HP).
 *
 * - TV: rail kiri lebar, margin overscan, grid multi-kolom, fokus D-pad.
 * - HP portrait: navigasi bawah, feed 1 kolom kartu besar ala YouTube.
 * - HP landscape / tablet (lebar >= 840dp): rail ringkas di kiri agar
 *   tinggi layar tidak termakan navigasi bawah, grid multi-kolom.
 */
data class LayoutInfo(
    val useRail: Boolean,
    val compactRail: Boolean,
    val feedColumns: Int,
    val contentPaddingDp: Int
)

fun layoutFor(widthDp: Int, heightDp: Int, isTv: Boolean): LayoutInfo {
    val landscape = widthDp > heightDp
    return when {
        isTv -> LayoutInfo(
            useRail = true, compactRail = false,
            feedColumns = if (widthDp >= 1280) 4 else 3,
            contentPaddingDp = 48
        )
        widthDp >= 840 -> LayoutInfo(
            useRail = true, compactRail = true,
            feedColumns = if (widthDp >= 1100) 4 else 3,
            contentPaddingDp = 24
        )
        landscape && widthDp >= 600 -> LayoutInfo(
            useRail = true, compactRail = true,
            feedColumns = 2, contentPaddingDp = 16
        )
        else -> LayoutInfo(
            useRail = false, compactRail = false,
            feedColumns = 1, contentPaddingDp = 0
        )
    }
}

/** Kolom grid pencarian/pustaka mengikuti lebar nyata, bukan tetap 2/4. */
fun gridColumnsFor(widthDp: Int, isTv: Boolean, minCardDp: Int = 168): Int {
    val available = widthDp - if (isTv) 232 + 96 else 36
    val byCard = (available / (minCardDp + 16)).coerceAtLeast(1)
    return byCard.coerceIn(1, if (isTv) 5 else 4)
}


/** Faktor bentuk untuk skala UI: HP ringkas ala YouTube Android, TV 10-foot. */
enum class FormFactor { PHONE, TABLET, TV }

/**
 * Skala ukuran nyata per faktor bentuk (dp/sp sebagai angka murni agar bisa
 * diuji unit test). Font HP sengaja jauh lebih kecil dari TV: judul video
 * 15sp dan metadata 12sp di HP, 18sp/14sp di TV.
 */
data class UiScale(
    val formFactor: FormFactor,
    val videoTitleSp: Float,
    val metadataSp: Float,
    val screenTitleSp: Float,
    val buttonHeightDp: Int,
    val navIconDp: Int,
    val contentPaddingDp: Int
)

fun formFactorFor(widthDp: Int, isTv: Boolean): FormFactor = when {
    isTv -> FormFactor.TV
    widthDp >= 600 -> FormFactor.TABLET
    else -> FormFactor.PHONE
}

fun uiScaleFor(widthDp: Int, isTv: Boolean): UiScale =
    when (formFactorFor(widthDp, isTv)) {
        FormFactor.PHONE -> UiScale(FormFactor.PHONE, 15f, 12f, 22f, 44, 22, 0)
        FormFactor.TABLET -> UiScale(FormFactor.TABLET, 16f, 12.5f, 24f, 48, 24, 16)
        FormFactor.TV -> UiScale(FormFactor.TV, 18f, 14f, 32f, 56, 26, 48)
    }
