package com.pinkhighland.manor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.TitleBar
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pinkhighland.manor.Ids
import com.pinkhighland.manor.data.Butler
import com.pinkhighland.manor.data.ManorData
import kotlinx.coroutines.launch

private data class Msg(val fromUser: Boolean, val text: String, val gotoKey: String? = null)

/** AI 管家：离线讲解，只引用馆方资料，不编造。 */
@Composable
fun ButlerWindow() {
    val ctx = LocalContext.current
    val nav = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val all = remember { ctx.relics() }
    val current = all.firstOrNull { it.key == Shared.currentKey } ?: all.first()
    val msgs = remember { mutableStateListOf(Msg(false, Butler.GREETING)) }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    fun ask(q: String) {
        val t = q.trim(); if (t.isEmpty()) return
        msgs += Msg(true, t)
        val r = Butler.answer(t, all.firstOrNull { it.key == Shared.currentKey } ?: current, all)
        msgs += Msg(false, r.text, r.gotoKey)
        input = ""
    }
    // 从手册 / 3D 窗口带过来的问题
    LaunchedEffect(Shared.pendingQuestion) { Shared.pendingQuestion?.let { ask(it); Shared.pendingQuestion = null } }
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1) }

    Column(Modifier.fillMaxSize()) {
        TitleBar(title = { Text("AI 管家 · The Butler") })
        Text(
            "正在看：《${current.short}》 · 离线讲解，只按馆方资料回答",
            style = PicoTheme.typography.bodySmall, color = PicoTheme.colorScheme.labelTertiary,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(msgs) { m ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start) {
                    Text(if (m.fromUser) "你" else "管家 Reginald", style = PicoTheme.typography.labelSmall, color = if (m.fromUser) PicoTheme.colorScheme.labelTertiary else Brand.Gold)
                    Spacer(Modifier.height(2.dp))
                    Text(m.text, style = PicoTheme.typography.bodyMediumMultiline, modifier = Modifier.widthIn(max = 480.dp))
                    m.gotoKey?.let { k ->
                        val zone = ManorData.relic(ctx, k)?.zone
                        if (zone != null) {
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = {
                                Shared.stopId = zone; Shared.inManor = true
                                scope.launch { nav.openStage(id = Ids.MANOR, style = StageStyle.Full) }
                            }) { Text("带我去${ManorData.FLOORS[zone]?.substringBefore(" ·") ?: "那一层"}") }
                        }
                    }
                }
            }
        }
        LazyRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Butler.suggestions(current)) { s -> ButtonChip(label = { Text(s) }, onClick = { ask(s) }) }
        }
        Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("问一件藏品：它是什么、怎么看、在哪一层") })
            Button(onClick = { ask(input) }, enabled = input.isNotBlank()) { Text("问") }
        }
    }
}
