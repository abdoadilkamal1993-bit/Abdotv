package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Channel
import com.example.data.UiState
import com.example.data.VideoCategory
import com.example.data.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanAccent

@Composable
fun ChannelsScreen(
    myChannelsState: UiState<List<Channel>>,
    publicChannelsState: UiState<List<Channel>>,
    subscribedChannelIds: Set<String>,
    busyAction: Boolean,
    onCreateChannel: (name: String, handle: String, bio: String, avatarKey: String, onDone: () -> Unit) -> Unit,
    onUpdateChannel: (channelId: String, name: String, handle: String, bio: String, avatarKey: String, onDone: () -> Unit) -> Unit,
    onPublishVideo: (
        channel: Channel,
        title: String,
        description: String,
        category: VideoCategory,
        videoUrl: String,
        thumbnailKey: String,
        durationLabel: String,
        onDone: () -> Unit,
    ) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onChannelClick: (Channel) -> Unit,
) {
    var showChannelDialog by remember { mutableStateOf(false) }
    var editingChannel by remember { mutableStateOf<Channel?>(null) }
    var showUploadDialog by remember { mutableStateOf(false) }

    val myChannels = (myChannelsState as? UiState.Success)?.data.orEmpty()
    val primaryChannel = myChannels.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.nav_channels),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Button(
                    onClick = {
                        if (primaryChannel != null) {
                            showUploadDialog = true
                        } else {
                            editingChannel = null
                            showChannelDialog = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                    modifier = Modifier.testTag("channels_primary_action"),
                ) {
                    Icon(
                        imageVector = if (primaryChannel != null) Icons.Rounded.CloudUpload else Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (primaryChannel != null) R.string.upload_video else R.string.create_channel
                        )
                    )
                }
            }
        }

        // My Channel Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                    MaterialTheme.colorScheme.surface,
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    if (primaryChannel == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "أنشئ قناتك على Abdotv",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "ابدأ برفع الفيديوهات، بناء جمهورك من المشتركين، وتفعيل عداد المشاهدات والإعجابات فوراً.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    editingChannel = null
                                    showChannelDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("create_channel_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.create_channel))
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onChannelClick(primaryChannel) },
                            ) {
                                ChannelAvatar(
                                    avatarKey = primaryChannel.avatarKey,
                                    name = primaryChannel.name,
                                    size = 56.dp,
                                    verified = primaryChannel.verified,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = primaryChannel.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${primaryChannel.handle} • ${formatCompactCount(primaryChannel.subscriberCount)} ${stringResource(R.string.subscribers_suffix)} • ${primaryChannel.videoCount} ${stringResource(R.string.videos_suffix)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberGold,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingChannel = primaryChannel
                                        showChannelDialog = true
                                    },
                                    modifier = Modifier.testTag("edit_my_channel_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.edit_channel),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { showUploadDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("my_channel_upload_button"),
                                ) {
                                    Icon(Icons.Rounded.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.upload_video))
                                }
                                OutlinedButton(
                                    onClick = { onChannelClick(primaryChannel) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                ) {
                                    Text("إدارة المحتوى")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "اكتشف القنوات",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        when (publicChannelsState) {
            UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = CrimsonPrimary)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Subscriptions,
                        title = "تعذر تحميل القنوات",
                        description = publicChannelsState.message,
                    )
                }
            }

            is UiState.Success -> {
                if (publicChannelsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Subscriptions,
                            title = stringResource(R.string.empty_channels_title),
                            description = stringResource(R.string.empty_channels_desc),
                        )
                    }
                } else {
                    items(publicChannelsState.data, key = { it.id }) { channel ->
                        ChannelListItemCard(
                            channel = channel,
                            subscribed = subscribedChannelIds.contains(channel.id),
                            onClick = { onChannelClick(channel) },
                            onToggleSubscribe = { onToggleSubscribe(channel.id) },
                        )
                    }
                }
            }
        }
    }

    if (showChannelDialog) {
        ChannelEditorDialog(
            initialChannel = editingChannel,
            busy = busyAction,
            onDismiss = { showChannelDialog = false },
            onSave = { name, handle, bio, avatarKey ->
                val target = editingChannel
                if (target == null) {
                    onCreateChannel(name, handle, bio, avatarKey) { showChannelDialog = false }
                } else {
                    onUpdateChannel(target.id, name, handle, bio, avatarKey) { showChannelDialog = false }
                }
            },
        )
    }

    if (showUploadDialog && primaryChannel != null) {
        UploadVideoDialog(
            channel = primaryChannel,
            busy = busyAction,
            onDismiss = { showUploadDialog = false },
            onPublish = { title, desc, cat, videoUrl, thumb, duration ->
                onPublishVideo(primaryChannel, title, desc, cat, videoUrl, thumb, duration) {
                    showUploadDialog = false
                }
            },
        )
    }
}

@Composable
private fun ChannelListItemCard(
    channel: Channel,
    subscribed: Boolean,
    onClick: () -> Unit,
    onToggleSubscribe: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("channel_card_${channel.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChannelAvatar(
                avatarKey = channel.avatarKey,
                name = channel.name,
                size = 52.dp,
                verified = channel.verified,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${channel.handle} • ${formatCompactCount(channel.subscriberCount)} ${stringResource(R.string.subscribers_suffix)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (channel.bio.isNotBlank()) {
                    Text(
                        text = channel.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Button(
                onClick = onToggleSubscribe,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (subscribed) MaterialTheme.colorScheme.surfaceContainerHigh else CrimsonPrimary,
                    contentColor = if (subscribed) CyanAccent else Color.White,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("subscribe_button_${channel.id}"),
            ) {
                Text(
                    text = stringResource(if (subscribed) R.string.subscribed else R.string.subscribe),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
fun ChannelDetailScreen(
    channel: Channel,
    videos: List<VideoItem>,
    likedIds: Set<String>,
    isSubscribed: Boolean,
    isOwner: Boolean,
    busyAction: Boolean,
    onBack: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onToggleLike: (String) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onPublishVideo: (
        channel: Channel,
        title: String,
        description: String,
        category: VideoCategory,
        videoUrl: String,
        thumbnailKey: String,
        durationLabel: String,
        onDone: () -> Unit,
    ) -> Unit,
) {
    BackHandler(onBack = onBack)
    var showUpload by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع",
                    )
                }
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChannelAvatar(
                        avatarKey = channel.avatarKey,
                        name = channel.name,
                        size = 76.dp,
                        verified = channel.verified,
                    )
                    Text(channel.name, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${channel.handle} • ${formatCompactCount(channel.subscriberCount)} ${stringResource(R.string.subscribers_suffix)} • ${videos.size} ${stringResource(R.string.videos_suffix)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberGold,
                    )
                    if (channel.bio.isNotBlank()) {
                        Text(
                            channel.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onToggleSubscribe,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSubscribed) MaterialTheme.colorScheme.surfaceContainerHigh else CrimsonPrimary,
                                contentColor = if (isSubscribed) CyanAccent else Color.White,
                            ),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(stringResource(if (isSubscribed) R.string.subscribed else R.string.subscribe))
                        }
                        if (isOwner) {
                            OutlinedButton(
                                onClick = { showUpload = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.upload_video))
                            }
                        }
                    }
                }
            }
        }

        if (videos.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.VideoLibrary,
                    title = stringResource(R.string.empty_videos_title),
                    description = "لم تقم هذه القناة بنشر فيديوهات بعد.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        } else {
            items(videos, key = { it.id }) { video ->
                VideoFeedCard(
                    video = video,
                    liked = likedIds.contains(video.id),
                    onClick = { onVideoClick(video) },
                    onToggleLike = { onToggleLike(video.id) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }

    if (showUpload) {
        UploadVideoDialog(
            channel = channel,
            busy = busyAction,
            onDismiss = { showUpload = false },
            onPublish = { title, desc, cat, videoUrl, thumb, duration ->
                onPublishVideo(channel, title, desc, cat, videoUrl, thumb, duration) {
                    showUpload = false
                }
            },
        )
    }
}

@Composable
private fun ChannelEditorDialog(
    initialChannel: Channel?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, handle: String, bio: String, avatarKey: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialChannel?.name.orEmpty()) }
    var handle by remember { mutableStateOf(initialChannel?.handle.orEmpty()) }
    var bio by remember { mutableStateOf(initialChannel?.bio.orEmpty()) }
    var avatarKey by remember { mutableStateOf(initialChannel?.avatarKey ?: "cinema") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val presets = listOf("cinema" to "سينما", "tech" to "تقنية", "sports" to "رياضة", "rewards" to "ذهبي")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(if (initialChannel == null) R.string.create_channel else R.string.edit_channel),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم القناة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("channel_name_input"),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("المعرف (@handle)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("channel_handle_input"),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("وصف مختصر") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("channel_bio_input"),
                )
                Text("طابع الغلاف والشعار", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets) { (key, label) ->
                        FilterChip(
                            selected = avatarKey == key,
                            onClick = { avatarKey = key },
                            label = { Text(label) },
                        )
                    }
                }
                if (validationError != null) {
                    Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    if (name.trim().length < 2 || handle.trim().length < 2) {
                        validationError = "يرجى إدخال اسم ومعرف للقناة (حرفان على الأقل)."
                    } else {
                        onSave(name, handle, bio, avatarKey)
                    }
                },
                modifier = Modifier.testTag("save_channel_button"),
            ) {
                Text(if (busy) "جاري الحفظ..." else "حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
private fun UploadVideoDialog(
    channel: Channel,
    busy: Boolean,
    onDismiss: () -> Unit,
    onPublish: (
        title: String,
        description: String,
        category: VideoCategory,
        videoUrl: String,
        thumbnailKey: String,
        durationLabel: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(VideoCategory.CINEMA) }
    var videoUrl by remember { mutableStateOf("") }
    var thumbnailKey by remember { mutableStateOf("cinema") }
    var durationLabel by remember { mutableStateOf("06:30") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) videoUrl = uri.toString()
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) thumbnailKey = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "نشر فيديو على ${channel.name}",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الفيديو") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("upload_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("الوصف") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("upload_desc_input"),
                )
                OutlinedTextField(
                    value = durationLabel,
                    onValueChange = { durationLabel = it },
                    label = { Text("المدة (مثال: 08:45)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("التصنيف", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoCategory.uploadableEntries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (!thumbnailKey.startsWith("http") && !thumbnailKey.startsWith("content")) {
                                    thumbnailKey = when (cat) {
                                        VideoCategory.TECH -> "tech"
                                        VideoCategory.SPORTS -> "sports"
                                        else -> "cinema"
                                    }
                                }
                            },
                            label = { Text(cat.labelAr) },
                        )
                    }
                }
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("رابط فيديو HTTPS أو ملف مختار") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("upload_url_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("اختيار فيديو", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("صورة غلاف", maxLines = 1)
                    }
                }
                Text(
                    text = stringResource(R.string.upload_storage_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (validationError != null) {
                    Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    if (title.trim().length < 2) {
                        validationError = "يرجى إدخال عنوان فيديو صالح (حرفان على الأقل)."
                    } else {
                        onPublish(title, description, category, videoUrl, thumbnailKey, durationLabel)
                    }
                },
                modifier = Modifier.testTag("publish_video_button"),
            ) {
                Text(if (busy) "جاري النشر..." else "نشر الآن")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
