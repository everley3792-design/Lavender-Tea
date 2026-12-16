package com.springrain.wintergreen.domain.model

/** 兩種運作模式：共用同一套 Room 資料庫，切換時資料零遺失。 */
enum class AppMode { LOCAL, AI }

/** 目前操作身份。對方即為「帷幕另一端」。 */
enum class Identity(val userId: String) {
    EVERLEY("everley"),
    RAINNE("rainne");

    val counterpart: Identity get() = if (this == EVERLEY) RAINNE else EVERLEY

    companion object {
        fun fromUserId(id: String): Identity = entries.firstOrNull { it.userId == id } ?: EVERLEY
    }
}

enum class Realm(val label: String) {
    SURFACE("表層界・台中"),
    INNER("裡世界・絕冬靈區")
}

enum class MediaType { IMAGE, VIDEO, ILLUSTRATION }

enum class TargetType { POST, REEL, STORY }

enum class MessageType { TEXT, IMAGE, VIDEO, VOICE, STICKER, STORY_REPLY, POST_SHARE, SYSTEM, CALL }

enum class ActivityType { LIKE, COMMENT, REPLY, STORY_REPLY, SAVE, MESSAGE, AI_ACTION, NOTE }

enum class CallStatus { CONNECTED, MISSED, DECLINED, FAILED, LOCAL_TEST }

enum class FactType(val tag: String, val label: String) {
    CONFIRMED("[已確認事實]", "已確認事實"),
    INFERRED("[推論脈絡]", "推論脈絡"),
    UNKNOWN("[未知資訊]", "未知資訊")
}

enum class MemoryCategory(val label: String) {
    PROFILE("人物與跨界設定"),
    MILESTONE("共同回憶與里程碑"),
    FOOD("飲食喜好與禁區"),
    PETS("寵物日常"),
    SUMMARY("近期對話摘要"),
    MOOD("情緒與作息脈絡"),
    PINNED("手動置頂")
}

enum class HeartParticle(val label: String) {
    HEART("經典愛心"),
    LABRADORITE("拉長石光點"),
    DUHENG_LEAF("杜蘅葉"),
    MUSHROOM("小蘑菇")
}

enum class AmbientSound(val label: String) {
    NONE("無"),
    TAICHUNG_RAIN("台中微雨屋簷聲"),
    OOLONG_BOIL("煮烏龍茶水沸聲"),
    DESK_NIGHT("深夜書桌白噪音")
}

enum class EngineKind { LOCAL, REMOTE }

enum class AutonomousAction(val label: String) {
    POST("發布圖文貼文"),
    STORY("發布限時動態"),
    REEL("發布 Reels"),
    NOTE("更新便利貼"),
    LIKE("按讚"),
    COMMENT("留言"),
    SAVE("收藏"),
    MESSAGE("主動私訊")
}
