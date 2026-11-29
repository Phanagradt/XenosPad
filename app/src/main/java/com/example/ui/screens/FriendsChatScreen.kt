package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudUserInfo
import com.example.model.CommunityUserProfile
import com.example.model.DirectChatMessage
import com.example.model.DirectChatThread
import com.example.model.FriendRequestItem
import com.example.model.FriendSummary
import com.example.model.FriendsChatHelpers
import com.example.model.FriendshipRelation
import com.example.ui.components.PlatformFeatureCard
import com.example.ui.components.PlatformSegmentedTabs
import com.example.ui.components.rememberPlatformFeaturePalette
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FriendsTabContent(
    cloudUser: CloudUserInfo?,
    friends: List<FriendSummary>,
    incomingRequests: List<FriendRequestItem>,
    outgoingRequests: List<FriendRequestItem>,
    chatThreads: List<DirectChatThread>,
    discoveredPlayers: List<CommunityUserProfile>,
    isSearchingPlayers: Boolean,
    onSignIn: () -> Unit,
    onSearchPlayers: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenDirectChat: (friendUid: String, friendName: String) -> Unit,
    onAcceptRequest: (FriendRequestItem) -> Unit,
    onDeclineRequest: (String) -> Unit,
    onCancelRequest: (String) -> Unit
) {
    val palette = rememberPlatformFeaturePalette()
    var subTab by remember { mutableIntStateOf(0) } // 0 = Friends & Chats, 1 = Requests, 2 = Find Players
    var searchQuery by remember { mutableStateOf("") }

    if (cloudUser == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "friends_signin_card") {
                PlatformFeatureCard(highlighted = true) {
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Friends & In-App Chat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Sign in with Google to discover players, view their full profiles before adding or following, manage friend requests, and chat directly inside XenosPad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Button(
                        onClick = onSignIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = palette.pillShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("friends_signin_button")
                    ) {
                        Text("Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    LaunchedEffect(subTab, cloudUser.uid) {
        if (subTab == 2 && discoveredPlayers.isEmpty()) {
            onSearchPlayers(searchQuery)
        }
    }

    val threadByOtherUid = remember(chatThreads, cloudUser.uid) {
        chatThreads.associateBy { it.otherUid(cloudUser.uid) }
    }
    val sortedFriends = remember(friends, threadByOtherUid) {
        friends.sortedByDescending { threadByOtherUid[it.friendUid]?.lastMessageAtMs ?: it.sinceMs }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("friends_hub_list"),
        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "friends_subtabs") {
            PlatformSegmentedTabs(
                tabs = listOf(
                    "Friends (${friends.size})" to Icons.Default.Group,
                    "Requests (${incomingRequests.size})" to Icons.Default.Person,
                    "Find Players" to Icons.Default.PersonSearch
                ),
                selectedIndex = subTab,
                onSelect = { selected ->
                    subTab = selected
                    if (selected == 2) onSearchPlayers(searchQuery)
                },
                testTagPrefix = "friends_subtab"
            )
        }

        when (subTab) {
            // 0 = Friends & Recent Chats
            0 -> {
                if (sortedFriends.isEmpty()) {
                    item(key = "friends_empty") {
                        PlatformFeatureCard {
                            Text(
                                text = "No friends yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Tap Find Players or tap any Workshop creator's profile picture to inspect their profile and send a friend request.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            OutlinedButton(
                                onClick = {
                                    subTab = 2
                                    onSearchPlayers("")
                                },
                                shape = palette.pillShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("friends_go_find_players_btn")
                            ) {
                                Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Discover Players")
                            }
                        }
                    }
                } else {
                    items(sortedFriends, key = { it.friendshipId }) { friend ->
                        val thread = threadByOtherUid[friend.friendUid]
                        FriendRowCard(
                            friend = friend,
                            lastMessage = thread?.lastMessageText,
                            lastMessageAtMs = thread?.lastMessageAtMs ?: 0L,
                            onViewProfile = { onOpenUserProfile(friend.friendUid) },
                            onOpenChat = { onOpenDirectChat(friend.friendUid, friend.friendName) }
                        )
                    }
                }
            }

            // 1 = Incoming & Outgoing Requests
            1 -> {
                item(key = "incoming_header") {
                    Text(
                        text = "Incoming Requests (${incomingRequests.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                if (incomingRequests.isEmpty()) {
                    item(key = "incoming_empty") {
                        Text(
                            text = "No incoming friend requests right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    items(incomingRequests, key = { "in_${it.id}" }) { req ->
                        PlatformFeatureCard(
                            modifier = Modifier
                                .clickable { onOpenUserProfile(req.fromUid) }
                                .testTag("incoming_request_${req.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CommunityAvatar(
                                    avatarBase64 = req.fromAvatarBase64,
                                    username = req.fromName,
                                    size = 44.dp,
                                    onClick = { onOpenUserProfile(req.fromUid) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = req.fromName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Tap to view profile before accepting",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TacticalCyan
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onAcceptRequest(req) },
                                    colors = ButtonDefaults.buttonColors(containerColor = GeForceLime, contentColor = Color.Black),
                                    shape = palette.pillShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("accept_request_${req.id}")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Accept", fontWeight = FontWeight.ExtraBold)
                                }
                                OutlinedButton(
                                    onClick = { onDeclineRequest(req.id) },
                                    shape = palette.pillShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("decline_request_${req.id}")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, tint = MacroCoral, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Decline", color = MacroCoral)
                                }
                            }
                        }
                    }
                }

                item(key = "outgoing_header") {
                    Text(
                        text = "Sent Requests (${outgoingRequests.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (outgoingRequests.isEmpty()) {
                    item(key = "outgoing_empty") {
                        Text(
                            text = "No pending outgoing requests.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    items(outgoingRequests, key = { "out_${it.id}" }) { req ->
                        PlatformFeatureCard(
                            modifier = Modifier
                                .clickable { onOpenUserProfile(req.toUid) }
                                .testTag("outgoing_request_${req.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CommunityAvatar(
                                    avatarBase64 = req.toAvatarBase64,
                                    username = req.toName,
                                    size = 40.dp,
                                    onClick = { onOpenUserProfile(req.toUid) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = req.toName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Pending response • Tap to view profile",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TurboAmber
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onCancelRequest(req.id) },
                                    shape = palette.pillShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Cancel", fontSize = 12.sp, color = MacroCoral)
                                }
                            }
                        }
                    }
                }
            }

            // 2 = Find Players (Always view full profile before adding or following)
            else -> {
                item(key = "find_players_search") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                onSearchPlayers(it)
                            },
                            placeholder = { Text("Search players by username...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = palette.pillShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("find_players_search_input")
                        )
                        OutlinedButton(
                            onClick = { onSearchPlayers(searchQuery) },
                            shape = palette.pillShape,
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Players")
                        }
                    }
                }

                item(key = "find_players_tip") {
                    Text(
                        text = "Tap any player to view their full profile, themes & clips before adding as a friend or following.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }

                if (isSearchingPlayers && discoveredPlayers.isEmpty()) {
                    item(key = "players_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    }
                } else if (discoveredPlayers.isEmpty()) {
                    item(key = "players_empty") {
                        PlatformFeatureCard {
                            Text(
                                text = "No matching players found",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Try a different username or check back as more players join XenosPad.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                } else {
                    items(discoveredPlayers, key = { it.uid }) { player ->
                        val relation = FriendsChatHelpers.resolveRelation(
                            targetUid = player.uid,
                            myUid = cloudUser.uid,
                            friends = friends,
                            incomingRequests = incomingRequests,
                            outgoingRequests = outgoingRequests
                        )
                        PlatformFeatureCard(
                            modifier = Modifier
                                .clickable { onOpenUserProfile(player.uid) }
                                .testTag("discovered_player_${player.uid}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CommunityAvatar(
                                    avatarBase64 = player.avatarBase64,
                                    username = player.username,
                                    size = 46.dp,
                                    onClick = { onOpenUserProfile(player.uid) }
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = player.username,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (player.bio.isNotBlank()) {
                                        Text(
                                            text = player.bio,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${player.followersCount} followers" + when (relation) {
                                            FriendshipRelation.FRIENDS -> " • Friends"
                                            FriendshipRelation.OUTGOING_PENDING -> " • Request Sent"
                                            FriendshipRelation.INCOMING_PENDING -> " • Wants to Add You"
                                            else -> ""
                                        },
                                        fontSize = 11.sp,
                                        color = when (relation) {
                                            FriendshipRelation.FRIENDS -> GeForceLime
                                            FriendshipRelation.INCOMING_PENDING -> TurboAmber
                                            else -> TacticalCyan
                                        }
                                    )
                                }
                                Button(
                                    onClick = { onOpenUserProfile(player.uid) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent
                                    ),
                                    shape = palette.pillShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(42.dp)
                                        .testTag("view_discovered_profile_${player.uid}")
                                ) {
                                    Text("View Profile", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendRowCard(
    friend: FriendSummary,
    lastMessage: String?,
    lastMessageAtMs: Long,
    onViewProfile: () -> Unit,
    onOpenChat: () -> Unit
) {
    val palette = rememberPlatformFeaturePalette()
    PlatformFeatureCard(
        modifier = Modifier
            .clickable(onClick = onOpenChat)
            .testTag("friend_card_${friend.friendUid}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CommunityAvatar(
                avatarBase64 = friend.friendAvatarBase64,
                username = friend.friendName,
                size = 46.dp,
                onClick = onViewProfile
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = friend.friendName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (lastMessageAtMs > 0L) {
                        Text(
                            text = formatShortTime(lastMessageAtMs),
                            fontSize = 10.sp,
                            color = palette.textSecondary
                        )
                    }
                }
                Text(
                    text = lastMessage?.takeIf { it.isNotBlank() } ?: "Say hello in XenosPad Chat!",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onViewProfile,
                shape = palette.pillShape,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .height(42.dp)
                    .testTag("friend_profile_btn_${friend.friendUid}")
            ) {
                Icon(Icons.Default.Person, contentDescription = "View Profile", modifier = Modifier.size(16.dp))
            }
            Button(
                onClick = onOpenChat,
                colors = ButtonDefaults.buttonColors(containerColor = GeForceLime, contentColor = Color.Black),
                shape = palette.pillShape,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(42.dp)
                    .testTag("friend_chat_btn_${friend.friendUid}")
            ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Chat", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectChatScreen(
    friendUid: String,
    friendName: String,
    friendAvatarBase64: String?,
    myUid: String?,
    messages: List<DirectChatMessage>,
    isFriend: Boolean,
    onStartObserving: (String) -> Unit,
    onStopObserving: () -> Unit,
    onSendMessage: (String) -> Unit,
    onOpenFriendProfile: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val palette = rememberPlatformFeaturePalette()

    DisposableEffect(friendUid) {
        onStartObserving(friendUid)
        onDispose { onStopObserving() }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clickable { onOpenFriendProfile(friendUid) }
                            .testTag("chat_header_open_profile")
                    ) {
                        CommunityAvatar(
                            avatarBase64 = friendAvatarBase64,
                            username = friendName,
                            size = 36.dp,
                            onClick = { onOpenFriendProfile(friendUid) }
                        )
                        Column {
                            Text(
                                text = friendName.ifBlank { "Friend" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap to view profile",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalCyan
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.pageBrush)
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Start chatting with $friendName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Share game invites, layout tips, or squad up for GeForce NOW & Xbox Cloud.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isMine = myUid != null && msg.senderUid == myUid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            if (!isMine) {
                                CommunityAvatar(
                                    avatarBase64 = msg.senderAvatarBase64 ?: friendAvatarBase64,
                                    username = msg.senderName,
                                    size = 28.dp,
                                    onClick = { onOpenFriendProfile(msg.senderUid) }
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isMine) 16.dp else 4.dp,
                                    bottomEnd = if (isMine) 4.dp else 16.dp
                                ),
                                color = if (isMine) palette.accent else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        color = if (isMine) palette.onAccent else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = formatShortTime(msg.createdAtMs),
                                        fontSize = 9.sp,
                                        color = if (isMine) {
                                            palette.onAccent.copy(alpha = 0.72f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.align(Alignment.End)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom message compose bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 1000) draft = it },
                        enabled = isFriend,
                        placeholder = {
                            Text(if (isFriend) "Message $friendName..." else "Add as friend to chat")
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_chat_input")
                    )
                    IconButton(
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isNotEmpty() && isFriend) {
                                draft = ""
                                onSendMessage(clean)
                            }
                        },
                        enabled = isFriend && draft.trim().isNotEmpty(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFriend && draft.trim().isNotEmpty()) GeForceLime else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                            .testTag("direct_chat_send_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Message",
                            tint = if (isFriend && draft.trim().isNotEmpty()) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun formatShortTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
}
