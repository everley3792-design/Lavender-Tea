package com.springrain.wintergreen.presentation.navigation

import androidx.navigation.NavHostController

object Routes {
    const val HOME = "home"
    const val EXPLORE = "explore?q={q}"
    const val CREATE = "create?kind={kind}&editId={editId}"
    const val REELS = "reels"
    const val PROFILE = "profile/{userId}"
    const val POST = "post/{postId}"
    const val STORY = "story/{authorId}?highlight={highlight}&archive={archive}"
    const val INBOX = "inbox"
    const val CHAT = "chat?focus={focus}"
    const val CALL = "call?mode={mode}"
    const val ACTIVITY = "activity"
    const val SETTINGS = "settings"
    const val AI_SETTINGS = "settings/ai"
    const val MEMORY = "memory"
    const val EDIT_PROFILE = "edit-profile"
    const val COLLECTIONS = "collections"
    const val COLLECTION = "collection/{id}"
    const val DRAFTS = "drafts"
    const val STORY_ARCHIVE = "story-archive"
}

/** 型別安全的導覽包裝，讓畫面不直接操作路由字串。 */
class AppNavigator(val nav: NavHostController) {
    fun back() = nav.popBackStack()
    fun home() = nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true }; launchSingleTop = true }
    fun explore(q: String = "") = nav.navigate("explore?q=$q")
    fun create(kind: String = "post", editId: Long = -1L) = nav.navigate("create?kind=$kind&editId=$editId")
    fun reels() = nav.navigate(Routes.REELS)
    fun profile(userId: String) = nav.navigate("profile/$userId")
    fun post(id: Long) = nav.navigate("post/$id")
    fun story(authorId: String, highlight: Long = -1L, archive: Boolean = false) = nav.navigate("story/$authorId?highlight=$highlight&archive=$archive")
    fun inbox() = nav.navigate(Routes.INBOX)
    fun chat(focus: Long = -1L) = nav.navigate("chat?focus=$focus") { launchSingleTop = true }
    fun call(mode: String = "out") = nav.navigate("call?mode=$mode") { launchSingleTop = true }
    fun activity() = nav.navigate(Routes.ACTIVITY)
    fun settings() = nav.navigate(Routes.SETTINGS)
    fun aiSettings() = nav.navigate(Routes.AI_SETTINGS)
    fun memory() = nav.navigate(Routes.MEMORY)
    fun editProfile() = nav.navigate(Routes.EDIT_PROFILE)
    fun collections() = nav.navigate(Routes.COLLECTIONS)
    fun collection(id: Long) = nav.navigate("collection/$id")
    fun drafts() = nav.navigate(Routes.DRAFTS)
    fun storyArchive() = nav.navigate(Routes.STORY_ARCHIVE)

    /** 通知與活動紀錄的 deep link（例："post/12"、"chat?focus=3"、"reels"）。 */
    fun deepLink(route: String) {
        when {
            route.startsWith("post/") -> route.removePrefix("post/").toLongOrNull()?.let { post(it) }
            route.startsWith("chat") -> chat(route.substringAfter("focus=", "-1").toLongOrNull() ?: -1L)
            route == "reels" -> reels()
            route == "home" -> home()
            else -> runCatching { nav.navigate(route) }
        }
    }
}
