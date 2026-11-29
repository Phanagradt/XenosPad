package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Panorama
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppFeatureSection
import com.example.model.CommunityUserProfile
import com.example.model.CosmeticItem
import com.example.model.CosmeticItemType
import com.example.model.ItemAvailability
import com.example.ui.components.AdminRoleGoldLight
import com.example.ui.components.FramedCommunityAvatar
import com.example.ui.components.ProfileBannerSurface
import com.example.ui.components.ProfileNameTagChip
import com.example.ui.components.ProfileVerificationIconBadge
import com.example.ui.components.rememberPlatformFeaturePalette
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.TacticalCyan

fun shopSectionIcon(type: CosmeticItemType): ImageVector = when (type) {
    CosmeticItemType.FRAME -> Icons.Default.AutoAwesome
    CosmeticItemType.NAME_TAG -> Icons.Default.Badge
    CosmeticItemType.BANNER -> Icons.Default.Panorama
    CosmeticItemType.VERIFICATION_ICON -> Icons.Default.Verified
}

fun shopSectionAccent(type: CosmeticItemType): Color = when (type) {
    CosmeticItemType.FRAME -> GeForceLime
    CosmeticItemType.NAME_TAG -> Color(0xFFB388FF)
    CosmeticItemType.BANNER -> TacticalCyan
    CosmeticItemType.VERIFICATION_ICON -> Color(0xFFFFD54F)
}

/**
 * Full-screen Cosmetic Shop storefront (replaces the old modal pop-up).
 * Features dedicated category sections with distinct symbols:
 * Profile Frames, Name Tags, Profile Banners, and Badge Icons, plus a live equipped preview.
 */
@Composable
fun ShopStorefrontScreen(
    profile: CommunityUserProfile?,
    cosmeticItems: List<CosmeticItem>,
    ownedItemIds: Set<String>,
    isSignedIn: Boolean,
    onClaimFreeItem: (CosmeticItem) -> Unit,
    onEquipItem: (CosmeticItemType, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberPlatformFeaturePalette(AppFeatureSection.SHOP)
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Storefront, 1 = My Wardrobe
    var selectedCategory by remember { mutableStateOf<CosmeticItemType?>(null) }

    val cosmeticMap = remember(cosmeticItems) { cosmeticItems.associateBy { it.id } }
    val equippedFrame = profile?.equippedFrameId?.let { cosmeticMap[it] }
    val equippedNameTag = profile?.equippedNameTagId?.let { cosmeticMap[it] }
    val equippedBanner = profile?.equippedBannerId?.let { cosmeticMap[it] }
    val equippedIcon = profile?.equippedVerificationIconId?.let { cosmeticMap[it] }

    val visibleItems = remember(cosmeticItems, ownedItemIds, modeTab, selectedCategory) {
        cosmeticItems.filter { item ->
            val modeOk = if (modeTab == 0) {
                item.availability == ItemAvailability.FREE_SHOP || item.id in ownedItemIds
            } else {
                item.id in ownedItemIds
            }
            val catOk = selectedCategory == null || item.type == selectedCategory
            modeOk && catOk
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("shop_storefront_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Equipped Profile Showcase Banner
        item(key = "shop_live_showcase") {
            ShopLiveProfilePreviewCard(
                profile = profile,
                equippedBanner = equippedBanner,
                equippedFrame = equippedFrame,
                equippedNameTag = equippedNameTag,
                equippedIcon = equippedIcon,
                accent = palette.accent,
                cardSurface = palette.cardSurface,
                cardCornerDp = palette.cardCornerDp
            )
        }

        // 2. Storefront / Wardrobe Mode Switcher
        item(key = "shop_mode_switcher") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeTab == 0,
                    onClick = { modeTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("shop_mode_storefront")
                ) {
                    Text("Cosmetic Shop", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                SegmentedButton(
                    selected = modeTab == 1,
                    onClick = { modeTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Default.Checkroom, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("shop_mode_wardrobe")
                ) {
                    Text("Wardrobe (${ownedItemIds.size})", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        // 3. Category Symbol Tiles Bar (each section has its own icon & accent)
        item(key = "shop_category_symbols") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "cat_all") {
                    ShopCategoryPill(
                        label = "All",
                        icon = Icons.Default.Storefront,
                        accent = palette.accent,
                        count = cosmeticItems.count { modeTab == 0 || it.id in ownedItemIds },
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        testTag = "shop_cat_all"
                    )
                }
                items(CosmeticItemType.entries, key = { it.name }) { type ->
                    val count = cosmeticItems.count { it.type == type && (modeTab == 0 || it.id in ownedItemIds) }
                    ShopCategoryPill(
                        label = type.pluralLabel,
                        icon = shopSectionIcon(type),
                        accent = shopSectionAccent(type),
                        count = count,
                        selected = selectedCategory == type,
                        onClick = { selectedCategory = type },
                        testTag = "shop_cat_${type.name.lowercase()}"
                    )
                }
            }
        }

        if (!isSignedIn) {
            item(key = "shop_signin_hint") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accent.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = "Preview all shop cosmetics below. Sign in with Google to claim items for free and equip them on your profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (visibleItems.isEmpty()) {
            item(key = "shop_empty") {
                Card(
                    shape = RoundedCornerShape(palette.cardCornerDp),
                    colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = selectedCategory?.let { shopSectionIcon(it) } ?: Icons.Default.Storefront,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (modeTab == 1) "No items in your Wardrobe yet" else "No items in this section",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (modeTab == 1) {
                                "Switch to Cosmetic Shop to claim free Profile Frames, Name Tags, Banners, and Badge Icons!"
                            } else {
                                "Check back soon for new drops."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val sectionsToRender = if (selectedCategory != null) {
                listOf(selectedCategory!!)
            } else {
                listOf(
                    CosmeticItemType.FRAME,
                    CosmeticItemType.NAME_TAG,
                    CosmeticItemType.BANNER,
                    CosmeticItemType.VERIFICATION_ICON
                )
            }

            sectionsToRender.forEach { sectionType ->
                val sectionItems = visibleItems.filter { it.type == sectionType }
                if (sectionItems.isNotEmpty()) {
                    item(key = "section_header_${sectionType.name}") {
                        ShopSectionHeader(
                            type = sectionType,
                            count = sectionItems.size,
                            isExpanded = selectedCategory == sectionType,
                            onSeeAllClick = {
                                selectedCategory = if (selectedCategory == sectionType) null else sectionType
                            }
                        )
                    }

                    if (sectionType == CosmeticItemType.BANNER) {
                        // Full-width cinematic cards for Profile Banners
                        items(sectionItems, key = { "banner_${it.id}" }) { item ->
                            ShopBannerItemCard(
                                item = item,
                                isOwned = item.id in ownedItemIds,
                                isEquipped = profile?.equippedBannerId == item.id,
                                cardSurface = palette.cardSurface,
                                cardCornerDp = palette.cardCornerDp,
                                onClaimFree = { onClaimFreeItem(item) },
                                onEquip = { onEquipItem(CosmeticItemType.BANNER, item.id) },
                                onUnequip = { onEquipItem(CosmeticItemType.BANNER, null) }
                            )
                        }
                    } else {
                        // 2-column storefront grid rows for Frames, Name Tags, and Icons
                        val rows = sectionItems.chunked(2)
                        items(rows, key = { chunk -> "row_${sectionType.name}_${chunk.first().id}" }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { item ->
                                    val isEquipped = when (item.type) {
                                        CosmeticItemType.FRAME -> profile?.equippedFrameId == item.id
                                        CosmeticItemType.NAME_TAG -> profile?.equippedNameTagId == item.id
                                        CosmeticItemType.BANNER -> profile?.equippedBannerId == item.id
                                        CosmeticItemType.VERIFICATION_ICON -> profile?.equippedVerificationIconId == item.id
                                    }
                                    ShopGridItemCard(
                                        item = item,
                                        isOwned = item.id in ownedItemIds,
                                        isEquipped = isEquipped,
                                        cardSurface = palette.cardSurface,
                                        cardCornerDp = palette.cardCornerDp,
                                        onClaimFree = { onClaimFreeItem(item) },
                                        onEquip = { onEquipItem(item.type, item.id) },
                                        onUnequip = { onEquipItem(item.type, null) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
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
private fun ShopLiveProfilePreviewCard(
    profile: CommunityUserProfile?,
    equippedBanner: CosmeticItem?,
    equippedFrame: CosmeticItem?,
    equippedNameTag: CosmeticItem?,
    equippedIcon: CosmeticItem?,
    accent: Color,
    cardSurface: Color,
    cardCornerDp: androidx.compose.ui.unit.Dp
) {
    val shape = RoundedCornerShape(cardCornerDp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .testTag("shop_live_preview_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Storefront, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "XENOS COSMETIC SHOP",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = accent
                    )
                }
                Text(
                    text = "LIVE LOADOUT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ProfileBannerSurface(
                bannerItem = equippedBanner,
                height = 76.dp,
                cornerRadius = 10.dp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FramedCommunityAvatar(
                    avatarBase64 = profile?.avatarBase64,
                    username = profile?.username ?: "Player",
                    frameItem = equippedFrame,
                    size = 54.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile?.username ?: "Your Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (equippedIcon != null) {
                            ProfileVerificationIconBadge(item = equippedIcon, size = 18.dp)
                        }
                    }
                    if (equippedNameTag != null) {
                        ProfileNameTagChip(item = equippedNameTag)
                    } else {
                        Text(
                            text = "Equip a Frame, Name Tag, Banner & Badge below",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopCategoryPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .clip(shape)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShopSectionHeader(
    type: CosmeticItemType,
    count: Int,
    isExpanded: Boolean,
    onSeeAllClick: () -> Unit
) {
    val accent = shopSectionAccent(type)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = shopSectionIcon(type),
                    contentDescription = type.pluralLabel,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = type.pluralLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "$count items available",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        OutlinedButton(
            onClick = onSeeAllClick,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Text(if (isExpanded) "Show All Sections" else "Filter", fontSize = 11.sp)
        }
    }
}

@Composable
private fun ShopBannerItemCard(
    item: CosmeticItem,
    isOwned: Boolean,
    isEquipped: Boolean,
    cardSurface: Color,
    cardCornerDp: androidx.compose.ui.unit.Dp,
    onClaimFree: () -> Unit,
    onEquip: () -> Unit,
    onUnequip: () -> Unit
) {
    val shape = RoundedCornerShape(cardCornerDp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isEquipped) 1.8.dp else 1.dp,
                color = if (isEquipped) GeForceLime else MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .testTag("shop_item_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProfileBannerSurface(bannerItem = item, height = 86.dp, cornerRadius = 10.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                ShopActionButton(
                    item = item,
                    isOwned = isOwned,
                    isEquipped = isEquipped,
                    onClaimFree = onClaimFree,
                    onEquip = onEquip,
                    onUnequip = onUnequip
                )
            }
        }
    }
}

@Composable
private fun ShopGridItemCard(
    item: CosmeticItem,
    isOwned: Boolean,
    isEquipped: Boolean,
    cardSurface: Color,
    cardCornerDp: androidx.compose.ui.unit.Dp,
    onClaimFree: () -> Unit,
    onEquip: () -> Unit,
    onUnequip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cardCornerDp)
    val accent = Color(item.primaryColorHex)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardSurface),
        modifier = modifier
            .border(
                width = if (isEquipped) 1.8.dp else 1.dp,
                color = if (isEquipped) GeForceLime else MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .testTag("shop_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Showcase Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(accent.copy(alpha = 0.22f), Color(0xFF0A0F18))
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                when (item.type) {
                    CosmeticItemType.FRAME -> FramedCommunityAvatar(
                        avatarBase64 = null,
                        username = "XP",
                        frameItem = item,
                        size = 54.dp
                    )
                    CosmeticItemType.NAME_TAG -> ProfileNameTagChip(item = item)
                    CosmeticItemType.BANNER -> ProfileBannerSurface(bannerItem = item, height = 74.dp, cornerRadius = 8.dp)
                    CosmeticItemType.VERIFICATION_ICON -> ProfileVerificationIconBadge(item = item, size = 40.dp)
                }
                if (item.availability == ItemAvailability.EXCLUSIVE) {
                    Surface(
                        color = AdminRoleGoldLight.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = "VIP",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AdminRoleGoldLight,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    minLines = 2
                )
            }

            ShopActionButton(
                item = item,
                isOwned = isOwned,
                isEquipped = isEquipped,
                onClaimFree = onClaimFree,
                onEquip = onEquip,
                onUnequip = onUnequip,
                fillWidth = true
            )
        }
    }
}

@Composable
private fun ShopActionButton(
    item: CosmeticItem,
    isOwned: Boolean,
    isEquipped: Boolean,
    onClaimFree: () -> Unit,
    onEquip: () -> Unit,
    onUnequip: () -> Unit,
    fillWidth: Boolean = false
) {
    val baseMod = if (fillWidth) Modifier.fillMaxWidth().height(40.dp) else Modifier.height(40.dp)
    if (isEquipped) {
        OutlinedButton(
            onClick = onUnequip,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = baseMod.testTag("shop_unequip_${item.id}")
        ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = GeForceLime, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Equipped", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GeForceLime)
        }
    } else if (isOwned) {
        Button(
            onClick = onEquip,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = baseMod.testTag("shop_equip_${item.id}")
        ) {
            Text("Equip", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    } else if (item.availability == ItemAvailability.FREE_SHOP) {
        Button(
            onClick = onClaimFree,
            colors = ButtonDefaults.buttonColors(containerColor = GeForceLime),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = baseMod.testTag("shop_claim_${item.id}")
        ) {
            Text("FREE", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
        }
    } else {
        OutlinedButton(
            onClick = {},
            enabled = false,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = baseMod
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Exclusive", tint = AdminRoleGoldLight, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Exclusive", fontSize = 11.sp, color = AdminRoleGoldLight)
        }
    }
}
