package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.feature.assistant.AssistantAction
import com.luc4n3x.levyra.feature.assistant.AssistantAiProvider
import com.luc4n3x.levyra.feature.assistant.AssistantCredentials
import com.luc4n3x.levyra.feature.assistant.AssistantLibraryContext
import com.luc4n3x.levyra.feature.assistant.LevyraDjAssistantClient
import com.luc4n3x.levyra.feature.assistant.MAX_ASSISTANT_PROMPT_CHARS
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.forkInnovationsCopy
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraPanelSoft
import com.luc4n3x.levyra.ui.theme.LevyraText
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.TextButton
import com.luc4n3x.levyra.feature.assistant.DjPlan
import com.luc4n3x.levyra.feature.assistant.DjSession
import com.luc4n3x.levyra.feature.assistant.DjOptions
import com.luc4n3x.levyra.feature.assistant.adaptToRoom
import com.luc4n3x.levyra.feature.assistant.applyDjPlan
import com.luc4n3x.levyra.feature.assistant.djInstruction
import com.luc4n3x.levyra.feature.assistant.djJson
import com.luc4n3x.levyra.feature.assistant.offlinePlan
import com.luc4n3x.levyra.feature.assistant.parseOfflineAssistantCommand
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.rememberSearchVoiceActions
import timber.log.Timber

private data class AssistantChatMessage(val text: String, val reply: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LevyraDjAssistantSheet(
    libraryContext: AssistantLibraryContext,
    onExecuteAction: (AssistantAction) -> String,
    onDismiss: () -> Unit,
    startConfig: Boolean = false
) {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = strings.forkInnovationsCopy()
    val scope = rememberCoroutineScope()
    val credentials = remember(context) { AssistantCredentials(context) }
    val client = remember { LevyraDjAssistantClient() }
    val session = remember(context) { DjSession(context) }
    var provider by remember { mutableStateOf(AssistantAiProvider.Offline) }
    var hasKey by remember { mutableStateOf(false) }
    var showConfig by remember { mutableStateOf(startConfig) }
    var promptDraft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var memory by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(DjOptions()) }
    var model by remember { mutableStateOf("") }
    var models by remember { mutableStateOf(emptyList<String>()) }
    var customCurve by remember { mutableStateOf(false) }
    var budget by remember { mutableStateOf(1) }
    var usage by remember { mutableStateOf("0 KB") }
    var status by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf(DjPlan()) }
    var draft by remember { mutableStateOf(emptyList<Track>()) }
    var locked by remember { mutableStateOf(emptySet<String>()) }
    var dirty by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf<com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot?>(null) }
    var working by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf<AssistantChatMessage?>(null) }
    val voice = rememberSearchVoiceActions(false, {}, {}, { promptDraft = it.take(MAX_ASSISTANT_PROMPT_CHARS) }, {})
    val offline = strings.value("offline")
    val unavailable = strings.value("djUnavailable")
    val enabled = provider != AssistantAiProvider.Offline && hasKey && budget > 0 && !LocalModePolicy.isEnabled()

    LaunchedEffect(credentials) {
        val saved = withContext(Dispatchers.IO) {
            val previous = credentials.provider()
            val ready = credentials.select(previous)
            Triple(previous, ready && credentials.apiKey(previous).isNotEmpty(), session.recall())
        }
        provider = saved.first
        hasKey = saved.second
        plan = saved.third
        memory = session.memory
        options = session.options()
        model = session.model(provider)
        budget = session.budget
        busy = false
    }

    fun launchWork(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        working = scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Timber.w("DJ operation unavailable (%s)", failure.javaClass.simpleName)
                status = unavailable
            } finally {
                usage = "${client.bytes / 1000} KB · ${client.calls} API"
                busy = false
            }
        }
    }

    fun select(option: AssistantAiProvider, key: String = "") = launchWork {
        val present = withContext(Dispatchers.IO) {
            if (!credentials.select(option, key)) null else credentials.apiKey(option).isNotEmpty()
        }
        if (present == null) status = unavailable else {
            if (key.isNotBlank() || provider != option) client.resetHistory()
            model = session.model(option)
            models = emptyList()
            provider = option
            hasKey = present
            if (key.isNotBlank()) status = option.name + " · " + strings.value("assistantApiKeyLabel") + " ✓"
        }
    }

    fun record(prompt: String, reply: String) {
        message = AssistantChatMessage(prompt, reply)
    }

    fun sendPrompt(text: String, manual: Boolean = false, measure: Boolean = false) {
        val clean = text.trim().take(MAX_ASSISTANT_PROMPT_CHARS)
        if (clean.isEmpty() && !manual) return
        val base = plan.copy(replaceLast = 0)
        val ctx = libraryContext
        launchWork {
            promptDraft = ""
            val wantsMix = manual || djInstruction(clean)
            if (!wantsMix) {
                val local = withContext(Dispatchers.Default) { parseOfflineAssistantCommand(clean, ctx) }
                if (local != null) {
                    record(clean, local.reply + " " + onExecuteAction(local.action))
                    return@launchWork
                }
            }
            val json = if (enabled && !manual) {
                val key = withContext(Dispatchers.IO) { credentials.apiKey(provider) }
                client.interpret(provider, key, clean, budget, model = model)?.let(::djJson)
            } else null
            val answer = json?.optString("reply").orEmpty().take(800)
            if (!wantsMix && json?.optBoolean("mix") != true && answer.isNotBlank()) {
                record(clean, answer)
                return@launchWork
            }
            val localPlan = if (manual) base else offlinePlan(clean, base)
            val next = if (json != null) applyDjPlan(localPlan, json) else localPlan
            val source = if (json != null) provider.name else offline
            if (enabled && json == null && !manual) status = strings.value("djFallback")
            val previous = if (draft.isEmpty() && next.replaceLast > 0) withContext(Dispatchers.Default) {
                ctx.queue()
            } else draft
            val useRoom = options.surroundings && !customCurve && next.replaceLast == 0 &&
                next.curve == DjPlan().curve && json?.has("curve") != true
            val shift = if (useRoom) session.roomShift() else null
            val adjusted = next.adaptToRoom(shift ?: 0)
            val mix = session.prepare(ctx, adjusted, previous, locked, measure, options.learn)
            if (mix.isEmpty() || next.replaceLast > 0 && mix.size != previous.size) {
                status = if (ctx.localSongs.isEmpty() && !next.downloads && mix.isEmpty()) strings.value("djChooseLocal")
                    else strings.value("relayLibraryEmpty") + " · " + source
                return@launchWork
            }
            locked = locked.intersect(mix.mapTo(hashSetOf()) { it.streamUrl })
            anchor = ctx.snapshot
            draft = mix
            dirty = false
            plan = next.copy(replaceLast = 0)
            val summary = buildList {
                add(source)
                add(strings.formatTrackCount(mix.size))
                if (useRoom) add(strings.value("djCurve") + " " + (shift?.let { if (it > 0) "+$it" else "$it" } ?: "—"))
            }
            record(clean.ifBlank { "Mix Studio" }, summary.joinToString(" · "))
        }
    }

    fun applyMix(live: Boolean) {
        if (live && (anchor == null || !libraryContext.canUpdate)) {
            status = unavailable
            return
        }
        val response = onExecuteAction(AssistantAction.ApplyMix(draft, if (live) anchor else null, options.announce))
        if (response == unavailable) {
            status = response
            return
        }
        session.remember(plan)
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = LevyraPanel) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("AI DJ · " + copy.assistantTitle, color = LevyraText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(if (enabled) provider.name + " · " + model else offline, color = LevyraMuted)
                }
                TextButton({ showConfig = !showConfig }, enabled = !busy) {
                    Icon(Icons.Rounded.Key, null)
                    Text(if (showConfig) strings.close else strings.value("settings"))
                }
            }
            if (showConfig) {
                DjControls(provider, hasKey, budget, memory, usage, busy,
                    options = options,
                    change = { next ->
                        if (options.announce && !next.announce) onExecuteAction(AssistantAction.StopAnnouncements)
                        if (options.learn != next.learn || options.surroundings != next.surroundings) dirty = true
                        session.saveOptions(next)
                        options = next
                    },
                    model = model,
                    models = models,
                    refresh = {
                        launchWork {
                            val key = withContext(Dispatchers.IO) { credentials.apiKey(provider) }
                            models = client.models(provider, key, budget)
                            if (models.isEmpty()) status = unavailable
                        }
                    },
                    use = { id ->
                        session.selectModel(provider, id)
                        model = id
                        status = ""
                    },
                    online = enabled,
                    choose = { select(it) },
                    configure = { mb, remember ->
                        session.configure(remember, mb)
                        memory = remember
                        budget = mb
                    },
                    save = { select(provider, it) },
                    test = {
                        launchWork {
                            val key = withContext(Dispatchers.IO) { credentials.apiKey(provider) }
                            val response = client.interpret(provider, key, "JSON", budget, test = true, model = model)
                            status = if (response?.let(::djJson)?.optBoolean("ok") == true)
                                strings.value("networkTestSuccess") else strings.value("djFallback")
                        }
                    },
                    delete = {
                        launchWork {
                            withContext(Dispatchers.IO) { credentials.clearApiKey(provider) }
                            client.resetHistory()
                            models = emptyList()
                            hasKey = false
                        }
                    }
                )
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(promptDraft, { promptDraft = it.take(MAX_ASSISTANT_PROMPT_CHARS) },
                        modifier = Modifier.weight(1f), enabled = !busy, maxLines = 3,
                        label = { Text("Mix Studio") }, placeholder = { Text(copy.assistantInputHint) })
                    IconButton(voice.voice, enabled = !busy) {
                        Icon(Icons.Rounded.Mic, strings.value("voice"), tint = LevyraCyan)
                    }
                    IconButton({ sendPrompt(promptDraft) }, enabled = !busy && promptDraft.isNotBlank()) {
                        Icon(Icons.AutoMirrored.Rounded.Send, copy.assistantSend, tint = LevyraCyan)
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    copy.assistantQuickPrompts.forEach { suggestion ->
                        AssistChip({ sendPrompt(suggestion) }, { Text(suggestion) }, enabled = !busy)
                    }
                }
                message?.let { exchange ->
                    Text(exchange.text + " · " + exchange.reply, color = LevyraCyan)
                }
            }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(26.dp), color = LevyraCyan)
                if (working?.isActive == true) TextButton({ working?.cancel() }) { Text(strings.cancel) }
            }
            if (status.isNotEmpty()) Text(status, color = LevyraText)
            if (!showConfig && !busy) {
                Surface(shape = RoundedCornerShape(20.dp), color = LevyraPanelSoft) {
                    Column(Modifier.padding(14.dp)) {
                        DjCurve(plan) {
                        customCurve = it.curve != DjPlan().curve
                        plan = it
                        dirty = true
                    }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15, 30, 45, 60, 90, 120).forEach { minutes ->
                                FilterChip(minutes == plan.minutes, {
                                    plan = plan.copy(minutes = minutes)
                                    dirty = true
                                }, { Text("$minutes min") })
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(plan.downloads, { plan = plan.copy(downloads = !plan.downloads); dirty = true },
                                { Text(strings.value("downloads")) })
                            FilterChip(plan.favorites, { plan = plan.copy(favorites = !plan.favorites); dirty = true },
                                { Text(strings.value("favorites")) })
                            FilterChip(plan.forgotten, { plan = plan.copy(forgotten = !plan.forgotten); dirty = true },
                                { Text(strings.value("flowForgotten")) })
                            FilterChip(plan.unique, { plan = plan.copy(unique = !plan.unique); dirty = true },
                                { Text(strings.value("djUnique")) })
                            FilterChip(plan.similar, { plan = plan.copy(similar = !plan.similar); dirty = true },
                                { Text(strings.value("moreLikeThis")) }, enabled = libraryContext.currentTrack != null)
                            if (plan.genre.isNotBlank()) FilterChip(true, { plan = plan.copy(genre = ""); dirty = true },
                                { Text(plan.genre) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button({ sendPrompt("", manual = true) }, Modifier.weight(1f)) { Text(strings.value("mixForYou")) }
                            TextButton({
                                plan = DjPlan()
                                locked = emptySet()
                                draft = emptyList()
                                message = null
                                status = ""
                                dirty = false
                            }) { Text(strings.clear) }
                        }
                        TextButton({ sendPrompt("", manual = true, measure = true) }) {
                            Text(strings.value("localScanQuick") + " · BPM")
                        }
                    }
                }
                if (draft.isNotEmpty() && !dirty) {
                    if (libraryContext.canUpdate) Button({ applyMix(true) }, Modifier.fillMaxWidth()) {
                        Text(strings.value("djLive"))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton({ applyMix(false) }) { Text(strings.value("play")) }
                        TextButton({ status = onExecuteAction(AssistantAction.QueueTracks(draft)) }) { Text(strings.value("addToQueue")) }
                    }
                    TextButton({ status = onExecuteAction(AssistantAction.CreatePlaylist("AI DJ · ${plan.minutes} min", draft)) }) {
                        Text(strings.value("mixLabSaveAsPlaylist"))
                    }
                    if (libraryContext.playing && libraryContext.canUpdate) TextButton({
                        onExecuteAction(AssistantAction.Pause)
                    }) { Text(strings.value("pause") + " · " + strings.value("djPreview")) }
                    DjTrackList(draft, locked, { uri ->
                        locked = if (uri in locked) locked - uri else locked + uri
                    }, libraryContext.playing) { status = unavailable }
                }
            }
        }
    }
}
