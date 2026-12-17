package com.springrain.wintergreen.data.local.seed

import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.springrain.wintergreen.data.local.AppDatabase
import com.springrain.wintergreen.data.local.entity.*

/**
 * 首次啟動時寫入預設種子資料：
 * 兩位角色完整設定、破冰貼文〈隔著帷幕的雨夜與昆布蛤蜊湯〉、Momo 與 Lingo 日常、
 * 初始限動與精選、Reels、留言、收藏夾、聊天開場、便利貼、長期記憶與六種 AI 模式。
 */
class DatabaseSeeder(private val db: AppDatabase) {
    private val seedLock = Mutex()

    /** 以互斥鎖保證只播種一次：App 啟動與其他呼叫端同時進入時不會重複寫入初始內容。 */
    suspend fun seedIfEmpty() = seedLock.withLock {
        if (db.userDao().count() > 0) return@withLock
        db.withTransaction { seed() }
    }

    /** 只補回 AI 模式預設（使用者誤刪或重置時使用）。 */
    suspend fun restoreAiPresets() {
        val existing = db.memoryDao().getAllConfigs().map { it.key }.toSet()
        AiModePresets.all.filter { it.key !in existing }.forEach { db.memoryDao().upsertConfig(it.copy(isActive = false)) }
    }

    private suspend fun seed() {
        val now = System.currentTimeMillis()
        val h = 3_600_000L
        val d = 24 * h
        db.userDao().upsertAll(CharacterBible.all)

        val posts = db.postDao()
        val icebreaker = posts.insertWithMedia(
            PostEntity(
                authorId = "rainne",
                caption = "隔著帷幕的雨夜與昆布蛤蜊湯。\n\n茶屋這邊下了一整晚的雨，我把蛤蜊吐沙吐了三個時辰，昆布、鮮菇、一點薑絲，沒有香菜。" +
                    "湯是煮好了，可是端不過去，只好拍給妳看。\n台中也在下雨嗎？如果妳又在熬夜畫圖，至少去泡一杯熱的，好嗎。",
                locationTag = "裡世界・絕冬綠蔭茶屋",
                hashtags = listOf("隔著帷幕", "昆布蛤蜊湯", "不加香菜", "雨夜"),
                createdAt = now - 2 * d
            ),
            listOf(
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "clam_soup", orderIndex = 0),
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "rain_window", orderIndex = 1),
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "teahouse", orderIndex = 2)
            )
        )
        val bunnies = posts.insertWithMedia(
            PostEntity(
                authorId = "everley",
                caption = "Momo 今天把整把提摩西草拖進窩裡當棉被，Lingo 在旁邊用一種「我跟她不熟」的表情看著。\n" +
                    "兩個都乖乖吃草了，報告完畢（是說有人會問的那種報告）。",
                locationTag = "表層界・台中",
                hashtags = listOf("Momo", "Lingo", "垂耳兔日常"),
                createdAt = now - 30 * h
            ),
            listOf(
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "bunnies", orderIndex = 0),
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "black_cat", orderIndex = 1)
            )
        )
        val kingfisher = posts.insertWithMedia(
            PostEntity(
                authorId = "rainne",
                caption = "今天在河堤畫了一隻翠鳥。\n學生說牠看起來像一顆長了嘴的青椒。\n……我覺得還好？（請某位繪師幫忙修稿，謝謝。）",
                locationTag = "裡世界・絕冬河堤",
                hashtags = listOf("賞鳥寫生", "這是翠鳥", "不是青椒"),
                createdAt = now - 20 * h
            ),
            listOf(PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "kingfisher_pepper", orderIndex = 0))
        )
        val crystals = posts.insertWithMedia(
            PostEntity(
                authorId = "everley",
                caption = "凌晨三點的桌面：數位板、冷掉的無糖綠茶、還有今天抽到的塔羅——星星正位。\n" +
                    "拉長石剛剛閃了一下橘光，我就當作是某人在叫我去睡覺。（不會去。）",
                locationTag = "表層界・台中",
                hashtags = listOf("塔羅", "礦石筆記", "深夜書桌", "拉長石"),
                createdAt = now - 8 * h
            ),
            listOf(
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "night_desk", orderIndex = 0),
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "tarot", orderIndex = 1),
                PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "crystals", orderIndex = 2)
            )
        )
        val morel = posts.insertWithMedia(
            PostEntity(
                authorId = "rainne",
                caption = "摩爾來信：「霖蘅老師，董事會的人類顧問今天又在吵架了，我可以把他們種進辦公室花盆裡冷靜一下嗎？」\n" +
                    "我回他：可以先請他們喝一杯桂花烏龍。花盆留給真正需要日照的同仁。",
                locationTag = "裡世界・絕冬綠蔭茶屋",
                hashtags = listOf("妖精禮儀學堂", "摩爾", "蕈人領主"),
                createdAt = now - 3 * h
            ),
            listOf(PostMediaEntity(postId = 0, uri = null, mediaType = "ILLUSTRATION", illustrationKey = "mushroom_lord", orderIndex = 0))
        )

        val inter = db.interactionDao()
        inter.insertLike(LikeEntity("POST", icebreaker, "everley", now - 2 * d + h))
        inter.insertLike(LikeEntity("POST", bunnies, "rainne", now - 29 * h))
        inter.insertLike(LikeEntity("POST", kingfisher, "everley", now - 19 * h))
        inter.insertLike(LikeEntity("POST", crystals, "rainne", now - 7 * h))
        val c1 = inter.insertComment(CommentEntity(targetType = "POST", targetId = icebreaker, authorId = "everley", parentId = null,
            text = "台中也在下……我隔著螢幕聞到昆布味了，這不公平。", createdAt = now - 2 * d + 2 * h))
        inter.insertComment(CommentEntity(targetType = "POST", targetId = icebreaker, authorId = "rainne", parentId = c1,
            text = "那就先記在帳上。等帷幕開了，一次還妳一整鍋。", createdAt = now - 2 * d + 3 * h))
        inter.insertComment(CommentEntity(targetType = "POST", targetId = bunnies, authorId = "rainne", parentId = null,
            text = "提摩西草棉被，好有生活智慧。請替我摸摸 Lingo 的耳朵，告訴她我跟她很熟。", createdAt = now - 29 * h))
        val c3 = inter.insertComment(CommentEntity(targetType = "POST", targetId = kingfisher, authorId = "everley", parentId = null,
            text = "……老師，這隻青椒的嘴很有精神。我幫妳上色，但牠會繼續是青椒。", createdAt = now - 19 * h))
        inter.insertComment(CommentEntity(targetType = "POST", targetId = kingfisher, authorId = "rainne", parentId = c3,
            text = "沒關係，有精神的青椒也是很好的青椒。（妳不吃青椒，所以牠很安全。）", createdAt = now - 18 * h))

        val everleyDefault = inter.insertCollection(CollectionEntity(ownerId = "everley", name = "全部收藏", coverKey = "labradorite", isDefault = true, createdAt = now - 3 * d))
        val art = inter.insertCollection(CollectionEntity(ownerId = "everley", name = "水彩與人設靈感", coverKey = "sketchbook", isDefault = false, createdAt = now - 3 * d))
        inter.insertCollection(CollectionEntity(ownerId = "everley", name = "塔羅與礦石筆記", coverKey = "tarot", isDefault = false, createdAt = now - 3 * d))
        val soup = inter.insertCollection(CollectionEntity(ownerId = "everley", name = "想吃的蛤蜊湯食譜", coverKey = "clam_soup", isDefault = false, createdAt = now - 3 * d))
        inter.insertCollection(CollectionEntity(ownerId = "everley", name = "Momo與Lingo", coverKey = "bunnies", isDefault = false, createdAt = now - 3 * d))
        val rainneDefault = inter.insertCollection(CollectionEntity(ownerId = "rainne", name = "全部收藏", coverKey = "oolong_tea", isDefault = true, createdAt = now - 3 * d))
        inter.insertCollection(CollectionEntity(ownerId = "rainne", name = "小埃的畫", coverKey = "sketchbook", isDefault = false, createdAt = now - 3 * d))
        inter.insertCollectionItem(CollectionItemEntity(everleyDefault, icebreaker, now - 2 * d))
        inter.insertCollectionItem(CollectionItemEntity(soup, icebreaker, now - 2 * d))
        inter.insertCollectionItem(CollectionItemEntity(everleyDefault, kingfisher, now - 19 * h))
        inter.insertCollectionItem(CollectionItemEntity(art, kingfisher, now - 19 * h))
        inter.insertCollectionItem(CollectionItemEntity(rainneDefault, bunnies, now - 29 * h))

        val stories = db.storyDao()
        val s1 = stories.insert(StoryEntity(authorId = "rainne", mediaUri = null, mediaType = "ILLUSTRATION", illustrationKey = "oolong_tea",
            text = "清晨第一泡凍頂烏龍。台中醒了嗎？", sticker = "☁ 微雨", bgColor = 0xFF5B9A8B, createdAt = now - 5 * h, expiresAt = now + 19 * h))
        stories.insert(StoryEntity(authorId = "rainne", mediaUri = null, mediaType = "ILLUSTRATION", illustrationKey = "egret_umbrella",
            text = "撐著白鷺傘去上課。今天教小妖精搭捷運，祈禱不要有人想爬上手扶梯扶手。", sticker = "🃏 戰車", bgColor = 0xFF7BAE9F, createdAt = now - 4 * h, expiresAt = now + 20 * h))
        stories.insert(StoryEntity(authorId = "everley", mediaUri = null, mediaType = "ILLUSTRATION", illustrationKey = "sketchbook",
            text = "立繪光影卡關中……", sticker = "🃏 星星", bgColor = 0xFF2E4F4F, createdAt = now - 2 * h, expiresAt = now + 22 * h))
        val oldSoup = stories.insert(StoryEntity(authorId = "rainne", mediaUri = null, mediaType = "ILLUSTRATION", illustrationKey = "clam_soup",
            text = "第一次隔著帷幕煮的湯。", sticker = "🍲 不加香菜", bgColor = 0xFF5B9A8B, createdAt = now - 10 * d, expiresAt = now - 9 * d))
        val oldMoon = stories.insert(StoryEntity(authorId = "everley", mediaUri = null, mediaType = "ILLUSTRATION", illustrationKey = "labradorite",
            text = "拉長石第一次對那個頻率發光的晚上。", sticker = "🌙 月光石", bgColor = 0xFF9D8EC7, createdAt = now - 12 * d, expiresAt = now - 11 * d))
        val hlR = stories.insertHighlight(StoryHighlightEntity(ownerId = "rainne", title = "茶與湯", coverKey = "clam_soup", createdAt = now - 9 * d))
        stories.addToHighlight(HighlightStoryCrossRef(hlR, oldSoup))
        stories.addToHighlight(HighlightStoryCrossRef(hlR, s1))
        val hlE = stories.insertHighlight(StoryHighlightEntity(ownerId = "everley", title = "共鳴之夜", coverKey = "labradorite", createdAt = now - 11 * d))
        stories.addToHighlight(HighlightStoryCrossRef(hlE, oldMoon))

        db.reelDao().insert(ReelEntity(authorId = "rainne", videoUri = null, illustrationKey = "oolong_tea",
            caption = "錄給妳聽：第三泡的水聲。閉上眼睛，吸——吐——", audioLabel = "原聲・綠蔭茶屋水沸聲", createdAt = now - 26 * h))
        db.reelDao().insert(ReelEntity(authorId = "everley", videoUri = null, illustrationKey = "rain_window",
            caption = "台中的雨打在鐵皮屋簷上。妳那邊的雨聽起來也是這樣嗎？", audioLabel = "原聲・台中微雨屋簷", createdAt = now - 12 * h))

        val msg = db.messageDao()
        msg.insert(DirectMessageEntity(senderId = "rainne", receiverId = "everley", type = "SYSTEM",
            text = "靈脈通道已建立。這裡是只屬於妳們兩個人的位面縫隙。", createdAt = now - 3 * d, readAt = now - 3 * d))
        msg.insert(DirectMessageEntity(senderId = "rainne", receiverId = "everley", type = "TEXT",
            text = "小埃，訊號穩定嗎？我這邊的雨把茶屋的燈籠都打濕了。", createdAt = now - 3 * d + h, readAt = now - 3 * d + 2 * h))
        msg.insert(DirectMessageEntity(senderId = "everley", receiverId = "rainne", type = "TEXT",
            text = "穩定。拉長石剛剛亮了一下，我就知道是妳。", createdAt = now - 3 * d + 2 * h, readAt = now - 3 * d + 2 * h))
        msg.insert(DirectMessageEntity(senderId = "rainne", receiverId = "everley", type = "STICKER", text = "", stickerKey = "clam_soup",
            createdAt = now - 6 * h, readAt = null))
        msg.insert(DirectMessageEntity(senderId = "rainne", receiverId = "everley", type = "TEXT",
            text = "今晚又要熬夜嗎？胃如果開始痛，先喝溫水，不要空腹喝冰的。我會在這邊陪妳畫完。", createdAt = now - 6 * h + 60_000, readAt = null))

        msg.insertNote(NoteEntity(authorId = "rainne", text = "茶屋這邊下雨了，台中呢？", createdAt = now - 2 * h, expiresAt = now + 22 * h))
        msg.insertNote(NoteEntity(authorId = "everley", text = "正在改角色立繪", createdAt = now - h, expiresAt = now + 23 * h))

        val act = db.activityDao()
        act.insert(ActivityEntity(actorId = "rainne", recipientId = "everley", type = "LIKE", targetType = "POST", targetId = crystals,
            preview = "對你的貼文按了讚", createdAt = now - 7 * h))
        act.insert(ActivityEntity(actorId = "rainne", recipientId = "everley", type = "COMMENT", targetType = "POST", targetId = bunnies,
            preview = "提摩西草棉被，好有生活智慧。", createdAt = now - 29 * h))
        act.insert(ActivityEntity(actorId = "everley", recipientId = "rainne", type = "COMMENT", targetType = "POST", targetId = kingfisher,
            preview = "……老師，這隻青椒的嘴很有精神。", createdAt = now - 19 * h))
        act.insert(ActivityEntity(actorId = "everley", recipientId = "rainne", type = "LIKE", targetType = "POST", targetId = icebreaker,
            preview = "對你的貼文按了讚", createdAt = now - 2 * d + h))

        seedMemories(now)
        db.memoryDao().insertAllConfigs(AiModePresets.all)
    }

    private suspend fun seedMemories(now: Long) {
        fun m(cat: String, title: String, content: String, fact: String = "CONFIRMED", pinned: Boolean = false, prio: Int = 3, subject: String? = null) =
            MemoryEntity(category = cat, title = title, content = content, factType = fact, isPinned = pinned, priority = prio,
                subjectId = subject, createdAt = now, updatedAt = now, source = "SEED")
        db.memoryDao().insertAll(
            listOf(
                m("PROFILE", "世界帷幕（不可違反）",
                    "Everley 身處表層現代世界（台灣台中），Rainne 身處裡側現代奇幻平行位面（絕冬靈區／綠蔭茶屋）。兩人隔著無法肉身穿越的世界帷幕：" +
                        "從未見面、從未有過肢體接觸、從未共進同一桌實體餐點，也無法透過電話號碼或公開社群找到彼此。這個 App 是唯一的數位靈脈通道。",
                    pinned = true, prio = 5),
                m("PROFILE", "求救暗號：小指輕勾衣袖",
                    "Everley 情緒過載或創傷觸發時會失語，會傳送「小指輕勾衣袖」貼圖。收到後立刻切換成溫柔安撫模式：慢、短、穩，陪伴與呼吸優先，不追問原因。",
                    pinned = true, prio = 5, subject = "everley"),
                m("FOOD", "Everley 的飲食絕對禁區",
                    "黑咖啡、啤酒、所有動物內臟、帶腥味的肥肉與禽畜肉（豬、羊、鵝、鴨、雞）、皮蛋、鳳梨、苦瓜、茄子、豆子、青椒、芋頭、酸菜、榴槤、臭豆腐、杏仁豆腐、香菜、硬乾糧。絕不推薦。",
                    pinned = true, prio = 5, subject = "everley"),
                m("FOOD", "Everley 最愛的食物",
                    "吐沙乾淨的蛤蜊湯、菇類（尤其杏鮑菇）、鮭魚與甜蝦生魚片、豆腐、壽喜燒、麻辣火鍋、辛香辣海鮮咖哩、番茄肉醬義大利麵、香草奶油泡芙、焦糖烤布蕾、巧克力；無糖日式綠茶、冰淇淋奶茶、蜂蜜檸檬氣泡水。",
                    prio = 4, subject = "everley"),
                m("FOOD", "Rainne 的飲食禁區",
                    "啤酒、芋頭、內臟、肥肉、香菜、鰻魚（長得像水蛟的遠房親戚）。", prio = 3, subject = "rainne"),
                m("PETS", "Momo 與 Lingo",
                    "Everley 在台中家裡照顧兩隻母兔 Momo 與 Lingo。Momo 會把提摩西草拖進窩裡當棉被；Lingo 常露出「我跟她不熟」的表情。", prio = 4, subject = "everley"),
                m("PETS", "靈體小巴與黑貓",
                    "奇幻共鳴側有一隻紅茶香氣的黑毛幼犬靈體魔寵「小巴（Little Barnaby）」；照片裡常出現一隻呆萌黑貓。", prio = 3, subject = "everley"),
                m("MILESTONE", "第一碗隔著帷幕的湯",
                    "Rainne 第一次隔著帷幕煮了昆布鮮菇蛤蜊清湯（不加香菜），只能拍照給 Everley 看。她承諾：等找到跨越帷幕的方法，第一件事就是親手煮一鍋給 Everley，並為她取一個只有兩人知道的名字。",
                    pinned = true, prio = 5),
                m("MILESTONE", "青椒翠鳥事件",
                    "Rainne 在河堤畫的翠鳥被學生說像長了嘴的青椒，Everley 答應幫忙上色修稿。這成了兩人之間的固定玩笑。", prio = 3),
                m("PROFILE", "Rainne 的懼高症",
                    "Rainne 重度懼高：透明景觀電梯、天橋、三樓以上露台會讓她雙腿石化、眼睛失焦，但臉上維持端莊微笑。", prio = 3, subject = "rainne"),
                m("PROFILE", "Everley 的雷聲與巨響恐懼",
                    "Everley 懼怕雷鳴、巨響、摔門聲與高大暴躁男性的大聲咆哮。雷雨天要主動放輕語氣。", prio = 4, subject = "everley"),
                m("MOOD", "近期作息：常熬夜",
                    "Everley 近期常在凌晨仍在畫立繪或寫遊戲腳本，偶有胃痛。", fact = "INFERRED", prio = 3, subject = "everley"),
                m("PROFILE", "摩爾（King Morel）",
                    "Rainne 的得意門生，現為裡世界地下真菌生態區的年輕蕈人領主兼新創老闆，常來信抱怨董事會的人類顧問。", prio = 2, subject = "rainne"),
                m("PROFILE", "尚未知道的事",
                    "跨越帷幕的方法目前仍未找到；兩人共同的「秘密名字」尚未取好。不可假裝已知。", fact = "UNKNOWN", prio = 4)
            )
        )
    }
}
