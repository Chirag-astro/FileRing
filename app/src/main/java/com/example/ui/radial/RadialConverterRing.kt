package com.example.ui.radial

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.haptics.RingHaptics
import com.example.core.model.ConversionResult
import com.example.core.model.DetectedFile
import com.example.core.model.FileFormat
import com.example.core.model.FormatCategory
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberText
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.DividerLight
import com.example.ui.theme.GreenText
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.RedError
import com.example.ui.theme.RingBackdrop
import com.example.ui.theme.RingSliceBorder
import com.example.ui.theme.RingSliceIdle
import com.example.ui.theme.SurfaceCanvas
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.FileActions
import com.example.ui.viewmodel.WheelUiState
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun RadialConverterOverlay(
    state: WheelUiState,
    haptics: RingHaptics,
    hapticsEnabled: Boolean,
    isSystemShareOverlay: Boolean,
    onHoverSlice: (Int?) -> Unit,
    onCommitTarget: (FileFormat) -> Unit,
    onShareResult: (ConversionResult) -> Unit,
    onSaveSingle: (ConversionResult) -> Unit,
    onSaveFolder: (ConversionResult) -> Unit,
    onSaveZip: (ConversionResult) -> Unit,
    onOpenPage: (ConversionResult, Int) -> Unit,
    onConvertAgain: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val backdrop = if (isSystemShareOverlay) RingBackdrop else Color(0xBD0F172A)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdrop)
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = {
                    if (state !is WheelUiState.Converting) {
                        haptics.cancel(view, hapticsEnabled)
                        onDismiss()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = {
                haptics.cancel(view, hapticsEnabled)
                onDismiss()
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 20.dp)
                .clip(CircleShape)
                .background(SurfaceCard.copy(alpha = 0.20f))
                .testTag("radial_close_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close),
                tint = SurfaceCard,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clickable(interactionSource = null, indication = null, onClick = {}),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val displayFile: DetectedFile? = when (state) {
                is WheelUiState.Ready -> state.file
                is WheelUiState.Converting -> state.file
                is WheelUiState.Completed -> state.file
                is WheelUiState.Error -> state.file
                else -> null
            }

            if (displayFile != null) {
                FilePill(file = displayFile)
                Spacer(modifier = Modifier.height(22.dp))
            }

            when (state) {
                is WheelUiState.Inspecting -> InspectingHub()
                is WheelUiState.Ready -> {
                    InteractiveRadialWheel(
                        file = state.file,
                        hoveredIndex = state.hoveredIndex,
                        haptics = haptics,
                        hapticsEnabled = hapticsEnabled,
                        onHoverSlice = onHoverSlice,
                        onCommitTarget = onCommitTarget
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Text(
                        text = if (state.hoveredIndex != null) {
                            val t = state.file.targets[state.hoveredIndex]
                            val pages = if (state.file.pageCount > 1 && t.category == FormatCategory.IMAGE && t != FileFormat.ICO) {
                                " (${state.file.pageCount} pages)"
                            } else ""
                            "Release to convert to ${t.shortLabel}$pages"
                        } else {
                            stringResource(R.string.drag_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SurfaceCard.copy(alpha = if (state.hoveredIndex != null) 0.98f else 0.78f),
                        textAlign = TextAlign.Center
                    )
                }
                is WheelUiState.Converting -> {
                    ConvertingRing(
                        sourceFormat = state.file.format,
                        targetFormat = state.target,
                        pageCount = state.file.pageCount
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = if (state.file.pageCount > 1 && state.target != FileFormat.ICO) {
                            "Converting ${state.file.pageCount} pages…"
                        } else {
                            stringResource(R.string.converting)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SurfaceCard.copy(alpha = 0.90f)
                    )
                }
                is WheelUiState.Completed -> {
                    LaunchedEffect(state.result.outputFile.absolutePath) {
                        haptics.complete(view, hapticsEnabled)
                    }
                    CompletedRing(result = state.result)

                    if (state.result.isBatch) {
                        Spacer(modifier = Modifier.height(16.dp))
                        BatchPagePreviewStrip(
                            result = state.result,
                            onOpenPage = { idx -> onOpenPage(state.result, idx) }
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                    CompletedActionRow(
                        result = state.result,
                        isSystemShareOverlay = isSystemShareOverlay,
                        onShare = { onShareResult(state.result) },
                        onSaveSingle = { onSaveSingle(state.result) },
                        onSaveFolder = { onSaveFolder(state.result) },
                        onSaveZip = { onSaveZip(state.result) },
                        onOpenFirst = { onOpenPage(state.result, 0) },
                        onAgain = onConvertAgain,
                        onDone = onDismiss
                    )
                }
                is WheelUiState.Error -> ErrorRing(message = state.message, onDismiss = onDismiss)
                WheelUiState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun FilePill(file: DetectedFile) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = SurfaceCard.copy(alpha = 0.94f),
            shape = RoundedCornerShape(999.dp),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 220.dp)
                )
                Text(
                    text = FileActions.formatBytes(file.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        val mismatchText = file.mismatchExplanation
        if (mismatchText != null) {
            Surface(
                color = AmberSoft,
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = AmberText,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stringResource(R.string.header_mismatch, mismatchText),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveRadialWheel(
    file: DetectedFile,
    hoveredIndex: Int?,
    haptics: RingHaptics,
    hapticsEnabled: Boolean,
    onHoverSlice: (Int?) -> Unit,
    onCommitTarget: (FileFormat) -> Unit
) {
    val view = LocalView.current
    val targets = file.targets
    val sliceCount = targets.size

    val fanProgress = remember(file.uri, file.displayName) { Animatable(0f) }
    LaunchedEffect(file.uri, file.displayName) {
        fanProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    var dragAngleDeg by remember { mutableStateOf<Float?>(null) }
    var dragDistanceRatio by remember { mutableStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("radial_wheel_container"),
        contentAlignment = Alignment.Center
    ) {
        val wheelSizeDp = minOf(maxWidth, 340.dp)
        val density = LocalDensity.current
        val wheelSizePx = with(density) { wheelSizeDp.toPx() }
        val centerPx = wheelSizePx / 2f
        val outerRadiusPx = wheelSizePx * 0.445f
        val innerRadiusPx = wheelSizePx * 0.23f
        val hubSizeDp = wheelSizeDp * 0.405f
        val cancelRadiusPx = wheelSizePx * 0.62f

        val slicePopFactors = List(sliceCount) { idx ->
            animateFloatAsState(
                targetValue = if (hoveredIndex == idx) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
                label = "slicePop_$idx"
            ).value
        }

        Box(
            modifier = Modifier
                .size(wheelSizeDp)
                .pointerInput(file.uri, targets, hapticsEnabled) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()

                        var currentHit: Int? = RadialWheelGeometry.hitTestSlice(
                            dx = down.position.x - centerPx,
                            dy = down.position.y - centerPx,
                            sliceCount = sliceCount,
                            innerDeadZonePx = innerRadiusPx * 0.90f,
                            maxOuterRadiusPx = cancelRadiusPx
                        )
                        if (currentHit != null) haptics.tick(view, hapticsEnabled)
                        onHoverSlice(currentHit)

                        val initDx = down.position.x - centerPx
                        val initDy = down.position.y - centerPx
                        val initDist = hypot(initDx.toDouble(), initDy.toDouble()).toFloat()
                        dragAngleDeg = if (initDist > 16f) {
                            (atan2(initDy.toDouble(), initDx.toDouble()) * (180.0 / PI)).toFloat()
                        } else null
                        dragDistanceRatio = (initDist / outerRadiusPx).coerceIn(0f, 1.02f)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()

                            if (!change.pressed) {
                                val commitIdx = currentHit
                                dragAngleDeg = null
                                dragDistanceRatio = 0f
                                if (commitIdx != null && commitIdx in targets.indices) {
                                    haptics.confirm(view, hapticsEnabled)
                                    onCommitTarget(targets[commitIdx])
                                } else {
                                    onHoverSlice(null)
                                }
                                break
                            }

                            val dx = change.position.x - centerPx
                            val dy = change.position.y - centerPx
                            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                            dragAngleDeg = if (dist > 14f) {
                                (atan2(dy.toDouble(), dx.toDouble()) * (180.0 / PI)).toFloat()
                            } else null
                            dragDistanceRatio = (dist / outerRadiusPx).coerceIn(0f, 1.02f)

                            val newHit = RadialWheelGeometry.hitTestSlice(
                                dx = dx,
                                dy = dy,
                                sliceCount = sliceCount,
                                innerDeadZonePx = innerRadiusPx * 0.90f,
                                maxOuterRadiusPx = cancelRadiusPx
                            )
                            if (newHit != currentHit) {
                                if (newHit != null) haptics.tick(view, hapticsEnabled)
                                else if (currentHit != null) haptics.cancel(view, hapticsEnabled)
                                currentHit = newHit
                                onHoverSlice(newHit)
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val animProgress = fanProgress.value.coerceAtLeast(0f)
            val safeAlpha = animProgress.coerceIn(0f, 1f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                if (animProgress <= 0.01f || outerRadiusPx <= 1f) return@Canvas

                val gapDeg = 3.6f
                val fullSweep = 360f / sliceCount
                for (i in 0 until sliceCount) {
                    val pop = slicePopFactors[i].coerceAtLeast(0f)
                    val safePop = pop.coerceIn(0f, 1f)
                    val rIn = (innerRadiusPx + 5.dp.toPx() + pop * 3.dp.toPx()) * animProgress
                    val rOut = (outerRadiusPx + pop * 9.dp.toPx()) * animProgress
                    if (rOut <= 1f || rOut <= rIn) continue
                    val startDeg = RadialWheelGeometry.sliceStartAngleDeg(i, sliceCount) + gapDeg / 2f
                    val sweepDeg = (fullSweep - gapDeg) * animProgress.coerceAtLeast(0.05f)

                    val slicePath = buildAnnularSlicePath(c, rIn, rOut, startDeg, sweepDeg)
                    val fillColor = if (safePop > 0.08f) {
                        lerp(RingSliceIdle, CobaltPrimary, safePop)
                            .copy(alpha = ((0.88f + 0.12f * safePop) * safeAlpha).coerceIn(0f, 1f))
                    } else {
                        RingSliceIdle.copy(alpha = (0.90f * safeAlpha).coerceIn(0f, 1f))
                    }

                    drawPath(slicePath, color = fillColor)
                    drawPath(
                        slicePath,
                        color = if (safePop > 0.08f) Color.White.copy(alpha = 0.25f * safeAlpha) else RingSliceBorder.copy(alpha = safeAlpha),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Clean subtle drag guide dot
                val activeAngle = dragAngleDeg
                if (activeAngle != null && dragDistanceRatio > 0.18f) {
                    val rad = activeAngle * (PI / 180.0)
                    val endR = (outerRadiusPx * dragDistanceRatio).coerceAtLeast(innerRadiusPx)
                    drawLine(
                        color = SurfaceCard.copy(alpha = 0.55f),
                        start = Offset(
                            c.x + innerRadiusPx * 0.92f * cos(rad).toFloat(),
                            c.y + innerRadiusPx * 0.92f * sin(rad).toFloat()
                        ),
                        end = Offset(
                            c.x + endR * cos(rad).toFloat(),
                            c.y + endR * sin(rad).toFloat()
                        ),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Crisp icons + format labels centered in each slice
            for (i in 0 until sliceCount) {
                val target = targets[i]
                val pop = slicePopFactors[i].coerceAtLeast(0f)
                val midAngle = RadialWheelGeometry.sliceCenterAngleDeg(i, sliceCount)
                val labelRadiusPx = with(density) {
                    ((innerRadiusPx + outerRadiusPx) / 2f + 2.dp.toPx() + pop * 7.dp.toPx()) * animProgress
                }
                val (lx, ly) = RadialWheelGeometry.pointOnCircle(0f, 0f, labelRadiusPx, midAngle)
                val isActive = hoveredIndex == i
                val fg = if (isActive) SurfaceCard else TextPrimary

                Column(
                    modifier = Modifier
                        .offset { IntOffset(lx.roundToInt(), ly.roundToInt()) }
                        .scale(0.84f + 0.16f * animProgress + pop * 0.08f)
                        .alpha(safeAlpha)
                        .testTag("radial_slice_${target.shortLabel.lowercase()}")
                        .semantics {
                            contentDescription = "Convert to ${target.shortLabel}, ${target.description}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = target.iconVector(),
                        contentDescription = null,
                        tint = if (isActive) SurfaceCard else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = target.shortLabel,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = fg
                    )
                }
            }

            // Clean white circular center hub
            val hoveredFormat = hoveredIndex?.let { targets.getOrNull(it) }
            val hubScale by animateFloatAsState(
                targetValue = if (hoveredFormat != null) 0.96f else 1f,
                animationSpec = spring(dampingRatio = 0.78f),
                label = "hubScale"
            )

            Surface(
                modifier = Modifier
                    .size(hubSizeDp)
                    .scale(hubScale * (0.86f + 0.14f * animProgress)),
                shape = CircleShape,
                color = SurfaceCard,
                border = BorderStroke(
                    width = if (hoveredFormat != null || file.isExtensionMismatch) 2.dp else 1.dp,
                    color = when {
                        hoveredFormat != null -> CobaltPrimary
                        file.isExtensionMismatch -> AmberText
                        else -> DividerLight
                    }
                ),
                shadowElevation = 6.dp
            ) {
                AnimatedContent(
                    targetState = hoveredFormat,
                    transitionSpec = {
                        (fadeIn(tween(100)) + scaleIn(initialScale = 0.94f, animationSpec = tween(120)))
                            .togetherWith(fadeOut(tween(80)))
                    },
                    label = "hubContent"
                ) { target ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (target != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = file.format.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = CobaltPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = target.shortLabel,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = CobaltPrimary
                                )
                                Text(
                                    text = target.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = file.format.shortLabel,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = file.detailHint ?: file.signatureName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (file.isExtensionMismatch) AmberText else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectingHub() {
    val infinite = rememberInfiniteTransition(label = "inspect")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart),
        label = "inspectAngle"
    )
    Box(modifier = Modifier.size(148.dp), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.size(132.dp),
            shape = CircleShape,
            color = SurfaceCard
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "Reading…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = CobaltPrimary,
                startAngle = angle,
                sweepAngle = 92f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun ConvertingRing(
    sourceFormat: FileFormat,
    targetFormat: FileFormat,
    pageCount: Int
) {
    val infinite = rememberInfiniteTransition(label = "convert")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(880, easing = LinearEasing), RepeatMode.Restart),
        label = "convertRot"
    )

    Box(modifier = Modifier.size(182.dp), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.size(152.dp),
            shape = CircleShape,
            color = SurfaceCard
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = sourceFormat.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = targetFormat.shortLabel,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = CobaltPrimary
                )
                if (pageCount > 1 && targetFormat != FileFormat.ICO) {
                    Text(
                        text = "$pageCount pages",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 6.dp.toPx()
            drawArc(
                color = SurfaceCard.copy(alpha = 0.25f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2).coerceAtLeast(1f), (size.height - inset * 2).coerceAtLeast(1f)),
                style = Stroke(width = 3.dp.toPx())
            )
            drawArc(
                color = CobaltPrimary,
                startAngle = rotation - 90f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2).coerceAtLeast(1f), (size.height - inset * 2).coerceAtLeast(1f)),
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun CompletedRing(result: ConversionResult) {
    val bloom = remember(result.outputFile.absolutePath) { Animatable(0f) }
    LaunchedEffect(result.outputFile.absolutePath) {
        bloom.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow))
    }

    val delta = FileActions.formatDelta(result.sourceSizeBytes, result.outputSizeBytes)
    val deltaColor = if (result.deltaPercent <= 0) GreenText else AmberText

    Box(
        modifier = Modifier
            .size(196.dp)
            .scale(0.88f + 0.12f * bloom.value),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(176.dp),
            shape = CircleShape,
            color = SurfaceCard,
            shadowElevation = 8.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(CobaltPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = SurfaceCard,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (result.isBatch) "${result.pageCount} ${result.targetFormat.shortLabel}" else result.targetFormat.shortLabel,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = TextPrimary
                )
                Text(
                    text = "${FileActions.formatBytes(result.sourceSizeBytes)} → ${FileActions.formatBytes(result.outputSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = delta,
                    style = MaterialTheme.typography.labelSmall,
                    color = deltaColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val safeBloom = bloom.value.coerceIn(0f, 1f)
            val inset = 4.dp.toPx()
            drawArc(
                color = CobaltPrimary,
                startAngle = -90f,
                sweepAngle = 360f * safeBloom,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size((size.width - inset * 2).coerceAtLeast(1f), (size.height - inset * 2).coerceAtLeast(1f)),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun BatchPagePreviewStrip(
    result: ConversionResult,
    onOpenPage: (Int) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        itemsIndexed(result.outputFiles) { idx, file ->
            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenPage(idx) }
                    .testTag("batch_page_${idx + 1}")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(4.dp)
                ) {
                    AsyncImage(
                        model = file,
                        contentDescription = "Page ${idx + 1}",
                        modifier = Modifier
                            .size(width = 48.dp, height = 62.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SurfaceCanvas)
                    )
                    Text(
                        text = "Page ${idx + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedActionRow(
    result: ConversionResult,
    isSystemShareOverlay: Boolean,
    onShare: () -> Unit,
    onSaveSingle: () -> Unit,
    onSaveFolder: () -> Unit,
    onSaveZip: () -> Unit,
    onOpenFirst: () -> Unit,
    onAgain: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (result.isBatch) {
                ActionPill(Icons.Rounded.Share, stringResource(R.string.share_all_action), true, "result_share_button", onShare)
                ActionPill(Icons.Rounded.FolderOpen, stringResource(R.string.save_all_action), false, "result_save_button", onSaveFolder)
                ActionPill(Icons.Rounded.FolderZip, stringResource(R.string.save_zip_action), false, "result_zip_button", onSaveZip)
            } else {
                ActionPill(Icons.Rounded.Share, stringResource(R.string.share_action), true, "result_share_button", onShare)
                ActionPill(Icons.Rounded.SaveAlt, stringResource(R.string.save_action), false, "result_save_button", onSaveSingle)
                ActionPill(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.open_action), false, "result_open_button", onOpenFirst)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = Role.Button, onClick = onAgain)
                    .testTag("result_again_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = SurfaceCard.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.again_action), style = MaterialTheme.typography.labelLarge, color = SurfaceCard.copy(alpha = 0.92f))
                }
            }

            if (isSystemShareOverlay) {
                Surface(
                    color = SurfaceCard.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(role = Role.Button, onClick = onDone)
                        .testTag("result_done_button")
                ) {
                    Text(
                        text = stringResource(R.string.done_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = SurfaceCard,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    primary: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (primary) CobaltPrimary else SurfaceCard,
        contentColor = if (primary) SurfaceCard else TextPrimary,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun ErrorRing(
    message: String,
    onDismiss: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(horizontal = 24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(SurfaceCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.ErrorOutline, null, tint = RedError, modifier = Modifier.size(32.dp))
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = SurfaceCard,
            textAlign = TextAlign.Center
        )
        ActionPill(Icons.Rounded.Close, stringResource(R.string.done_action), false, "error_dismiss_button", onDismiss)
    }
}

private fun buildAnnularSlicePath(
    center: Offset,
    innerRadius: Float,
    outerRadius: Float,
    startAngleDeg: Float,
    sweepAngleDeg: Float
): Path {
    val outerRect = Rect(
        center.x - outerRadius,
        center.y - outerRadius,
        center.x + outerRadius,
        center.y + outerRadius
    )
    val innerRect = Rect(
        center.x - innerRadius,
        center.y - innerRadius,
        center.x + innerRadius,
        center.y + innerRadius
    )
    return Path().apply {
        arcTo(outerRect, startAngleDeg, sweepAngleDeg, forceMoveTo = true)
        arcTo(innerRect, startAngleDeg + sweepAngleDeg, -sweepAngleDeg, forceMoveTo = false)
        close()
    }
}

private fun FileFormat.iconVector(): ImageVector = when (this) {
    FileFormat.PDF -> Icons.Rounded.PictureAsPdf
    FileFormat.ZIP, FileFormat.GZIP, FileFormat.SEVEN_Z -> Icons.Rounded.FolderZip
    FileFormat.CSV -> Icons.Rounded.GridOn
    FileFormat.JSON, FileFormat.XML, FileFormat.HTML, FileFormat.SVG, FileFormat.BASE64 -> Icons.Rounded.Code
    FileFormat.PNG, FileFormat.JPEG, FileFormat.WEBP, FileFormat.BMP, FileFormat.ICO,
    FileFormat.GIF, FileFormat.HEIC, FileFormat.AVIF, FileFormat.TIFF -> Icons.Rounded.Image
    FileFormat.MARKDOWN, FileFormat.TXT, FileFormat.RTF -> Icons.Rounded.Description
    else -> Icons.Rounded.Archive
}
