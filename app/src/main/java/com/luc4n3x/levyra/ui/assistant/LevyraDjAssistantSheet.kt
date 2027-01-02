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
import com.luc4n3x.levyra.feature.assistant.DjDiary
import com.luc4n3x.levyra.feature.assistant.DjShelf
import com.luc4n3x.levyra.feature.assistant.DjRequest
import com.luc4n3x.levyra.feature.assistant.DjVerb
import com.luc4n3x.levyra.feature.assistant.djRequest
import com.luc4n3x.levyra.viewmodel.downloadKeyFor
import com.luc4n3x.levyra.feature.assistant.djResults
import com.luc4n3x.levyra.feature.assistant.DjDiaryStore
import com.luc4n3x.levyra.feature.assistant.DjReport
import com.luc4n3x.levyra.feature.assistant.DjLocalOptions
import com.luc4n3x.levyra.feature.assistant.DjOptions
import com.luc4n3x.levyra.feature.assistant.DjModel
import com.luc4n3x.levyra.feature.assistant.DjStyle
import com.luc4n3x.levyra.feature.assistant.DjRecall
import com.luc4n3x.levyra.feature.assistant.DjCloudOptions
import com.luc4n3x.levyra.feature.assistant.djFollowUp
import com.luc4n3x.levyra.feature.assistant.djRecall
import com.luc4n3x.levyra.feature.assistant.keepFirst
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
    startConfig: Boolean = false,
    startTool: DjTool? = null
) {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = strings.forkInnovationsCopy()
    val scope = rememberCoroutineScope()
    val credentials = remember(context) { AssistantCredentials(context) }
    val client = remember { LevyraDjAssistantClient() }
    val session = remember(context) { DjSession(context) }
    val localModel = session.tools.localModel
    val diaryStore = remember(context) { DjDiaryStore(context) }
    var localSettings by remember { mutableStateOf(DjLocalOptions()) }
    var report by remember { mutableStateOf<DjReport?>(null) }
    var downloading by remember { mutableStateOf<Int?>(null) }
    var shelf by remember { mutableStateOf(DjShelf()) }
    var temporary by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(emptyList<Track>()) }
    var pendingDownload by remember { mutableStateOf(emptyList<Track>()) }
    var diary by remember { mutableStateOf(DjDiary()) }
    var provider by remember { mutableStateOf(AssistantAiProvider.Offline) }
    var hasKey by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf(startTool) }
    var showConfig by remember { mutableStateOf(startConfig) }
    var promptDraft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var memory by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(DjOptions()) }
    var model by remember { mutableStateOf("") }
    var models by remember { mutableStateOf(emptyList<DjModel>()) }
    var cloud by remember { mutableStateOf(DjCloudOptions()) }
    var providersWithKeys by remember { mutableStateOf(emptySet<AssistantAiProvider>()) }
    var liveMode by remember { mutableStateOf(false) }
    var charging by remember { mutableStateOf(false) }
    var cacheBytes by remember { mutableStateOf(0L) }
    var customCurve by remember { mutableStateOf(false) }
    var budget by remember { mutableStateOf(1) }
    var usage by remember { mutableStateOf("0 KB") }
    var status by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(DjStyle.Standard) }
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
    val localChat = provider == AssistantAiProvider.Offline && localSettings.active

    fun saving() = if (provider == AssistantAiProvider.Offline) localSettings.remember else shelf.enabled

    suspend fun switchChat(next: DjDiary, ephemeral: Boolean) {
        client.resetHistory()
        session.cloud.reset()
        temporary = ephemeral
        diary = next
        message = next.turns.lastOrNull()?.let { AssistantChatMessage(it.first, it.second) }
        promptDraft = ""
        status = ""
        draft = emptyList()
        locked = emptySet()
        anchor = null
        dirty = false
        customCurve = false
        results = emptyList()
        pendingDownload = emptyList()
        plan = if (ephemeral) DjPlan() else next.mix ?: session.recall()
        showHistory = false
        tool = null
    }

    LaunchedEffect(credentials) {
        val saved = withContext(Dispatchers.IO) {
            val previous = credentials.provider()
            val ready = credentials.select(previous)
            Triple(previous, ready && credentials.apiKey(previous).isNotEmpty(), session.recall())
        }
        provider = saved.first
        localSettings = localModel.options()
        try {
            shelf = diaryStore.load(saved.first)
            if (saving()) diary = shelf.diary()
            message = diary.turns.lastOrNull()?.let { AssistantChatMessage(it.first, it.second) }
        } catch (_: org.json.JSONException) {
            status = strings.value("djConversation") + " · " + unavailable
        }
        hasKey = saved.second
        plan = diary.mix ?: saved.third
        memory = session.memory
        options = session.options()
        model = session.model(provider)
        budget = session.budget
        liveMode = session.tools.live
        charging = session.tools.charging
        cloud = session.cloud.options(provider)
        models = session.cloud.cached(provider)
        providersWithKeys = withContext(Dispatchers.IO) {
            AssistantAiProvider.entries.filterTo(mutableSetOf()) { credentials.apiKey(it).isNotBlank() }
        }
        busy = false
    }

    LaunchedEffect(showConfig, busy, models) {
        if (showConfig && !busy) {
            report = localModel.report()
            cacheBytes = session.tools.cacheBytes()
        }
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
            } catch (failure: LinkageError) {
                Timber.w("DJ native library unavailable (%s)", failure.javaClass.simpleName)
                status = unavailable
            } catch (failure: Exception) {
                Timber.w("DJ operation unavailable (%s)", failure.javaClass.simpleName)
                status = unavailable
            } finally {
                usage = "${client.bytes / 1000} KB · ${client.calls} API" + client.usage.label()
                busy = false
            }
        }
    }

    fun select(option: AssistantAiProvider, key: String = "") = launchWork {
        val present = withContext(Dispatchers.IO) {
            if (!credentials.select(option, key)) null else credentials.apiKey(option).isNotEmpty()
        }
        if (present == null) status = unavailable else {
            if (key.isNotBlank() || provider != option) {
                shelf = diaryStore.load(option)
                val keep = if (option == AssistantAiProvider.Offline) localSettings.remember else shelf.enabled
                switchChat(if (keep) shelf.diary() else DjDiary(), false)
            }
            if (key.isNotBlank()) session.cloud.forgetKey(option)
            if (present) providersWithKeys = providersWithKeys + option
            model = session.model(option)
            cloud = session.cloud.options(option)
            models = session.cloud.cached(option)
            provider = option
            hasKey = present
            if (key.isNotBlank()) {
                status = option.name + " · " + strings.value("assistantApiKeyLabel") + " ✓"
                if (cloud.autoLoad && present && budget > 0 && !LocalModePolicy.isEnabled()) {
                    models = session.cloud.refresh(option, credentials, client, budget)
                    if (models.isEmpty()) status += " · " + strings.value("djModel") + " " + unavailable
                }
            }
        }
    }

    fun record(prompt: String, reply: String) {
        message = AssistantChatMessage(prompt, reply)
    }

    suspend fun saveDiary(next: DjDiary) {
        if (saving()) diaryStore.save(next, provider, temporary)?.let { shelf = it }
        diary = next
    }

    suspend fun finishTurn(question: String, answer: String, mix: DjPlan? = diary.mix) {
        record(question, answer)
        saveDiary(diary.append(question, answer, mix))
    }

    fun previewDownload(tracks: List<Track>) {
        val access = libraryContext.music ?: return
        when {
            LocalModePolicy.isEnabled() -> status = strings.value("djLocalNetwork")
            tracks.none(access::eligible) -> status = if (tracks.any { downloadKeyFor(it) in access.running })
                strings.value("downloadInProgress") else strings.value("alreadyOffline")
            else -> pendingDownload = tracks
        }
    }

    suspend fun findMusic(question: String, request: DjRequest, ctx: AssistantLibraryContext) {
        val found = ctx.djResults(request, results)
        if (request.query.isNotBlank() || request.verb == DjVerb.Find) results = found
        val reply = when {
            found.isEmpty() -> strings.value("relayLibraryEmpty")
            request.verb == DjVerb.Play -> {
                val track = found.first()
                val queue = if (request.query.isBlank() || request.artist) found else listOf(track)
                onExecuteAction(AssistantAction.PlayTracks(queue)) + " · " + track.title
            }
            else -> strings.formatTrackCount(found.size) + " · " + found.first().title
        }
        finishTurn(question, reply)
        if (request.verb == DjVerb.Download && found.isNotEmpty()) previewDownload(found)
    }

    fun sendPrompt(
        text: String,
        manual: Boolean = false,
        measure: Boolean = false,
        recall: DjRecall? = null,
        search: Boolean = false
    ) {
        val clean = text.trim().take(MAX_ASSISTANT_PROMPT_CHARS)
        if (clean.isEmpty() && !manual) return
        val base = plan.copy(replaceLast = 0)
        val ctx = libraryContext
        launchWork {
            promptDraft = ""
            tool = null
            val range = recall ?: if (manual || search) null else djRecall(clean, System.currentTimeMillis())
            if (!manual && range == null && ctx.music != null) {
                val request = if (search) DjRequest(DjVerb.Find, clean)
                    else djRequest(clean, ctx.currentTrack?.artist, results.isNotEmpty())
                if (request != null) {
                    findMusic(clean, request, ctx)
                    return@launchWork
                }
            }
            if (range != null) {
                val recalled = session.tools.history(range, ctx)
                draft = recalled.songs
                locked = emptySet()
                dirty = false
                anchor = ctx.snapshot
                finishTurn(clean, recalled.summary.ifBlank { strings.value("recognitionNoMatch") })
                return@launchWork
            }
            val wantsMix = manual || djInstruction(clean) || ((draft.isNotEmpty() || localChat && diary.mix != null) && djFollowUp(clean))
            if (!wantsMix) {
                val local = withContext(Dispatchers.Default) { parseOfflineAssistantCommand(clean, ctx) }
                if (local != null) {
                    val action = local.action
                    if (action is AssistantAction.SearchAndPlay && ctx.music != null) {
                        findMusic(clean, DjRequest(DjVerb.Play, action.query), ctx)
                    } else finishTurn(clean, local.reply + " " + onExecuteAction(action))
                    return@launchWork
                }
                if (localChat) {
                    val reply = localModel.answer(clean, strings.code, diary) { partial ->
                        record(clean, partial)
                    }
                    if (reply == null) {
                        promptDraft = clean
                        status = strings.value("djLocalLimit")
                    } else saveDiary(diary.append(clean, reply))
                    return@launchWork
                }
            }
            val response = if (enabled && !manual) {
                session.cloud.request(provider, model, cloud, budget, clean, wantsMix, credentials, client)
            } else null
            val json = response?.json
            val answer = json?.optString("reply").orEmpty().take(800)
            if (!wantsMix && json?.optBoolean("mix") != true && answer.isNotBlank()) {
                finishTurn(clean, answer)
                return@launchWork
            }
            val localPlan = if (manual) base else offlinePlan(clean, base)
            val next = if (json != null) applyDjPlan(localPlan, json) else localPlan
            val source = response?.provider?.name ?: offline
            if (enabled && json == null && !manual) status = strings.value("djFallback")
            val previous = if (draft.isEmpty() && next.replaceLast > 0) withContext(Dispatchers.Default) {
                ctx.queue()
            } else draft
            val useRoom = options.surroundings && !customCurve && next.replaceLast == 0 &&
                next.curve == DjPlan().curve && json?.has("curve") != true
            val shift = if (useRoom) session.roomShift() else null
            val adjusted = next.adaptToRoom(shift ?: 0)
            val pinned = locked + previous.take(keepFirst(clean)).map { it.streamUrl }
            val mix = session.prepare(ctx, adjusted, previous, pinned, measure, options.learn)
            if (mix.isEmpty() || next.replaceLast > 0 && mix.size != previous.size) {
                status = if (ctx.localSongs.isEmpty() && !next.downloads && mix.isEmpty()) strings.value("djChooseLocal")
                    else strings.value("relayLibraryEmpty") + " · " + source
                return@launchWork
            }
            locked = pinned.intersect(mix.mapTo(hashSetOf()) { it.streamUrl })
            anchor = ctx.snapshot
            draft = mix
            dirty = false
            plan = next.copy(replaceLast = 0)
            val summary = buildList {
                add(source)
                add(strings.formatTrackCount(mix.size))
                if (useRoom) add(strings.value("djCurve") + " " + (shift?.let { if (it > 0) "+$it" else "$it" } ?: "—"))
            }
            val title = clean.ifBlank { "Mix Studio" }
            val details = summary.joinToString(" · ")
            finishTurn(title, details, plan)
        }
    }

    fun applyMix(live: Boolean) {
        if (live && (anchor == null || !libraryContext.canUpdate)) {
            status = unavailable
            return
        }
        val response = onExecuteAction(AssistantAction.ApplyMix(draft, if (live) anchor else null, options.announce, liveMode, locked))
        if (response == unavailable) {
            status = response
            return
        }
        if (!temporary) session.remember(plan)
        onDismiss()
    }

    if (showHistory) DjHistoryDialog(
        shelf, busy, saving(),
        edit = { operation ->
            launchWork {
                val old = shelf.active
                shelf = diaryStore.load(provider, operation)
                if (!temporary && old.isNotEmpty() && old != shelf.active) {
                    switchChat(shelf.diary(), false)
                    showHistory = true
                }
            }
        },
        resume = { id ->
            launchWork {
                shelf = diaryStore.load(provider) { book ->
                    if (book.chats.any { it.id == id }) book.copy(active = id) else book
                }
                if (shelf.active == id) switchChat(shelf.diary(), false)
            }
        },
        settings = { showHistory = false; showConfig = true },
        close = { showHistory = false }
    )
    if (pendingDownload.isNotEmpty()) libraryContext.music?.let { music ->
        DjDownloadDialog(pendingDownload, music, dismiss = { pendingDownload = emptyList() }) { selected ->
            if (!LocalModePolicy.isEnabled() && selected.isNotEmpty()) {
                pendingDownload = emptyList()
                music.download(selected)
                onDismiss()
            }
        }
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
                    Text(when {
                        localChat -> "$offline · ${localSettings.selected.label}"
                        enabled -> provider.name + " · " + model
                        else -> offline
                    }, color = LevyraMuted)
                }
                TextButton({ showConfig = !showConfig }, enabled = !busy) {
                    Icon(Icons.Rounded.Key, null)
                    Text(if (showConfig) strings.close else strings.value("settings"))
                }
            }
            if (showConfig) {
                DjToggle(strings.value("djFloating"), DjBubble.enabled, busy) { enabled ->
                    launchWork { DjBubble.sync(context, enabled) }
                }
                if (provider != AssistantAiProvider.Offline) {
                    DjToggle(strings.value("djRememberChat"), shelf.enabled, busy) { enabled ->
                        launchWork {
                            shelf = diaryStore.load(provider) { it.copy(enabled = enabled) }
                            switchChat(if (enabled) shelf.diary() else DjDiary(), false)
                        }
                    }
                }
                DjLocalPanel(
                    settings = localSettings,
                    report = report,
                    diary = diary,
                    hasHistory = shelf.chats.isNotEmpty() || shelf.taste.isNotEmpty(),
                    offline = provider == AssistantAiProvider.Offline,
                    busy = busy,
                    progress = downloading,
                    selectOffline = { select(AssistantAiProvider.Offline) },
                    refresh = { launchWork { report = localModel.report() } },
                    cancel = { working?.cancel() },
                    download = { size ->
                        launchWork {
                            downloading = 0
                            try {
                                localModel.install(size) { downloading = it }
                                report = localModel.report()
                            } finally {
                                downloading = null
                            }
                        }
                    },
                    change = { edit ->
                        launchWork {
                            val next = edit(localSettings)
                            if (localSettings.remember && !next.remember) {
                                shelf = diaryStore.load(provider) { DjShelf() }
                                switchChat(DjDiary(), false)
                            }
                            localModel.configure(next)
                            if (localSettings.active != next.active) {
                                message = null
                                if (draft.isEmpty()) plan = diary.mix?.takeIf { next.active } ?: session.recall()
                            }
                            localSettings = next
                        }
                    },
                    save = { next ->
                        launchWork {
                            saveDiary(next)
                            if (next.turns.isEmpty()) {
                                message = null
                                if (draft.isEmpty()) plan = session.recall()
                            }
                        }
                    },
                    remove = { size ->
                        launchWork {
                            localModel.remove(size)
                            if (size == localSettings.selected) {
                                message = null
                                if (draft.isEmpty()) plan = session.recall()
                            }
                            localSettings = localModel.options()
                            report = localModel.report()
                        }
                    }
                )
                DjToggle(strings.value("djLiveLearn"), liveMode, busy) {
                    session.tools.setLive(it)
                    liveMode = it
                    if (!it) status = onExecuteAction(AssistantAction.StopLive)
                }
                DjToggle(strings.value("djSoundMatch") + " · " + strings.value("chargingOnly"), charging, busy) {
                    session.tools.setCharging(it)
                    charging = it
                }
                TextButton({
                    launchWork {
                        session.tools.clearCache()
                        if (!saving()) diary = DjDiary()
                        client.resetHistory()
                        models = emptyList()
                        cacheBytes = 0L
                        status = strings.value("done")
                    }
                }, enabled = !busy) { Text(strings.value("cacheClearTitle") + " · AI DJ · " + (cacheBytes / 1024) + " KB") }
                DjControls(provider, hasKey, budget, memory, usage, busy,
                    options = options,
                    change = { next ->
                        if (options.announce && !next.announce) status = onExecuteAction(AssistantAction.StopAnnouncements)
                        if (options.learn != next.learn || options.surroundings != next.surroundings) dirty = true
                        session.saveOptions(next)
                        options = next
                    },
                    model = model,
                    models = models,
                    cloud = cloud,
                    saveCloud = {
                        session.cloud.save(provider, it)
                        cloud = it
                    },
                    providersWithKeys = providersWithKeys,
                    refresh = {
                        launchWork {
                            val refreshed = session.cloud.refresh(provider, credentials, client, budget)
                            if (refreshed.isEmpty()) status = unavailable else models = refreshed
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
                    test = { selected ->
                        launchWork {
                            val key = withContext(Dispatchers.IO) { credentials.apiKey(provider) }
                            val response = client.interpret(provider, key, "JSON", budget, test = true, model = selected,
                                rate = models.firstOrNull { it.id == selected }?.rate)
                            val ok = response?.let(::djJson)?.optBoolean("ok") == true
                            cloud = cloud.copy(tested = if (ok) cloud.tested + selected else cloud.tested - selected)
                            session.cloud.save(provider, cloud)
                            status = strings.value(if (ok) "networkTestSuccess" else "djFallback")
                        }
                    },
                    delete = {
                        launchWork {
                            withContext(Dispatchers.IO) { credentials.clearApiKey(provider) }
                            session.cloud.forgetKey(provider)
                            providersWithKeys = providersWithKeys - provider
                            cloud = session.cloud.options(provider)
                            client.resetHistory()
                            models = emptyList()
                            hasKey = false
                        }
                    }
                )
            } else {
                DjChatBar(temporary, busy, start = { ephemeral ->
                    launchWork {
                        if (!ephemeral && saving()) shelf = diaryStore.load(provider) { it.copy(active = "") }
                        switchChat(if (ephemeral || !saving()) DjDiary() else DjDiary(taste = shelf.taste), ephemeral)
                    }
                }, history = {
                    launchWork {
                        shelf = diaryStore.load(provider)
                        showHistory = true
                    }
                })
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(promptDraft, { promptDraft = it.take(MAX_ASSISTANT_PROMPT_CHARS) },
                        modifier = Modifier.weight(1f), enabled = !busy, maxLines = 3,
                        label = { Text("Mix Studio") }, placeholder = { Text(strings.value("djSearchHint")) })
                    IconButton(voice.voice, enabled = !busy) {
                        Icon(Icons.Rounded.Mic, strings.value("voice"), tint = LevyraCyan)
                    }
                    IconButton({ sendPrompt(promptDraft) }, enabled = !busy && promptDraft.isNotBlank()) {
                        Icon(Icons.AutoMirrored.Rounded.Send, copy.assistantSend, tint = LevyraCyan)
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip({ sendPrompt(promptDraft, search = true) }, { Text(strings.value("search")) },
                        enabled = !busy && promptDraft.isNotBlank())
                    copy.assistantQuickPrompts.forEach { suggestion ->
                        AssistChip({ sendPrompt(suggestion) }, { Text(suggestion) }, enabled = !busy)
                    }
                }
                DjRecentTurns(diary, message?.let { it.text to it.reply })
                message?.let { exchange ->
                    Text(exchange.text, color = LevyraText)
                    Text(exchange.reply, color = LevyraCyan)
                }
                if (results.isNotEmpty()) libraryContext.music?.let { music ->
                    DjMusicCards(results, music, busy, act = { status = onExecuteAction(it) }, preview = ::previewDownload)
                }
            }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(26.dp), color = LevyraCyan)
                if (working?.isActive == true) TextButton({ working?.cancel() }) { Text(strings.cancel) }
            }
            if (status.isNotEmpty()) Text(status, color = LevyraText)
            if (!showConfig && !busy) {
                DjWorkbench(libraryContext, session, plan, tool, { tool = it },
                    render = { start, end, offset, minutes ->
                        val ctx = libraryContext
                        launchWork {
                            val tracks = session.tools.clips(ctx, start, end, offset, minutes)
                            if (tracks.isEmpty()) {
                                status = strings.value("recognitionNoMatch") + " · " + strings.value("djUnavailable")
                            } else {
                                draft = tracks
                                locked = if (end != null) setOf(start.streamUrl, end.streamUrl) else emptySet()
                                if (end != null) plan = plan.copy(minutes = minutes)
                                anchor = ctx.snapshot
                                dirty = false
                                tool = null
                                status = strings.value(if (end == null) "djSoundMatch" else "djJourney") +
                                    " · " + strings.formatTrackCount(tracks.size)
                            }
                        }
                    },
                    daily = { recipe ->
                        val ctx = libraryContext
                        launchWork {
                            val tracks = session.tools.daily(session, recipe, ctx, options.learn)
                            if (tracks.isEmpty()) status = strings.value("relayLibraryEmpty") else {
                                plan = recipe.plan
                                draft = tracks
                                locked = emptySet()
                                anchor = ctx.snapshot
                                dirty = false
                                tool = null
                                status = recipe.name + " · " + strings.formatTrackCount(tracks.size)
                            }
                        }
                    },
                    recall = { label, range -> sendPrompt(label, recall = range) },
                    trained = { dirty = true }
                )
                if (tool == null || tool == DjTool.Daily) Surface(shape = RoundedCornerShape(20.dp), color = LevyraPanelSoft) {
                    Column(Modifier.padding(14.dp)) {
                        DjPersonalities(plan, style) { next, selected ->
                            style = selected
                            plan = next
                            customCurve = next.curve != DjPlan().curve
                            dirty = true
                        }
                        DjCurve(plan) {
                            style = DjStyle.Custom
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
                                session.cloud.reset()
                                style = DjStyle.Standard
                                customCurve = false
                                plan = DjPlan()
                                if (diary.mix != null) launchWork { saveDiary(diary.copy(mix = null)) }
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
                if (tool == null && draft.isNotEmpty() && !dirty) {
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
                        status = onExecuteAction(AssistantAction.Pause)
                    }) { Text(strings.value("pause") + " · " + strings.value("djPreview")) }
                    DjTrackList(draft, locked, { uri ->
                        locked = if (uri in locked) locked - uri else locked + uri
                    }, libraryContext.playing) { status = unavailable }
                }
            }
        }
    }
}
