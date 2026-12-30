package com.anatomi.app.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.anatomi.app.core.LatinTtsManager
import com.anatomi.app.data.local.entity.AnatomyStructureEntity
import com.anatomi.app.data.local.entity.DeckEntity
import com.anatomi.app.data.repository.AnatomyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUiState(
    val structure: AnatomyStructureEntity? = null,
    val relatedStructures: List<AnatomyStructureEntity> = emptyList(),
    val customDecks: List<DeckEntity> = emptyList(),
    val isBookmarked: Boolean = false,
    val noteContent: String = ""
)

@HiltViewModel
class StructureDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AnatomyRepository,
    private val ttsManager: LatinTtsManager
) : ViewModel() {
    private val structureId: String = checkNotNull(savedStateHandle["structureId"])

    val uiState: StateFlow<DetailUiState> = combine(
        repository.observeStructureById(structureId),
        repository.observeRelatedStructures(structureId),
        repository.observeDecks(),
        repository.observeIsBookmarked(structureId),
        repository.observeNote(structureId)
    ) { structure, related, decks, bookmarked, note ->
        DetailUiState(
            structure = structure,
            relatedStructures = related,
            customDecks = decks.filter { !it.isBuiltIn },
            isBookmarked = bookmarked,
            noteContent = note?.content.orEmpty()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DetailUiState())

    fun speakLatin(text: String) {
        ttsManager.speak(text)
    }

    fun toggleBookmark() {
        viewModelScope.launch {
            repository.toggleBookmark(structureId, uiState.value.isBookmarked)
        }
    }

    fun saveNote(content: String) {
        viewModelScope.launch {
            repository.saveNote(structureId, content)
        }
    }

    fun addToDeck(deckId: String) {
        viewModelScope.launch {
            repository.addStructureToDeck(deckId, structureId)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StructureDetailScreen(
    onBack: () -> Unit,
    onOpenRelated: (String) -> Unit,
    onViewIn3D: (systemId: String, latinName: String) -> Unit = { _, _ -> },
    viewModel: StructureDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val structure = state.structure
    var noteDraft by remember { mutableStateOf("") }
    var noteSavedBanner by remember { mutableStateOf(false) }
    var showDeckDialog by remember { mutableStateOf(false) }
    var deckAddedNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.noteContent) {
        noteDraft = state.noteContent
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        structure?.nameLatin ?: "Yapı Detayı",
                        fontStyle = FontStyle.Italic,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    if (structure != null) {
                        IconButton(onClick = { viewModel.speakLatin(structure.nameLatin) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Latince Telaffuz")
                        }
                        IconButton(onClick = viewModel::toggleBookmark) {
                            Icon(
                                if (state.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Yer İmi"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (structure == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Yapı yükleniyor...")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        structure.nameLatin,
                        style = MaterialTheme.typography.headlineMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        structure.nameTr,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip(onClick = {}, label = { Text(structure.region) })
                        if (structure.synonyms.isNotBlank()) {
                            SuggestionChip(onClick = {}, label = { Text(structure.synonyms) })
                        }
                    }
                }
            }

            // Quick Actions: Jump straight to 3D Model OR Add to Custom Flashcard Deck
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onViewIn3D(structure.systemId, structure.nameLatin) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("3B Atlas'ta Göster")
                }
                OutlinedButton(
                    onClick = { showDeckDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Desteye Ekle")
                }
            }

            deckAddedNotice?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            InfoSection("Anatomik Tanım", structure.description)
            AnatomicalAttachmentData.forStructure(structure.id)?.let { att ->
                if (att.origo.isNotBlank()) InfoSection("Origo (Başlangıç — Kırmızı)", att.origo)
                if (att.insertio.isNotBlank()) InfoSection("Insertio (Bitiş — Mavi)", att.insertio)
                if (att.function.isNotBlank()) InfoSection("Fonksiyon / Hareket", att.function)
                if (att.bonyMarkings.isNotBlank()) InfoSection("Kemik İşaretleri (Signa ossea)", att.bonyMarkings)
            }
            if (structure.etymology.isNotBlank()) InfoSection("Etimoloji / Köken", structure.etymology)
            if (structure.bloodSupply.isNotBlank()) InfoSection("Kanlanma (Vaskülarizasyon)", structure.bloodSupply)
            if (structure.innervation.isNotBlank()) InfoSection("İnervasyon", structure.innervation)

            if (structure.clinicalNote.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Klinik Korelasyon",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            structure.clinicalNote,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            if (state.relatedStructures.isNotEmpty()) {
                Text("İlişkili Yapılar", style = MaterialTheme.typography.titleMedium)
                state.relatedStructures.forEach { rel ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRelated(rel.id) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rel.nameLatin, fontStyle = FontStyle.Italic, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${rel.nameTr} • ${rel.region}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Kişisel Notlarım", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = {
                            noteDraft = it
                            noteSavedBanner = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        placeholder = { Text("Bu yapı hakkında kendi çalışma notunu yaz...") }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (noteSavedBanner) "Not kaydedildi" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(
                            onClick = {
                                viewModel.saveNote(noteDraft)
                                noteSavedBanner = true
                            }
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kaydet")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeckDialog) {
        AlertDialog(
            onDismissRequest = { showDeckDialog = false },
            title = { Text("Özel Desteye Ekle") },
            text = {
                if (state.customDecks.isEmpty()) {
                    Text("Henüz özel desteniz yok. 'Kartlar' sekmesindeki + butonuyla özel deste oluşturabilirsiniz.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.customDecks.forEach { deck ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.addToDeck(deck.id)
                                    deckAddedNotice = "\"${deck.name}\" destesine eklendi"
                                    showDeckDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(deck.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDeckDialog = false }) { Text("Kapat") }
            }
        )
    }
}

@Composable
private fun InfoSection(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
