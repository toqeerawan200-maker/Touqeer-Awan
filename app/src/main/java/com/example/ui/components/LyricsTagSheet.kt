package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaItemData
import com.example.data.model.MediaTagOverride
import com.example.ui.theme.NotoNaskhArabicFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsTagEditorSheet(
    item: MediaItemData,
    existingTag: MediaTagOverride?,
    onSave: (MediaTagOverride) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(item.uri, existingTag) { mutableStateOf(existingTag?.title?.ifBlank { item.title } ?: item.title) }
    var artist by remember(item.uri, existingTag) { mutableStateOf(existingTag?.artist?.ifBlank { item.artistOrFolder } ?: item.artistOrFolder) }
    var album by remember(item.uri, existingTag) { mutableStateOf(existingTag?.album ?: item.folderName) }
    var lyrics by remember(item.uri, existingTag) { mutableStateOf(existingTag?.lyrics.orEmpty()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lyrics, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Lyrics & Tag Editor", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = "Customize track title, artist, album, and add Urdu/English lyrics or naat verses.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title / عنوان") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text("Artist / قاری یا نعت خواں") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = album,
                onValueChange = { album = it },
                label = { Text("Album / Folder") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = lyrics,
                onValueChange = { lyrics = it },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EditNote, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lyrics / کلام")
                    }
                },
                minLines = 5,
                maxLines = 10,
                textStyle = TextStyle(fontFamily = NotoNaskhArabicFamily, fontSize = 15.sp, lineHeight = 24.sp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        MediaTagOverride(
                            uri = item.uri,
                            title = title.trim().ifBlank { item.title },
                            artist = artist.trim().ifBlank { item.artistOrFolder },
                            album = album.trim(),
                            lyrics = lyrics,
                        ),
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_lyrics_tags_btn"),
            ) {
                Icon(Icons.Rounded.Save, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Lyrics & Tags")
            }
        }
    }
}
