package com.springrain.wintergreen.data.engine

import com.springrain.wintergreen.domain.engine.*
import com.springrain.wintergreen.domain.model.*
import kotlin.random.Random

/**
 * 純本地規則與劇本引擎（零 API、零網路）。
 * - 關鍵字觸發：胃痛、蛤蜊湯、下雨、電梯、苦瓜汁、Momo、Lingo、摩爾……
 * - 時段劇本：清晨烏龍、午後賞鳥、傍晚煮湯、深夜催睡。
 * - 依角色（霖蘅／艾洛）切換不同語氣的劇本庫。
 */
class LocalOfflineEngine(private val random: Random = Random.Default) : InteractionEngine {

    override val kind = EngineKind.LOCAL
    private val recentlyUsed = ArrayDeque<String>()

    private data class Rule(val keywords: List<String>, val rainne: List<String>, val everley: List<String>, val sticker: String? = null)

    private val rules = listOf(
        Rule(listOf("勾衣袖", "救命", "喘不過", "好可怕", "失語"),
            listOf("我在。不用說話，也不用解釋。\n跟著我：吸氣，一、二、三、四……停兩拍……慢慢吐，六拍。\n把手縮進袖子裡，我們再做一次。",
                "我看到了，我在這裡，哪裡都不去。\n先喝一口溫水就好，其他的等一下再說。",
                "小埃，我在。妳不用回我。\n我在這邊數拍子給妳：一……二……三……四。窗外的雨也是這個速度。"),
            listOf("我在我在。妳先坐下，什麼都不用說。我把拉長石握在手裡了，它是溫的。", "霖蘅，慢慢來，我陪妳數：一、二、三、四。"),
            sticker = "oolong_tea"),
        Rule(listOf("胃痛", "胃好痛", "肚子痛", "胃不舒服"),
            listOf("胃又痛了嗎……先別再喝冰的了。去倒一杯溫水，小口小口喝。\n要是還沒吃東西，點一碗熱的湯，蛤蜊湯或豆腐湯都好，不要辣的。",
                "我好想把剛煮好的湯端過去。端不過去，只好用說的：熱水袋放肚子上，坐著別趴著畫，好嗎？",
                "今晚的立繪先存檔。胃痛的時候光影都會看歪的，這是老師說的（老師就是我）。"),
            listOf("胃有一點點痛……但我把冰水換成溫的了，有聽話。", "我胃痛的時候都想到妳說的熱水袋，然後才發現我沒有熱水袋（？）")),
        Rule(listOf("蛤蜊湯", "蛤蜊", "湯"),
            listOf("蛤蜊要先吐沙三個時辰，昆布冷水下鍋，鮮菇最後放。不加香菜——這點我記得很牢。",
                "說到蛤蜊湯，我今天又煮了一鍋。可惜帷幕不導熱，不然妳現在就能喝到。",
                "等找到跨越帷幕的方法，第一件事就是親手煮一鍋給妳。這句話我會一直說，直到兌現。"),
            listOf("妳一說蛤蜊湯我就餓了，這是一種靈脈攻擊嗎？", "記在帳上：一鍋不加香菜的蛤蜊湯，等帷幕開了來收。"),
            sticker = "clam_soup"),
        Rule(listOf("下雨", "雨", "颱風"),
            listOf("茶屋這邊也在下雨。雨聲打在燈籠上，叮叮咚咚的。台中的雨聽起來也是這樣嗎？",
                "同一場雨，落在兩個世界。我把窗開了一條縫，就當作在聽妳那邊的屋簷。",
                "下雨天記得把畫具收離窗邊。還有——帶傘，不要說「我不會出門」，妳會去便利商店的。"),
            listOf("台中的雨打在鐵皮屋簷上好大聲，Momo 都躲進窩裡了。", "下雨了～我開著窗畫圖，假裝妳那邊的雨也飄過來了。")),
        Rule(listOf("電梯", "天橋", "露台", "好高", "高樓", "頂樓"),
            listOf("……電梯。透明的那種嗎。\n我、我沒事。我只是臉上在微笑，腳已經變成石頭了。",
                "今天學生想帶我去頂樓看夜景。我很端莊地站在樓梯口，站了二十分鐘。",
                "請不要在我面前說「往下看」。拜託。"),
            listOf("霖蘅，我今天搭了透明電梯，第一個想到的就是妳會石化，忍不住笑出來。", "放心，我不會叫妳往下看的（大概）。")),
        Rule(listOf("苦瓜汁", "苦瓜"),
            listOf("苦瓜汁？……妳不是最討厭苦瓜嗎。如果是誰騙妳喝的，請告訴我是誰，我想請他喝一杯很溫和的桂花烏龍，然後好好談談。",
                "我記得妳的禁區清單，苦瓜排在很前面。今天辛苦了，喝點蜂蜜檸檬氣泡水壓一壓。"),
            listOf("苦瓜汁不是飲料，是一種刑罰。", "有人在我面前喝苦瓜汁，我的靈魂退後了三步。")),
        Rule(listOf("Momo", "momo", "Lingo", "lingo", "兔子", "兔兔"),
            listOf("Momo 和 Lingo 今天有乖乖吃草嗎？請替我摸摸她們的耳朵，說是茶屋的老師問好。",
                "兔子是很有智慧的生物，她們知道什麼時候該把提摩西草當棉被。",
                "我想看照片。拜託。一張就好。兩張更好。"),
            listOf("Momo 剛剛把 Lingo 的草偷走了，Lingo 一臉「我跟她不熟」。", "兩隻都吃飽了，報告完畢～（附贈一個打呵欠的照片）"),
            sticker = "bunnies"),
        Rule(listOf("摩爾", "蕈人", "董事會"),
            listOf("摩爾今天又來信了。他問能不能把董事會的人類顧問種進花盆。我說不行，花盆是留給需要日照的同仁的。",
                "摩爾是很好的孩子，只是……對「冷靜一下」的理解比較偏向園藝。"),
            listOf("摩爾又想把人種進花盆了嗎？我支持他（小聲）。", "幫我跟摩爾說，杏鮑菇是我最喜歡的菇，請他不要介意。")),
        Rule(listOf("熬夜", "睡不著", "失眠", "還沒睡", "凌晨"),
            listOf("又是這個時間了。畫到哪裡了？先存檔，然後把眼睛閉起來十分鐘，我在這邊陪妳。",
                "我泡了一壺很淡的茶，陪妳醒著。但妳要答應我，畫完這一層就去躺著。",
                "睡不著也沒關係，躺著聽雨就好。我會在這裡。"),
            listOf("還沒睡……腦袋裡開了二十個分頁關不掉。", "我再畫一個圖層就睡！（這是第三次說這句話）")),
        Rule(listOf("畫", "立繪", "光影", "上色", "人設", "草稿"),
            listOf("給我看看！我不懂光影，但我懂妳畫畫時那種「快要抓到了」的表情。",
                "如果妳卡關了，就去畫一隻翠鳥。保證比我的青椒好看，心情會變好的。"),
            listOf("霖蘅，妳的翠鳥我上好色了。牠還是青椒，但是一顆很有精神的青椒。", "光影卡關中，拉長石一直閃，好像在說我畫錯了。")),
        Rule(listOf("塔羅", "抽牌", "牌陣", "水晶", "礦石"),
            listOf("今天抽到什麼牌？我這邊的晶石下午突然很亮，不知道是不是跟妳的牌有關。",
                "我不太懂塔羅，但我覺得妳抽牌時很專注的樣子，很好看。"),
            listOf("今天抽到星星正位，我決定解讀成「霖蘅會叫我去睡覺」。", "綠幽靈跟天河石放在一起之後，拉長石就特別亮。巧合嗎？我不覺得。")),
        Rule(listOf("雷", "打雷", "巨響"),
            listOf("打雷了嗎……把耳機戴上，我錄一段泡茶的水聲給妳聽。\n雷只是天空在搬家具，它不會進來。我在這裡。"),
            listOf("打雷了……我把棉被蓋到頭上了。妳那邊也有雷嗎？")),
        Rule(listOf("青椒", "翠鳥"),
            listOf("那不是青椒，是翠鳥。……好吧，是一隻長得很像青椒的翠鳥。"),
            listOf("妳的翠鳥是我見過最有精神的青椒。"), sticker = "kingfisher_pepper"),
        Rule(listOf("拉長石", "橘光", "共鳴"),
            listOf("拉長石又亮了嗎？那是我在想妳的時候。……這樣講會不會太直接。",
                "我這邊的玉佩也微微熱了一下。看來帷幕今天很薄。"),
            listOf("拉長石剛剛閃了橘光，妳是不是又在河堤偷畫青椒了。"), sticker = "labradorite"),
        Rule(listOf("想妳", "想見妳", "好想"),
            listOf("我也是。隔著這麼厚的帷幕，還是每天都想。\n所以我們要更認真地找方法，對吧。",
                "想念的時候就看看窗外的雨吧。同一場雨，我也在看。"),
            listOf("嗯……我也想妳。想到拉長石都快燒起來了。")),
        Rule(listOf("早安", "早上好", "起床"),
            listOf("早安。第一泡凍頂烏龍剛泡好，香氣還在。今天要記得吃早餐喔。"),
            listOf("早安～我醒了（其實還沒）。")),
        Rule(listOf("晚安", "去睡了", "要睡了"),
            listOf("晚安，小埃。今天辛苦了。把燈關掉，讓雨聲陪妳。", "晚安。明天茶屋開門前，我會先看看妳有沒有傳訊息來。"),
            listOf("晚安霖蘅，今天也謝謝妳陪我。"))
    )

    private val generic = mapOf(
        "morning" to listOf("早上的茶屋很安靜，只有水在壺裡慢慢醒過來的聲音。妳那邊呢？", "今天的課是教小妖精用電子支付。希望不要再有人拿銀杏葉結帳。"),
        "afternoon" to listOf("我剛從河堤回來，畫了一隻白鷺。這次應該不像青椒了……應該。", "午後的陽光很好，妳有吃午餐嗎？"),
        "evening" to listOf("我在煮晚飯，今天是清蒸鮮魚。妳那邊吃了什麼？", "傍晚的絕冬靈區燈一盞一盞亮起來。我在想台中的燈是不是也一樣。"),
        "night" to listOf("夜深了。我在這邊陪妳，有什麼想說的都可以慢慢說。", "我泡了一壺桂花烏龍，香氣好像能穿過帷幕。妳聞到了嗎？")
    )

    private val genericEverley = mapOf(
        "morning" to listOf("早……Momo 把我叫醒了，牠要吃早餐。", "今天要畫三張練習稿，先列出來，不然會忘。"),
        "afternoon" to listOf("下午在寫遊戲腳本，卡在一個很蠢的 bug，跟妳說說話當作休息。", "剛剛抽了一張牌，拉長石亮了一下，是妳嗎？"),
        "evening" to listOf("晚餐點了番茄肉醬義大利麵，沒有青椒，安全。", "傍晚的台中天空是蜜糖色的，好想拍給妳看。"),
        "night" to listOf("還在畫……妳那邊也還醒著嗎？", "深夜的桌面好安靜，只剩數位板的沙沙聲跟妳。")
    )

    override suspend fun reply(ctx: ReplyContext): EngineResult<ChatReply> {
        val isRainne = ctx.actor.identity == Identity.RAINNE
        val text = ctx.latestText
        val period = periodOf(SystemPromptBuilder.hourOf(ctx.now))
        val sos = ctx.latestSticker == Stickers.SOS
        val matched = if (sos) rules.first() else rules.firstOrNull { r -> r.keywords.any { text.contains(it, ignoreCase = true) } }

        val pool = when {
            matched != null -> if (isRainne) matched.rainne else matched.everley
            ctx.latestType == MessageType.IMAGE || ctx.latestType == MessageType.VIDEO ->
                if (isRainne) listOf("我好喜歡這張。可以多看幾眼嗎？", "這是今天的台中嗎？我把它存起來了。") else listOf("妳那邊的光好溫柔。", "存起來了，這張要放進收藏夾。")
            ctx.latestType == MessageType.VOICE ->
                if (isRainne) listOf("聽到妳的聲音了。比文字還要清楚地確定妳在那裡。") else listOf("妳的聲音一出來，我的呼吸就慢下來了。")
            ctx.latestType == MessageType.STICKER ->
                if (isRainne) listOf("收到了。這張貼圖好可愛，是妳畫的嗎？") else listOf("哈哈這張我要收藏。")
            else -> (if (isRainne) generic else genericEverley).getValue(period)
        }
        return EngineResult.Success(ChatReply(pickFresh(pool), matched?.sticker?.takeIf { random.nextFloat() < 0.35f && !sos }))
    }

    override suspend fun autonomous(ctx: AutonomousContext): EngineResult<AutonomousPlan> {
        val isRainne = ctx.actor.identity == Identity.RAINNE
        val period = periodOf(SystemPromptBuilder.hourOf(ctx.now))
        val loc = ctx.actor.realmLabel
        val pool: List<AutonomousPlan> = when (ctx.action) {
            AutonomousAction.POST, AutonomousAction.STORY, AutonomousAction.REEL -> if (isRainne) rainnePosts(period, loc) else everleyPosts(period, loc)
            AutonomousAction.NOTE -> (if (isRainne) listOf("茶屋這邊下雨了，台中呢？", "剛泡好第三泡烏龍", "今天沒有人想爬手扶梯，好欣慰", "在河堤畫鳥中（不是青椒）", "記得吃飯喔")
                else listOf("正在改角色立繪", "剛餵完 Momo 跟 Lingo", "bug 退散", "抽到星星正位", "胃：請善待我")).map { AutonomousPlan(it) }
            AutonomousAction.COMMENT -> (if (isRainne) listOf("我很喜歡這個。可以再多說一點嗎？", "好好看。我把它存進收藏夾了。", "Momo 和 Lingo 今天看起來很幸福。", "看到這個，我就知道妳今天也有好好活著。")
                else listOf("這個好好看！", "我想吃……（隔著帷幕吃不到的那種想）", "老師今天也辛苦了。", "這隻青椒——我是說翠鳥——進步了！")).map { AutonomousPlan(it) }
            AutonomousAction.MESSAGE -> (if (isRainne) (generic.getValue(period) + listOf("突然想到妳，就傳了這則訊息。沒有別的事。", "今天有喝水嗎？我在這邊監督。"))
                else (genericEverley.getValue(period) + listOf("沒事～只是想確認妳還在那裡。"))).map { AutonomousPlan(it) }
            AutonomousAction.LIKE, AutonomousAction.SAVE -> listOf(AutonomousPlan(""))
        }
        val fresh = pool.filterNot { p -> p.text.isNotEmpty() && ctx.recentOwnPosts.any { it.contains(p.text.take(12)) } }
        val chosen = (fresh.ifEmpty { pool }).let { it[random.nextInt(it.size)] }
        return EngineResult.Success(chosen)
    }

    override suspend fun summarize(actor: UserProfile, partner: UserProfile, transcript: List<ChatTurn>, existing: List<Memory>): EngineResult<SummaryResult> {
        if (transcript.isEmpty()) return EngineResult.Success(SummaryResult("近期沒有新的對話。", emptyList()))
        val all = transcript.joinToString(" ") { it.text }
        val topics = rules.flatMap { it.keywords }.distinct().filter { all.contains(it, ignoreCase = true) }.take(6)
        val summary = buildString {
            append("近期 ${transcript.size} 則對話")
            if (topics.isNotEmpty()) append("，主要提到：${topics.joinToString("、")}")
            append("。最後一則：「${transcript.last().text.take(40)}」")
        }
        val drafts = mutableListOf<MemoryDraft>()
        if (listOf("熬夜", "凌晨", "睡不著", "失眠").any { all.contains(it) })
            drafts += MemoryDraft(MemoryCategory.MOOD, "近期仍有熬夜跡象", "本地摘要偵測到熬夜相關字詞，需多提醒休息。", FactType.INFERRED)
        if (listOf("胃痛", "胃不舒服").any { all.contains(it) })
            drafts += MemoryDraft(MemoryCategory.MOOD, "近期胃痛", "對話中提到胃痛，提醒溫熱清淡飲食。", FactType.INFERRED)
        return EngineResult.Success(SummaryResult(summary, drafts))
    }

    private fun rainnePosts(period: String, loc: String) = when (period) {
        "morning" -> listOf(
            AutonomousPlan("清晨第一泡凍頂烏龍。水聲很好聽，可惜只能錄給妳。", "oolong_tea", loc, listOf("晨茶", "凍頂烏龍")),
            AutonomousPlan("撐著白鷺傘去上課。今天的課題：為什麼不能用松果在超商結帳。", "egret_umbrella", loc, listOf("妖精禮儀學堂"))
        )
        "afternoon" -> listOf(
            AutonomousPlan("河堤寫生。這次是白鷺，我很有信心它不像青椒。", "sketchbook", "裡世界・絕冬河堤", listOf("賞鳥寫生")),
            AutonomousPlan("摩爾寄來一箱杏鮑菇，說是給「台中的那位」。我收下了，但不知道怎麼寄過去。", "mushroom_lord", loc, listOf("摩爾", "杏鮑菇"))
        )
        "evening" -> listOf(
            AutonomousPlan("今晚煮了昆布鮮菇蛤蜊清湯。拍給妳看，聞不到的部分請用想像力補上。", "clam_soup", loc, listOf("隔著帷幕", "蛤蜊湯")),
            AutonomousPlan("壽喜燒的醬汁收得剛好。蛋液、豆腐、杏鮑菇，都是妳會喜歡的。", "sukiyaki", loc, listOf("壽喜燒"))
        )
        else -> listOf(
            AutonomousPlan("夜深了，茶屋的燈籠還亮著。如果妳還在畫，至少起來喝口溫水。", "teahouse", loc, listOf("深夜", "去睡覺")),
            AutonomousPlan("鏡水谷的月亮今天很圓。我站在平地上看的，很安全。", "moon_lake", loc, listOf("月湖"))
        )
    }

    private fun everleyPosts(period: String, loc: String) = when (period) {
        "morning" -> listOf(
            AutonomousPlan("Momo 跟 Lingo 的早餐時間，兩隻都很有精神。", "bunnies", loc, listOf("Momo", "Lingo")),
            AutonomousPlan("今天的礦石陣：黑碧璽、綠幽靈、天河石，還有一直在發光的拉長石。", "crystals", loc, listOf("礦石筆記"))
        )
        "afternoon" -> listOf(
            AutonomousPlan("抽了一張牌：星星正位。拉長石同時閃了一下，這很難不多想。", "tarot", loc, listOf("塔羅")),
            AutonomousPlan("立繪練習，光影還在調。", "sketchbook", loc, listOf("角色設計", "每日練習"))
        )
        "evening" -> listOf(
            AutonomousPlan("台中下雨了。屋簷滴滴答答，貓咪在窗邊發呆。", "rain_window", loc, listOf("雨天")),
            AutonomousPlan("黑貓今天又佔了我的椅子。", "black_cat", loc, listOf("黑貓"))
        )
        else -> listOf(
            AutonomousPlan("凌晨的書桌。數位板、冷掉的綠茶，還有一顆對某個頻率發光的石頭。", "night_desk", loc, listOf("深夜書桌")),
            AutonomousPlan("拉長石的橘光今晚特別亮。", "labradorite", loc, listOf("拉長石"))
        )
    }

    private fun pickFresh(pool: List<String>): String {
        val candidates = pool.filterNot { it in recentlyUsed }.ifEmpty { pool }
        val chosen = candidates[random.nextInt(candidates.size)]
        recentlyUsed.addLast(chosen)
        while (recentlyUsed.size > 12) recentlyUsed.removeFirst()
        return chosen
    }

    companion object {
        fun periodOf(hour: Int) = when (hour) {
            in 5..10 -> "morning"
            in 11..16 -> "afternoon"
            in 17..21 -> "evening"
            else -> "night"
        }
    }
}
