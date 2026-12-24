package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.aiassistant.AssistantMessage
import com.example.aiassistant.EditRecipe
import com.example.coreui.StatusPill
import com.example.coreui.StudioTopBar
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBackgroundSecondary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated

@Composable
fun AiAssistantScreen(
    messages: List<AssistantMessage>,
    hasActiveProject: Boolean,
    onBack: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onApplyRecipe: (Long, EditRecipe) -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var inputText by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "Make this video look like an anime",
        "Darker cinematic purple atmosphere",
        "Make the person's mouth bigger",
        "Add glowing eyes mask",
        "Remove background and replace with sunset",
        "Cyber neon glitch look",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
    ) {
        StudioTopBar(
            title = "AI Assistant",
            subtitle = "Offline Local Command Engine • No cloud subscription",
            onBack = onBack,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickPrompts.forEach { prompt ->
                SuggestionChip(
                    onClick = { onSendPrompt(prompt) },
                    label = { Text(prompt, maxLines = 1) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start,
                ) {
                    Surface(
                        color = if (msg.isUser) PrimaryPurple else StudioCard,
                        shape = RoundedCornerShape(16.dp),
                        border = if (msg.isUser) null else BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier.widthIn(max = 310.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                            )
                            msg.recipe?.let { recipe ->
                                Surface(
                                    color = StudioCardElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.4f)),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StatusPill(text = recipe.summary, color = SecondaryLavender, backgroundColor = SoftLavenderTint)
                                        Text(
                                            text = recipe.explanation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Button(
                                            onClick = {
                                                onApplyRecipe(msg.id, recipe)
                                                if (hasActiveProject) onOpenEditor()
                                            },
                                            enabled = !msg.recipeApplied,
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (msg.recipeApplied) StatusSuccess else PrimaryPurple,
                                            ),
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apply_ai_recipe_${msg.id}"),
                                        ) {
                                            if (msg.recipeApplied) {
                                                Icon(Icons.Filled.CheckCircle, null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Applied to Project")
                                            } else {
                                                Text(if (hasActiveProject) "Apply to Project" else "Load a Video First")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = StudioBackgroundSecondary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Describe an edit...") },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StudioCard,
                        unfocusedContainerColor = StudioCard,
                        focusedBorderColor = PrimaryPurple,
                        unfocusedBorderColor = StudioBorder,
                    ),
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input"),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = PrimaryPurple,
                ) {
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendPrompt(inputText)
                                inputText = ""
                            }
                        },
                        modifier = Modifier.testTag("ai_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = Color.White)
                    }
                }
            }
        }
    }
}
