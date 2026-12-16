package com.lexi.akis.ui

import androidx.compose.ui.graphics.Color

import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val EaseSmooth = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
val EaseSpring = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** İki içerik arasında yumuşak geçiş: yeni içerik hafif büyüyerek belirir, eskisi hızlı söner. */
fun softSwap(): androidx.compose.animation.ContentTransform = androidx.compose.animation.ContentTransform(
    targetContentEnter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(Lg.durBase, delayMillis = 40, easing = EaseSmooth)) +
        androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(Lg.durBase, delayMillis = 40, easing = EaseSmooth), initialScale = 0.97f),
    initialContentExit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(Lg.durFast, easing = EaseSmooth)),
    sizeTransform = androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.tween(Lg.durBase, easing = EaseSmooth) },
)

/** Koşula bağlı bölüm: birden belirip sayfayı zıplatmak yerine kayarak açılır/kapanır. */
@androidx.compose.runtime.Composable
fun Expandable(visible: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(Lg.durBase, easing = EaseSmooth)) +
            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(Lg.durBase, easing = EaseSmooth)),
        exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(Lg.durBase, easing = EaseSmooth)) +
            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(Lg.durFast, easing = EaseSmooth)),
    ) { content() }
}

enum class BtnKind { PRIMARY, GLASS, GHOST, DANGER }

/** .lg-btn: basınca ease-spring ile 0.96'ya küçülür; yükseklik 48dp. */
@Composable
fun LgButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: BtnKind = BtnKind.GLASS,
    enabled: Boolean = true,
) {
    val c = Lg.c
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(Lg.durFast, easing = EaseSpring), label = "btn")
    val shape = RoundedCornerShape(999.dp) // hap
    val big = kind == BtnKind.PRIMARY || kind == BtnKind.DANGER

    val base = modifier.fillMaxWidth().height(if (big) 56.dp else 48.dp).scale(scale).alpha(if (enabled) 1f else 0.5f)
    val styled = when (kind) {
        BtnKind.PRIMARY -> base
            .shadow(12.dp, shape, ambientColor = c.brand.copy(alpha = 0.55f), spotColor = c.brand.copy(alpha = 0.55f))
            .background(c.brandSolid, shape)
        BtnKind.GLASS -> base.glass(c, shape, strong = true) // ikincil buton
        BtnKind.GHOST -> base
        // Yayını durdur: Bara'nın kırmızısı
        BtnKind.DANGER -> base
            .shadow(12.dp, shape, ambientColor = c.danger.copy(alpha = 0.5f), spotColor = c.danger.copy(alpha = 0.5f))
            .background(c.danger, shape)
    }
    Box(
        styled.clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = if (big) LgType.button else LgType.label,
            color = when (kind) {
                BtnKind.PRIMARY -> c.onBrand
                BtnKind.GLASS -> c.brandText
                BtnKind.GHOST -> c.brandText
                BtnKind.DANGER -> Color.White
            },
        )
    }
}

/** .lg-field: etiket üstte, 48dp glass giriş alanı; odakta kenar zümrüt. */
@Composable
fun LgTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    minLines: Int = 1, // 1'den büyükse çok satırlı açıklama alanı
    maxLength: Int? = null, // verilirse sağ altta "18/200" sayacı
    password: Boolean = false, // yazılanı nokta olarak gizle; sağdaki göz ile gösterilebilir
    trailing: (@Composable () -> Unit)? = null, // tek satırda sağ içte, kenarlara eşit boşlukla duran buton (36dp)
) {
    val c = Lg.c
    var shown by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val hide = password && !shown
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Lg.radiusSm)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Text(label, style = LgType.label.copy(fontSize = LgType.bodySm.fontSize), color = c.inkMuted)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = minLines == 1,
            minLines = minLines,
            maxLines = if (minLines == 1) 1 else 8,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType, autoCorrectEnabled = !password),
            visualTransformation = if (hide) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            textStyle = LgType.body.copy(color = c.ink),
            cursorBrush = SolidColor(c.brand),
            interactionSource = source,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (minLines == 1) Modifier.height(52.dp) else Modifier)
                .then(if (focused) Modifier.border(4.dp, c.brandDeep, shape) else Modifier)
                .glass(c, shape, strong = true)
                .then(if (focused) Modifier.border(1.dp, c.brand, shape) else Modifier),
            decorationBox = { inner ->
                val single = minLines == 1
                Box(if (single) Modifier.fillMaxSize() else Modifier) {
                Box(
                    Modifier.then(if (single) Modifier.fillMaxSize() else Modifier)
                        .padding(horizontal = Lg.space4, vertical = if (single) 0.dp else Lg.space3),
                    contentAlignment = if (minLines == 1) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    // Yer tutucu sağdaki göz / sayaç ikonunun altına girmesin
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = LgType.body, color = c.inkFaint, maxLines = if (single) 1 else Int.MAX_VALUE,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = if (single && (password || maxLength != null)) 48.dp else 0.dp))
                    // Sayaç için altta boşluk bırak
                    // Sayaç tek satırda sağda ortalı durur, yazı altına girmesin; çok satırda altta yer açılır
                    Box(Modifier.padding(
                        bottom = if (maxLength != null && !single) 18.dp else 0.dp,
                        end = if ((maxLength != null || password) && single) 48.dp else if (trailing != null && single) 34.dp else 0.dp,
                    )) { inner() }
                    if (password) {
                        Box(
                            Modifier.align(Alignment.CenterEnd).size(40.dp).clip(RoundedCornerShape(12.dp))
                                .clickable { shown = !shown },
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.material3.Icon(
                                if (shown) LgIcons.EyeOff else LgIcons.Eye,
                                contentDescription = if (shown) "Şifreyi gizle" else "Şifreyi göster",
                                tint = c.inkMuted, modifier = Modifier.size(20.dp),
                            )
                        }
                    } else if (maxLength != null) {
                        Text(
                            "${value.length}/$maxLength",
                            style = LgType.version.copy(fontSize = 11.sp, lineHeight = 14.sp), color = c.inkFaint,
                            modifier = Modifier.align(if (single) Alignment.CenterEnd else Alignment.BottomEnd),
                        )
                    }
                }
                // 48dp alan içinde 36dp buton: üst, alt ve sağdan 6dp
                if (trailing != null && single) Box(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp)) { trailing() }
                }
            },
        )
    }
}
