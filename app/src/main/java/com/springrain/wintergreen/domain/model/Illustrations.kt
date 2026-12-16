package com.springrain.wintergreen.domain.model

/** App 內建程序化插畫（以 Compose Canvas 即時繪製，無需任何圖片素材）。 */
object Illustrations {
    val all: Map<String, String> = linkedMapOf(
        "clam_soup" to "昆布鮮菇蛤蜊湯",
        "rain_window" to "雨夜窗景",
        "teahouse" to "綠蔭茶屋燈籠",
        "oolong_tea" to "凍頂烏龍茶席",
        "bunnies" to "Momo 與 Lingo",
        "black_cat" to "呆萌黑貓",
        "kingfisher_pepper" to "長嘴青椒翠鳥",
        "egret_umbrella" to "白鷺油紙傘",
        "mushroom_lord" to "蕈人領主摩爾",
        "night_desk" to "深夜書桌",
        "tarot" to "塔羅星星牌",
        "crystals" to "礦石收藏",
        "labradorite" to "拉長石夕陽橘光",
        "sketchbook" to "寫生簿",
        "sukiyaki" to "壽喜燒",
        "moon_lake" to "鏡水谷月湖",
        "pinky_sleeve" to "小指輕勾衣袖"
    )
    val keys: List<String> get() = all.keys.toList()
}

/** 專屬角色貼圖包。 */
object Stickers {
    data class Sticker(val key: String, val label: String, val emoji: String)

    val all = listOf(
        Sticker("pinky_sleeve", "小指輕勾衣袖（求救暗號）", "🫴"),
        Sticker("labradorite", "拉長石夕陽橘光", "🔶"),
        Sticker("kingfisher_pepper", "長嘴青椒翠鳥", "🫑"),
        Sticker("egret_umbrella", "白鷺油紙傘", "☂️"),
        Sticker("bunnies", "垂耳兔", "🐰"),
        Sticker("black_cat", "呆萌黑貓", "🐈‍⬛"),
        Sticker("clam_soup", "熱蛤蜊湯", "🍲"),
        Sticker("oolong_tea", "一杯熱烏龍", "🍵")
    )

    const val SOS = "pinky_sleeve"
    fun label(key: String?) = all.firstOrNull { it.key == key }?.label ?: "貼圖"
}
