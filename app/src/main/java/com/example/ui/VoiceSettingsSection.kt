package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LeonRuntimePrefs
import com.example.core.VoiceGender
import com.example.data.AssistantLanguage
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.NeuralViolet
import java.util.Locale

@Composable
fun VoiceSettingsSectionCard(
    viewModel: LeonViewModel,
    selectedLanguage: AssistantLanguage,
    showAdvancedControls: Boolean = true,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface),
        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.42f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .testTag("voice_settings_card")
    ) {
        VoiceSettingsContent(
            viewModel = viewModel,
            selectedLanguage = selectedLanguage,
            showAdvancedControls = showAdvancedControls,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsContent(
    viewModel: LeonViewModel,
    selectedLanguage: AssistantLanguage,
    showAdvancedControls: Boolean = true,
    modifier: Modifier = Modifier
) {
    val selectedVoiceGender by viewModel.selectedVoiceGender.collectAsStateWithLifecycle()
    val selectedVoicePersona by viewModel.selectedVoicePersona.collectAsStateWithLifecycle()
    val humanVoiceEnabled by viewModel.humanNeuralVoiceEnabled.collectAsStateWithLifecycle()
    val activeVoiceStatus by viewModel.activeVoiceStatus.collectAsStateWithLifecycle()

    var pitchSlider by remember { mutableFloatStateOf(viewModel.getVoicePitch()) }

    val availablePersonas = remember(selectedVoiceGender) {
        LeonRuntimePrefs.personasForGender(selectedVoiceGender)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Voice Settings (AI आवाज़ चुनें)",
                    style = MaterialTheme.typography.titleMedium,
                    color = ArcCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Male और Female में से प्राकृतिक आवाज़ चुनें — हिंदी और इंग्लिश दोनों में तुरंत लागू होगी",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = (if (selectedVoiceGender == VoiceGender.MALE) ArcCyan else NeuralViolet).copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    1.dp,
                    (if (selectedVoiceGender == VoiceGender.MALE) ArcCyan else NeuralViolet).copy(alpha = 0.55f)
                )
            ) {
                Text(
                    text = selectedVoiceGender.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedVoiceGender == VoiceGender.MALE) ArcCyan else NeuralViolet,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VoiceGenderOptionTile(
                title = VoiceGender.MALE.label,
                subtitle = "पुरुष • गहरी व साफ़",
                icon = Icons.Rounded.RecordVoiceOver,
                selected = selectedVoiceGender == VoiceGender.MALE,
                accentColor = ArcCyan,
                onClick = { viewModel.selectVoiceGender(VoiceGender.MALE, previewVoice = true) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_gender_male_button")
            )
            VoiceGenderOptionTile(
                title = VoiceGender.FEMALE.label,
                subtitle = "महिला • मधुर व स्मार्ट",
                icon = Icons.Rounded.Person,
                selected = selectedVoiceGender == VoiceGender.FEMALE,
                accentColor = NeuralViolet,
                onClick = { viewModel.selectVoiceGender(VoiceGender.FEMALE, previewVoice = true) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_gender_female_button")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.testVoiceInLanguage(AssistantLanguage.HINDI) },
                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("test_voice_hindi_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Test Hindi Voice",
                    tint = ArcCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text("Hindi सुनें", color = ArcCyan)
            }

            OutlinedButton(
                onClick = { viewModel.testVoiceInLanguage(AssistantLanguage.ENGLISH) },
                border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.65f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("test_voice_english_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Test English Voice",
                    tint = NeuralViolet,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text("English सुनें", color = NeuralViolet)
            }
        }

        if (showAdvancedControls) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Human Neural Voice (नेचुरल HD आवाज़)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "ChatGPT जैसी इंसान जैसी आवाज़ — इंटरनेट न होने पर ऑफ़लाइन Male/Female वॉइस में चलती है",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = humanVoiceEnabled,
                    onCheckedChange = { viewModel.updateHumanNeuralVoiceEnabled(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = DeepObsidian,
                        checkedTrackColor = ArcCyan
                    ),
                    modifier = Modifier.testTag("human_voice_switch")
                )
            }

            Surface(
                color = HudSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Voice Engine: $activeVoiceStatus",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldTelemetry,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            if (humanVoiceEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${selectedVoiceGender.label} Tone (टैप करके बदलें व सुनें)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        availablePersonas.forEach { persona ->
                            val personaLabel = LeonRuntimePrefs.personaLabel(persona)
                            FilterChip(
                                selected = selectedVoicePersona == persona,
                                onClick = { viewModel.previewHumanVoicePersona(persona) },
                                label = { Text(personaLabel) },
                                modifier = Modifier.testTag("voice_persona_${persona.lowercase()}")
                            )
                        }
                    }
                }
            }

            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Offline Voice Pitch (ऑफ़लाइन टोन)", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${String.format(Locale.getDefault(), "%.2f", pitchSlider)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcCyan
                    )
                }
                Slider(
                    value = pitchSlider,
                    onValueChange = { pitchSlider = it },
                    onValueChangeFinished = { viewModel.updateVoicePitch(pitchSlider) },
                    valueRange = 0.90f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = NeuralViolet, activeTrackColor = NeuralViolet),
                    modifier = Modifier.testTag("sweet_voice_pitch_slider")
                )
                OutlinedButton(
                    onClick = { viewModel.testVoiceForLanguage(selectedLanguage) },
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("test_sweet_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Test Active Voice",
                        tint = ArcCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Test ${selectedVoiceGender.label} (${selectedLanguage.label})", color = ArcCyan)
                }
            }
        }
    }
}

@Composable
private fun VoiceGenderOptionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) accentColor.copy(alpha = 0.18f) else HudSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else HudBorder
        ),
        modifier = modifier
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "$title selected",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
