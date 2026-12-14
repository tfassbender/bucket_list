package com.tfassbender.bucketlist.ui.item

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.data.remote.ItemDetail
import com.tfassbender.bucketlist.data.remote.ItemImage
import com.tfassbender.bucketlist.ui.common.ConfirmDialog
import com.tfassbender.bucketlist.ui.common.FaIcon
import com.tfassbender.bucketlist.ui.common.LocalContainer
import com.tfassbender.bucketlist.ui.common.MutedText
import com.tfassbender.bucketlist.ui.common.SectionTitle
import com.tfassbender.bucketlist.ui.common.errorText
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens
import com.tfassbender.bucketlist.ui.theme.FontSizes
import kotlinx.coroutines.launch
import java.io.File

/** Thumbnails of the item's photos; edit mode adds upload and delete (doc/design.md, "Images"; ItemGallery.tsx). */
@Composable
fun ItemGallery(vm: ItemViewModel, detail: ItemDetail, editing: Boolean) {
    val images = detail.item.images
    val uploads by vm.uploads.collectAsState()
    var lightbox by rememberSaveable { mutableStateOf<Int?>(null) }
    var toRemove by remember { mutableStateOf<ItemImage?>(null) }
    var limitHit by remember { mutableStateOf(false) }
    if (!editing && images.isEmpty()) return

    val tiles = mutableListOf<@Composable () -> Unit>()
    images.forEachIndexed { index, image ->
        tiles += { ImageTile(image, index, editing, onOpen = { lightbox = index }, onRemove = { toRemove = image }) }
    }
    uploads.forEach { upload -> tiles += { PendingTile(upload) { vm.dismissUpload(upload) } } }
    if (editing && vm.room() > 0) tiles += { AddTile { uris -> limitHit = !vm.addPhotos(uris) } }

    Column(Modifier.padding(top = Dimens.space5)) {
        SectionTitle(stringResource(R.string.item_images_titleWithCount, images.size.toString()))
        // Three square columns with an 8 dp gap (Gallery.module.css).
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
            tiles.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    row.forEach { tile -> Box(Modifier.weight(1f).aspectRatio(1f)) { tile() } }
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        if (limitHit) MutedText(stringResource(R.string.item_images_limit, ItemViewModel.MAX_IMAGES_PER_ITEM.toString()), Modifier.padding(top = Dimens.space2))
    }

    lightbox?.let { index ->
        if (index in images.indices) Lightbox(images, index, detail.people) { lightbox = null } else lightbox = null
    }
    toRemove?.let { image ->
        ConfirmDialog(
            title = stringResource(R.string.item_images_removeTitle),
            message = stringResource(R.string.item_images_removeMessage),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { vm.removeImage(image.id) },
            onClose = { toRemove = null },
        )
    }
}

@Composable
private fun ImageTile(image: ItemImage, index: Int, editing: Boolean, onOpen: () -> Unit, onRemove: () -> Unit) {
    val container = LocalContainer.current
    val colors = AppTheme.colors
    val openLabel = stringResource(R.string.item_images_open, (index + 1).toString())
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(Dimens.radiusSm)).background(colors.bgElevated2)) {
        AsyncImage(
            model = container.absoluteUrl(image.thumbnailUrl),
            imageLoader = container.imageLoader,
            contentDescription = openLabel,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clickable(role = Role.Button, onClick = onOpen),
        )
        if (editing) {
            val removeLabel = stringResource(R.string.item_images_remove)
            OverlayButton(R.drawable.fa_xmark, removeLabel, Modifier.align(Alignment.TopEnd).padding(Dimens.space1), size = Dimens.check, onClick = onRemove)
        }
    }
}

@Composable
private fun PendingTile(upload: PendingUpload, onDismiss: () -> Unit) {
    val container = LocalContainer.current
    val colors = AppTheme.colors
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(Dimens.radiusSm)).background(colors.bgElevated2)) {
        AsyncImage(model = upload.uri, imageLoader = container.imageLoader, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.45f))
        val error = upload.error
        if (error == null) {
            val label = stringResource(R.string.item_images_uploading)
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp).semantics { contentDescription = label }, color = colors.overlayText, strokeWidth = 2.dp)
        } else {
            Box(Modifier.fillMaxSize().background(colors.overlayControl).padding(Dimens.space2), contentAlignment = Alignment.BottomStart) {
                Text(errorText(error), color = colors.overlayText, fontSize = FontSizes.xs)
            }
            OverlayButton(R.drawable.fa_xmark, stringResource(R.string.common_close), Modifier.align(Alignment.TopEnd).padding(Dimens.space1), size = Dimens.check, onClick = onDismiss)
        }
    }
}

/**
 * The dashed "add photos" tile. On the web the file input offers camera and photo library; here a small
 * menu asks which one (the system photo picker needs no permission, the camera app writes into our cache).
 */
@Composable
private fun AddTile(onPhotos: (List<Uri>) -> Unit) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var menu by remember { mutableStateOf(false) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(ItemViewModel.MAX_IMAGES_PER_ITEM)) { uris ->
        if (uris.isNotEmpty()) onPhotos(uris)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri
        if (saved && uri != null) onPhotos(listOf(uri))
    }
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRoundRect(
                    color = colors.border,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                    cornerRadius = CornerRadius(Dimens.radiusSm.toPx()),
                )
            }
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .clickable(role = Role.Button) {
                focusManager.clearFocus()
                menu = true
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
            FaIcon(R.drawable.fa_camera, size = 18.dp, tint = colors.textMuted)
            Text(stringResource(R.string.item_images_add), color = colors.textMuted, fontSize = FontSizes.xs, textAlign = TextAlign.Center)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = colors.bgElevated) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.app_images_pickPhotos), color = colors.text) },
                leadingIcon = { FaIcon(R.drawable.fa_images, tint = colors.textMuted) },
                onClick = {
                    menu = false
                    pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.app_images_takePhoto), color = colors.text) },
                leadingIcon = { FaIcon(R.drawable.fa_camera, tint = colors.textMuted) },
                onClick = {
                    menu = false
                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val file = File(dir, "photo-${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    cameraUri = uri
                    camera.launch(uri)
                },
            )
        }
    }
}

@Composable
private fun OverlayButton(icon: Int, label: String, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = Dimens.touch, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.overlayControl)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { FaIcon(icon, size = if (size < Dimens.touch) 11.dp else 15.dp, tint = colors.overlayText) }
}

/** Full-screen view of one image; previous/next by swipe or buttons, closed with × or back (Lightbox.tsx). */
@Composable
private fun Lightbox(images: List<ItemImage>, index: Int, people: Map<String, String>, onClose: () -> Unit) {
    val container = LocalContainer.current
    val colors = AppTheme.colors
    val pager = rememberPagerState(initialPage = index) { images.size }
    val scope = rememberCoroutineScope()
    val count = images.size
    val show = { offset: Int -> scope.launch { pager.animateScrollToPage((pager.currentPage + offset + count) % count) }; Unit }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(colors.overlay).windowInsetsPadding(WindowInsets.safeDrawing).padding(Dimens.space4)) {
            val maxImageHeight = maxHeight * 0.75f
            Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                // As high as the photo (at most 75 % of the screen), so the counter sits right below it.
                HorizontalPager(pager, Modifier.fillMaxWidth().heightIn(max = maxImageHeight), verticalAlignment = Alignment.CenterVertically) { page ->
                    AsyncImage(
                        model = container.absoluteUrl(images[page].url),
                        imageLoader = container.imageLoader,
                        contentDescription = stringResource(R.string.item_images_alt, (page + 1).toString()),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = maxImageHeight).clip(RoundedCornerShape(Dimens.radiusSm)),
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    val image = images[pager.currentPage]
                    val name = people[image.createdBy] ?: stringResource(R.string.common_someone)
                    Text(
                        stringResource(R.string.item_images_counter, (pager.currentPage + 1).toString(), count.toString(), name),
                        Modifier.weight(1f), color = colors.overlayText, fontSize = FontSizes.sm,
                    )
                    if (count > 1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                            OverlayButton(R.drawable.fa_chevron_left, stringResource(R.string.item_images_previous)) { show(-1) }
                            OverlayButton(R.drawable.fa_chevron_right, stringResource(R.string.item_images_next)) { show(1) }
                        }
                    }
                }
            }
            OverlayButton(R.drawable.fa_xmark, stringResource(R.string.item_images_close), Modifier.align(Alignment.TopEnd), onClick = onClose)
        }
    }
}
