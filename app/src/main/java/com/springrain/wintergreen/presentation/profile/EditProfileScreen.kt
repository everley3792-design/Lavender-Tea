package com.springrain.wintergreen.presentation.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.Avatar
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette
import kotlinx.coroutines.launch

/** 編輯目前身份的完整人物資料（人設資料同時是 AI 系統提示詞的來源）。 */
@Composable
fun EditProfileScreen(nav: AppNavigator, userId: String) {
    val vm = appViewModel(key = "profile_$userId") { ProfileViewModel(it, userId) }
    val user by vm.user.collectAsStateWithLifecycle()
    val u = user ?: return
    val scope = rememberCoroutineScope()
    var draft by remember(u.id) { mutableStateOf(u) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.importAvatar(uri)?.let { draft = draft.copy(avatarUri = it) } }
    }

    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            TopAppBar(
                title = { Text("編輯個人檔案") },
                navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = { TextButton({ vm.save(draft); nav.back() }) { Text("儲存") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream)
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(draft, 96.dp, modifier = Modifier.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                Row {
                    TextButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("更換大頭貼") }
                    if (draft.avatarUri != null) TextButton({ draft = draft.copy(avatarUri = null) }) { Text("改回手繪頭像", color = Palette.Wood) }
                }
            }
            Field("顯示名稱", draft.displayName) { draft = draft.copy(displayName = it) }
            Field("帳號（不含 @）", draft.handle) { draft = draft.copy(handle = it.trim().removePrefix("@")) }
            Field("暱稱", draft.nicknames) { draft = draft.copy(nicknames = it) }
            Field("代名詞", draft.pronouns) { draft = draft.copy(pronouns = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("年齡", draft.age, Modifier.weight(1f)) { draft = draft.copy(age = it) }
                NumField("身高 cm", draft.heightCm, Modifier.weight(1f)) { draft = draft.copy(heightCm = it) }
                NumField("體重 kg", draft.weightKg, Modifier.weight(1f)) { draft = draft.copy(weightKg = it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("生日", draft.birthday, Modifier.weight(1f)) { draft = draft.copy(birthday = it) }
                Field("MBTI", draft.mbti, Modifier.weight(1f)) { draft = draft.copy(mbti = it.uppercase()) }
            }
            Field("所在世界標籤", draft.realmLabel) { draft = draft.copy(realmLabel = it) }
            Field("自我介紹", draft.bio, lines = 3) { draft = draft.copy(bio = it) }
            Field("外貌", draft.appearance, lines = 4) { draft = draft.copy(appearance = it) }
            Field("個性", draft.personality, lines = 4) { draft = draft.copy(personality = it) }
            Field("背景", draft.background, lines = 5) { draft = draft.copy(background = it) }
            Field("喜歡", draft.likes, lines = 3) { draft = draft.copy(likes = it) }
            Field("不喜歡", draft.dislikes, lines = 3) { draft = draft.copy(dislikes = it) }
            Field("寵物", draft.pets, lines = 2) { draft = draft.copy(pets = it) }
            Text("人物資料會直接寫入 AI 系統提示詞的人設層；本地模式則用於規則引擎的稱呼與語氣。", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), lines: Int = 1, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, modifier, label = { Text(label) }, singleLine = lines == 1, minLines = lines)
}

@Composable
private fun NumField(label: String, value: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(text, { t -> text = t.filter(Char::isDigit).take(3); text.toIntOrNull()?.let(onChange) }, modifier,
        label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}
