package com.springrain.wintergreen.presentation.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * 「雙子手把」設計語言：兩個人是同一組手把的左右兩半。
 * 冬青＝左手把珊瑚橘、霖蘅＝右手把湖光藍；底色取奶油蜜桃與墨藍描線，點綴蜜桃與粉霧。
 * 舊色名保留（Cream、Parchment、Wood…）讓既有畫面自動換上新色票。
 */
object Palette {
    // 基底
    val Cream = Color(0xFFF6EFE9)       // App 背景：奶油蜜桃
    val Parchment = Color(0xFFFFFFFF)   // 卡片表面
    val Ink = Color(0xFF23243A)         // 墨藍描線與主要文字
    val WoodDeep = Ink
    val Wood = Color(0xFF6A6A82)        // 次要文字
    val TeaGrey = Color(0xFF4A4B63)
    val Earth = Color(0xFF9D98A6)       // 第三層文字、時間戳
    val Linen = Color(0xFFEFE5DD)       // 淺填色、分隔
    val Stitch = Color(0xFFDCD0C7)      // 淺描線

    // 冬青（左手把）
    val Sunset = Color(0xFFF4553F)
    val Amber = Color(0xFFFFB287)       // 蜜桃
    val Peach = Color(0xFFFFE3D8)
    val Holly = Ink                     // 舊名：圖示主色改為墨藍

    // 霖蘅（右手把）
    val Lake = Color(0xFF12A3C6)
    val Bamboo = Color(0xFF6FCFC2)
    val MoonWhite = Color(0xFFDDF3F8)
    val Duheng = Color(0xFF86C49B)

    // 點綴
    val Lavender = Color(0xFF8D7CE0)
    val Mist = Color(0xFFEDE8FB)
    val Blush = Color(0xFFF5C9C4)
    val Butter = Color(0xFFFFD66B)
    val Heart = Color(0xFFFF4D6A)
    val Danger = Color(0xFFE5484D)

    val DarkBg = Color(0xFF1B1C2E)
    val DarkCard = Color(0xFF2B2C45)

    /** 限動圓環：左右手把兩色交會。 */
    val veilRing = listOf(Sunset, Amber, Butter, Bamboo, Lake, Lavender, Sunset)
    val veilBrush = Brush.sweepGradient(veilRing)
}

/** 角色專屬色：primary 實色、secondary 輔色、soft 淺底。 */
data class CharacterColors(val primary: Color, val secondary: Color, val soft: Color)

fun characterColors(userId: String): CharacterColors =
    if (userId == "rainne") CharacterColors(Palette.Lake, Palette.Bamboo, Palette.MoonWhite)
    else CharacterColors(Palette.Sunset, Palette.Amber, Palette.Peach)
