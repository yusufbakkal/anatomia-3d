package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anatomi.app.data.local.entity.SavedBookmarkEntity
import kotlinx.collections.immutable.ImmutableList

@Composable
fun BookmarksDialog(
    bookmarks: ImmutableList<SavedBookmarkEntity>,
    onSaveNew: (String) -> Unit,
    onRestore: (SavedBookmarkEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var titleInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161C22),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = { Text("Sahne Yer İmleri", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        placeholder = { Text("Yer imi adı…", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        onSaveNew(titleInput.ifBlank { "Sahne #${bookmarks.size + 1}" })
                        titleInput = ""
                    }) {
                        Text("Kaydet", color = HudTeal, fontWeight = FontWeight.Bold)
                    }
                }
                if (bookmarks.isEmpty()) {
                    Text("Henüz kayıtlı sahne yok.", color = Color(0xFF94A3B8), fontSize = 12.sp)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onRestore(bm) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.06f)
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${bm.gender} • ${bm.activeSystemsCsv}", color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onDelete(bm.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat", color = HudTeal) }
        }
    )
}
