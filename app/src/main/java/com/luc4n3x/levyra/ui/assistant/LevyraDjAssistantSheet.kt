package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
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

private data class AssistantChatMessage(
    val fromUser: Boolean,
    val text: String,
    val badge: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LevyraDjAssistantSheet(
    libraryContext: AssistantLibraryContext,
    onExecuteAction: (AssistantAction) -> String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = strings.forkInnovationsCopy()
    val scope = rememberCoroutineScope()
    val credentials = remember(context) { AssistantCredentials(context) }
    val client = remember(context) { LevyraDjAssistantClient(context) }

    var provider by remember { mutableStateOf(credentials.provider()) }
    var hasKey by remember { mutableStateOf(credentials.hasApiKey()) }
    var showConfig by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf("") }
    var promptDraft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<AssistantChatMessage>() }

    fun sendPrompt(text: String) {
        val clean = text.trim().take(MAX_ASSISTANT_PROMPT_CHARS)
        if (clean.isEmpty() || busy) return
        messages += AssistantChatMessage(fromUser = true, text = clean)
        promptDraft = ""
        busy = true
        scope.launch {
            val outcome = client.ask(
                prompt = clean,
                provider = provider,
                apiKey = credentials.apiKey(),
                ctx = libraryContext
            )
            val actionBadge = if (outcome.action !is AssistantAction.None) {
                onExecuteAction(outcome.action)
            } else {
                ""
            }
            messages += AssistantChatMessage(
                fromUser = false,
                text = outcome.reply,
                badge = actionBadge
            )
            busy = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LevyraPanel
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = LevyraCyan)
                Column(modifier = Modifier.weight(1f)) {
                    Text(copy.assistantTitle, color = LevyraText, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    Text(
                        text = if (provider != AssistantAiProvider.Offline && hasKey) {
                            "${provider.displayName} · ${copy.assistantReady}"
                        } else {
                            copy.assistantOfflineReady
                        },
                        color = LevyraMuted,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = { showConfig = !showConfig }) {
                    Icon(
                        Icons.Rounded.Key,
                        contentDescription = copy.assistantConfigTitle,
                        tint = if (showConfig || hasKey) LevyraCyan else LevyraMuted
                    )
                }
            }

            if (showConfig) {
                Surface(
                    color = LevyraPanelSoft,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(copy.assistantConfigTitle, color = LevyraText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(copy.assistantConfigHint, color = LevyraMuted, fontSize = 12.sp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistantAiProvider.entries.forEach { option ->
                                FilterChip(
                                    selected = provider == option,
                                    onClick = {
                                        provider = option
                                        if (option == AssistantAiProvider.Offline) {
                                            credentials.clearApiKey()
                                            hasKey = false
                                        }
                                    },
                                    label = { Text(option.displayName, fontSize = 12.sp) }
                                )
                            }
                        }
                        if (provider != AssistantAiProvider.Offline) {
                            OutlinedTextField(
                                value = keyDraft,
                                onValueChange = { keyDraft = it.take(200) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                label = { Text(copy.assistantApiKeyLabel) },
                                placeholder = { Text(if (hasKey) "••••••••" else "AIza... / gsk_...") }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val clean = keyDraft.trim()
                                        if (clean.isNotEmpty()) {
                                            credentials.save(provider, clean)
                                            hasKey = true
                                            keyDraft = ""
                                            showConfig = false
                                        }
                                    },
                                    enabled = keyDraft.isNotBlank()
                                ) {
                                    Text(strings.save)
                                }
                                if (hasKey) {
                                    OutlinedButton(onClick = {
                                        credentials.clearApiKey()
                                        hasKey = false
                                        provider = AssistantAiProvider.Offline
                                    }) {
                                        Text(strings.delete)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                copy.assistantQuickPrompts.forEach { suggestion ->
                    AssistChip(
                        onClick = { sendPrompt(suggestion) },
                        label = { Text(suggestion, fontSize = 12.sp) }
                    )
                }
            }

            if (messages.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    messages.takeLast(8).forEach { msg ->
                        Surface(
                            color = if (msg.fromUser) LevyraCyan.copy(alpha = 0.14f) else LevyraPanelSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = msg.text,
                                    color = LevyraText,
                                    fontSize = 13.sp
                                )
                                if (msg.badge.isNotBlank()) {
                                    Text(
                                        text = msg.badge,
                                        color = LevyraCyan,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it.take(MAX_ASSISTANT_PROMPT_CHARS) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(copy.assistantInputHint) }
                )
                if (busy) {
                    CircularProgressIndicator(color = LevyraCyan, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                } else {
                    IconButton(
                        onClick = { sendPrompt(promptDraft) },
                        enabled = promptDraft.isNotBlank(),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = copy.assistantSend,
                            tint = if (promptDraft.isNotBlank()) LevyraCyan else LevyraMuted
                        )
                    }
                }
            }
            Spacer(Modifier.heightIn(min = 12.dp))
        }
    }
}
