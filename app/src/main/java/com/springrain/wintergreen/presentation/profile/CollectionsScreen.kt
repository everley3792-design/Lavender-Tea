package com.springrain.wintergreen.presentation.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.springrain.wintergreen.domain.model.MediaType
import com.springrain.wintergreen.domain.model.SavedCollection
import com.springrain.wintergreen.presentation.appViewModel
import com.springrain.wintergreen.presentation.components.EmptyState
import com.springrain.wintergreen.presentation.components.MediaView
import com.springrain.wintergreen.presentation.navigation.AppNavigator
import com.springrain.wintergreen.presentation.theme.Palette

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CollectionsScreen(nav: AppNavigator) {
    val vm = appViewModel { CollectionsViewModel(it) }
    val cols by vm.collections.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SavedCollection?>(null) }

    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            TopAppBar(
                title = { Text("收藏與私人收藏夾") },
                navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = { IconButton({ creating = true }) { Icon(Icons.Filled.Add, "新增收藏夾") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream)
            )
        }
    ) { pad ->
        if (cols.isEmpty()) { EmptyState("還沒有收藏夾", "在貼文上長按書籤即可建立。", Modifier.padding(pad)); return@Scaffold }
        LazyVerticalGrid(GridCells.Fixed(2), Modifier.padding(pad), contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(cols, key = { it.id }) { col ->
                val cover = if (col.isDefault) saved.firstOrNull()?.media?.firstOrNull() else null
                Column(Modifier.combinedClickable(onClick = { nav.collection(col.id) }, onLongClick = { if (!col.isDefault) editing = col })) {
                    MediaView(cover?.uri, cover?.type ?: MediaType.ILLUSTRATION, cover?.illustrationKey ?: col.coverKey,
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)), showPlayBadge = false)
                    Text(col.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    Text("${col.itemCount} 則" + if (col.isDefault) "・全部收藏" else "", style = MaterialTheme.typography.labelSmall, color = Palette.Wood)
                }
            }
        }
    }

    if (creating) NameDialog("新增收藏夾", "", onDismiss = { creating = false }) { vm.create(it); creating = false }
    editing?.let { col ->
        NameDialog("編輯收藏夾", col.name, onDismiss = { editing = null }, onDelete = { vm.delete(col.id); editing = null }) { vm.rename(col.id, it); editing = null }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(onDismiss, title = { Text(title) },
        text = { OutlinedTextField(name, { name = it.take(30) }, singleLine = true, label = { Text("名稱") }) },
        confirmButton = { TextButton({ if (name.isNotBlank()) onConfirm(name.trim()) }) { Text("確定") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onDelete) { Text("刪除", color = Palette.Danger) }
                TextButton(onDismiss) { Text("取消") }
            }
        })
}

@Composable
fun CollectionDetailScreen(nav: AppNavigator, collectionId: Long) {
    val vm = appViewModel(key = "col_$collectionId") { CollectionDetailViewModel(it, collectionId) }
    val cols by vm.collections.collectAsStateWithLifecycle()
    val posts by vm.posts.collectAsStateWithLifecycle()
    val col = cols.firstOrNull { it.id == collectionId }
    Scaffold(
        containerColor = Palette.Cream,
        topBar = {
            TopAppBar(title = { Text(col?.name ?: "收藏夾") },
                navigationIcon = { IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Palette.Cream))
        }
    ) { pad ->
        val list = posts
        when {
            list == null -> Box(Modifier.padding(pad))
            list.isEmpty() -> EmptyState("收藏夾是空的", "在貼文的書籤上長按，就能放進這裡。", Modifier.padding(pad))
            else -> LazyVerticalGrid(GridCells.Fixed(3), Modifier.padding(pad), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(list, key = { it.id }) { p ->
                    val m = p.media.firstOrNull()
                    MediaView(m?.uri, m?.type ?: MediaType.ILLUSTRATION, m?.illustrationKey, Modifier.aspectRatio(1f).clickable { nav.post(p.id) })
                }
            }
        }
    }
}
