package com.springrain.wintergreen.presentation.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object Palette {
    // 基底：奶油白、羊皮紙、木質棕
    val Cream = Color(0xFFFAF6EE)
    val Parchment = Color(0xFFFFFDF9)
    val Wood = Color(0xFF8C6D53)
    val WoodDeep = Color(0xFF5C4433)
    val Linen = Color(0xFFF1E9DA)
    val Stitch = Color(0xFFD9C9B0)

    // 霖蘅：湖水綠、青竹、月白、杜蘅草綠
    val Lake = Color(0xFF5B9A8B)
    val Bamboo = Color(0xFF7BAE9F)
    val MoonWhite = Color(0xFFEAF2EF)
    val Duheng = Color(0xFF8DB38B)

    // 艾洛：冬青墨綠、拉長石夕陽橘、蜜糖琥珀、深茶灰
    val Holly = Color(0xFF2E4F4F)
    val Sunset = Color(0xFFE88D4F)
    val Amber = Color(0xFFD99B52)
    val TeaGrey = Color(0xFF5E5650)

    // 跨界點綴
    val Lavender = Color(0xFF9D8EC7)
    val Mist = Color(0xFFE7E1F1)
    val Earth = Color(0xFFB9A58C)
    val Heart = Color(0xFFE0645C)
    val Danger = Color(0xFFB3473E)

    val DarkBg = Color(0xFF1C2423)
    val DarkCard = Color(0xFF26302F)

    /** 限動圓環「跨界靈脈」漸層：湖水綠 → 薰衣草 → 夕陽橘 → 冬青。 */
    val veilRing = listOf(Lake, Lavender, Sunset, Amber, Holly, Lake)
    val veilBrush = Brush.sweepGradient(veilRing)
}

/** 角色專屬色。 */
data class CharacterColors(val primary: Color, val secondary: Color, val soft: Color)

fun characterColors(userId: String): CharacterColors =
    if (userId == "rainne") CharacterColors(Palette.Lake, Palette.Bamboo, Palette.MoonWhite)
    else CharacterColors(Palette.Holly, Palette.Sunset, Color(0xFFF6E7D6))
