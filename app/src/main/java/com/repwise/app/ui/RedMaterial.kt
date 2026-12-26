package com.repwise.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.brandPage
import com.repwise.app.ui.theme.numberStyle

/*
 * The approved look (Dec 21) for the parts every screen uses. They have the same names as the Material ones, so all
 * screens get the same buttons, chips, switches, boxes, titles and bottom sheets.
 */

/** True inside a sheet's button area: buttons there fill the width, one under the other. */
private val LocalSheetButtons = compositionLocalOf { false }
internal val ButtonShape = RoundedCornerShape(17.dp)

@Composable
private fun Modifier.redButton(): Modifier = if (LocalSheetButtons.current) fillMaxWidth().heightIn(min = 54.dp) else heightIn(min = 46.dp)

/** The main action. */
@Composable
fun Button(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = ButtonShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(containerColor = Brand.Blue, contentColor = Color.White, disabledContainerColor = Brand.Quiet, disabledContentColor = Brand.Muted),
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 8.dp), content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(onClick = onClick, modifier = modifier.redButton(), enabled = enabled, shape = shape, colors = colors, contentPadding = contentPadding, content = content)

/** The quieter second action: dark grey, no outline. */
@Composable
fun OutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = ButtonShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(containerColor = Brand.Quiet, contentColor = Brand.Ink, disabledContainerColor = Brand.Quiet, disabledContentColor = Brand.Muted),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 8.dp), content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(onClick = onClick, modifier = modifier.redButton(), enabled = enabled, shape = shape, colors = colors, border = border, contentPadding = contentPadding, content = content)

/** Only an outline: "Not now", "Cancel", "Leave". */
@Composable
fun LineButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, border = BorderStroke(1.dp, Brand.Edge),
    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Brand.Ink, disabledContainerColor = Color.Transparent, disabledContentColor = Brand.Muted),
) { Text(text, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center) }

/** Full-width main and second buttons, as on the approved screens. */
@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, quiet: Boolean = false, onClick: () -> Unit) {
    val m = modifier.fillMaxWidth().heightIn(min = 54.dp)
    val label = @Composable { Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center) }
    if (quiet) OutlinedButton(onClick, m, enabled) { label() } else Button(onClick, m, enabled) { label() }
}

/** Words that act as a button, in the readable shade of your colour. In a sheet: a quiet full-width button. */
@Composable
fun TextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(contentColor = Brand.Link),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding, content: @Composable RowScope.() -> Unit,
) {
    if (LocalSheetButtons.current) OutlinedButton(onClick, modifier, enabled, content = content)
    else androidx.compose.material3.TextButton(onClick = onClick, modifier = modifier, enabled = enabled, shape = shape, colors = colors, contentPadding = contentPadding, content = content)
}

/** A round choice: red when chosen. */
@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Surface(
        onClick = onClick, enabled = enabled, shape = CircleShape, color = if (selected) Brand.Blue else Brand.Chip, contentColor = if (selected) Color.White else Brand.Ink,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.Line),
        modifier = modifier.graphicsLayer { alpha = if (enabled) 1f else 0.5f }.semantics { this.selected = selected; role = Role.RadioButton },
    ) {
        Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center, propagateMinConstraints = false) {
            ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)) { label() }
        }
    }
}

@Composable
fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Switch(
        checked, onCheckedChange, modifier, enabled = enabled, thumbContent = { },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = Brand.Blue, checkedBorderColor = Brand.Blue,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = Brand.Edge, uncheckedBorderColor = Brand.Edge,
        ),
    )

@Composable
private fun boxColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Brand.Card, unfocusedContainerColor = Brand.Card, disabledContainerColor = Brand.Card, errorContainerColor = Brand.Card,
    focusedBorderColor = Brand.Link, unfocusedBorderColor = Brand.Line, disabledBorderColor = Brand.Line,
    focusedLabelColor = Brand.Link, unfocusedLabelColor = Brand.Muted, unfocusedPlaceholderColor = Brand.Muted, focusedPlaceholderColor = Brand.Muted,
)

/** A box to type in. */
@Composable
fun OutlinedTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.titleSmall.copy(color = Color.Unspecified), label: (@Composable () -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null, prefix: (@Composable () -> Unit)? = null, suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null, isError: Boolean = false, visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE, minLines: Int = 1,
    shape: Shape = RoundedCornerShape(15.dp), colors: TextFieldColors = boxColors(),
) = androidx.compose.material3.OutlinedTextField(
    value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, readOnly = readOnly, textStyle = textStyle, label = label, placeholder = placeholder,
    leadingIcon = leadingIcon, trailingIcon = trailingIcon, prefix = prefix, suffix = suffix, supportingText = supportingText, isError = isError, visualTransformation = visualTransformation,
    keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = singleLine, maxLines = maxLines, minLines = minLines, shape = shape, colors = colors,
)

/** Titles sit on the page itself: back arrow and title on one row. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TopAppBar(
    title: @Composable () -> Unit, modifier: Modifier = Modifier, navigationIcon: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {},
    windowInsets: androidx.compose.foundation.layout.WindowInsets = androidx.compose.material3.TopAppBarDefaults.windowInsets,
) {
    Row(
        modifier.fillMaxWidth().windowInsetsPadding(windowInsets).padding(start = if (navigationIcon == null) 18.dp else 6.dp, end = 10.dp, top = 6.dp, bottom = 2.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        navigationIcon?.invoke()
        Box(Modifier.weight(1f).semantics { heading() }) { ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() } }
        actions()
    }
}

/** A full page with the soft light at the top (for pages that open over the app). */
@Composable
fun Page(content: @Composable () -> Unit) = Surface(Modifier.fillMaxSize().noteTouches().brandPage(), color = Color.Transparent, contentColor = Brand.Ink, content = content)

/** A sheet from the bottom: handle, title, what it's about, then full-width buttons. */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null, title: (@Composable () -> Unit)? = null, text: (@Composable () -> Unit)? = null,
    containerColor: Color = Brand.Card, properties: DialogProperties = DialogProperties(),
) {
    val still = motionOff()
    val up = remember { Animatable(if (still) 0f else 1f) }
    // Follows your finger by its handle: let go early and it springs back, pull it down and it closes.
    val pull = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val gone by androidx.compose.runtime.rememberUpdatedState(onDismissRequest)
    LaunchedEffect(Unit) { up.animateTo(0f, tween(360, easing = FluidEase)) }
    Dialog(onDismissRequest, DialogProperties(dismissOnBackPress = properties.dismissOnBackPress, dismissOnClickOutside = properties.dismissOnClickOutside, usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            // Behind the sheet: tap to close (when closing is allowed).
            Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, enabled = properties.dismissOnClickOutside, onClickLabel = null, onClick = onDismissRequest))
            Surface(
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), color = containerColor, contentColor = if (containerColor == Brand.Card) Brand.Ink else com.repwise.app.ui.theme.Focus.Text,
                border = BorderStroke(1.dp, Brand.Edge),
                modifier = modifier.noteTouches().graphicsLayer { translationY = up.value * size.height + pull.value.coerceAtLeast(0f) }.padding(top = 48.dp).widthIn(max = 640.dp).fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.fillMaxWidth().then(if (!properties.dismissOnClickOutside) Modifier else Modifier.pointerInput(Unit) {
                            var sum = 0f
                            detectVerticalDragGestures(
                                onDragStart = { sum = 0f },
                                onDragEnd = { scope.launch { if (sum > 90.dp.toPx()) { if (!still) pull.animateTo(sum + 700.dp.toPx(), tween(200)); gone() } else pull.animateTo(0f, spring(.7f, 400f)) } },
                                onDragCancel = { scope.launch { pull.animateTo(0f, spring(.7f, 400f)) } },
                            ) { change, y -> change.consume(); sum += y; scope.launch { pull.snapTo(sum) } }
                        }).padding(bottom = 6.dp), contentAlignment = Alignment.Center,
                    ) { Column { SheetHandle() } }
                    icon?.let { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CompositionLocalProvider(LocalContentColor provides Brand.Link) { it() } } }
                    title?.let { Box(Modifier.semantics { heading() }) { ProvideTextStyle(MaterialTheme.typography.titleLarge) { it() } } }
                    text?.let { Box(Modifier.fillMaxWidth().weight(1f, fill = false)) { ProvideTextStyle(MaterialTheme.typography.bodyMedium) { it() } } }
                    CompositionLocalProvider(LocalSheetButtons provides true) {
                        ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { confirmButton(); dismissButton?.invoke() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ColumnScope.SheetHandle() = Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 5.dp).clip(CircleShape).background(Brand.Edge))

// ---------------------------------------------------------------- small parts

/** SECTION NAME above a card. */
@Composable
fun Label(text: String, color: Color = Brand.Muted) =
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.7f, androidx.compose.ui.unit.TextUnitType.Sp)), color = color, modifier = Modifier.padding(top = 4.dp).semantics { heading() })

@Composable
fun Small(text: String, modifier: Modifier = Modifier, color: Color = Brand.Muted, center: Boolean = false) =
    Text(text, modifier, color = color, style = MaterialTheme.typography.bodySmall, textAlign = if (center) TextAlign.Center else null)

/** A thick rounded progress line. */
@Composable
fun Meter(part: Float, modifier: Modifier = Modifier, color: Color = Brand.Blue, height: Dp = 8.dp) =
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(Brand.Track)) { Box(Modifier.fillMaxWidth(fills(part.coerceIn(0f, 1f))).height(height).clip(CircleShape).background(color)) }

/** Fills up to [to] when it appears, and glides when it changes. */
@Composable
internal fun fills(to: Float): Float {
    val still = motionOff()
    val a = remember { Animatable(if (still) to else 0f) }
    LaunchedEffect(to) { if (still) a.snapTo(to) else a.animateTo(to, tween(650, easing = FluidEase)) }
    return a.value.coerceIn(0f, 1f)
}

/** One piece per set: green = done, red = the one you're on. */
@Composable
fun SetPieces(done: Int, total: Int, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    repeat(total.coerceIn(1, 20)) { i -> Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(if (i < done) Brand.Up else if (i == done) Brand.Blue else Brand.Track)) }
}

/** Chips that wrap onto more lines. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: (T) -> Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onSelect: (T) -> Unit) =
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, l) -> FilterChip(selected(v), { onSelect(v) }, { Text(l) }, enabled = enabled) }
    }

/** A ring with something in the middle. */
@Composable
fun Ring(part: Float, size: Dp, color: Color = Brand.Blue, width: Dp = 10.dp, content: @Composable () -> Unit) {
    val track = Brand.Track
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val w = width.toPx(); val s = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w); val o = androidx.compose.ui.geometry.Offset(w / 2, w / 2)
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(track, 0f, 360f, false, o, s, style = stroke)
            if (part > 0f) drawArc(color, -90f, 360f * part.coerceIn(0f, 1f), false, o, s, style = stroke)
        }
        content()
    }
}

/** A ring with an icon: backup, health, delete account. */
@Composable
fun RingIcon(icon: ImageVector, color: Color = Brand.Link, size: Dp = 128.dp, part: Float = 1f) =
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) { Ring(part, size, color) { Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.32f)) } }

/** A row with a switch at the end. */
@Composable
fun SwitchRow(icon: ImageVector?, title: String, sub: String?, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (icon != null) IconTile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!sub.isNullOrBlank()) Small(sub)
        }
        Switch(on, onChange, enabled = enabled)
    }

/** A person: picture, name, a line, and what's at the end. */
@Composable
fun PersonRow(name: String, sub: String?, username: String? = null, size: Dp = 44.dp, onClick: (() -> Unit)? = null, person: String = name, end: @Composable () -> Unit = {}) =
    Row((if (onClick != null) Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick) else Modifier).fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PersonAvatar(person, size.value.toInt(), username)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            if (!sub.isNullOrBlank()) Small(sub)
        }
        end()
    }

/** A big number with − and + either side. */
@Composable
fun BigStepper(label: String?, value: String, unit: String? = null, note: String? = null, less: String, more: String, onLess: () -> Unit, onMore: () -> Unit, onTap: (() -> Unit)? = null, size: Int = 58) =
    RedCard {
        if (label != null) Label(label)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundKey("−", less, onLess)
            Column(Modifier.weight(1f).let { if (onTap != null) it.clip(RoundedCornerShape(14.dp)).clickable(onClick = onTap) else it }, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, style = numberStyle(size))
                    if (unit != null) Small(" $unit", Modifier.padding(bottom = 12.dp))
                }
            }
            RoundKey("+", more, onMore)
        }
        if (note != null) Small(note, Modifier.fillMaxWidth(), center = true)
    }

@Composable
fun RoundKey(sign: String, label: String, onClick: () -> Unit) =
    Surface(onClick = onClick, shape = RoundedCornerShape(15.dp), color = Brand.Quiet, contentColor = Brand.Ink, modifier = Modifier.size(54.dp)) {
        Box(contentAlignment = Alignment.Center) { Text(sign, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.clearAndSetSemantics { contentDescription = label }) }
    }

/** What's coming, in grey shapes, while a page loads (instead of a spinner). */
@Composable
fun Skeleton(cards: Int = 2) {
    val still = motionOff()
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
        .animateFloat(0.45f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "skeleton")
    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = if (still) 1f else pulse.value }.semantics(mergeDescendants = true) { contentDescription = com.repwise.app.engine.tr("Loading…") }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(cards) { i ->
            RedCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Brand.Track))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(150.dp, 13.dp).clip(CircleShape).background(Brand.Track)); Box(Modifier.size(100.dp, 11.dp).clip(CircleShape).background(Brand.Track))
                    }
                }
                Box(Modifier.fillMaxWidth().height(if (i == 0) 92.dp else 62.dp).clip(RoundedCornerShape(14.dp)).background(Brand.Track))
            }
        }
    }
}

/** "You're offline": what still works, and Try again. */
@Composable
fun OfflineCard(message: String? = null, onRetry: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    RedCard(hot = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(Icons.Filled.CloudOff)
            Column(Modifier.weight(1f)) {
                Text(message ?: com.repwise.app.engine.tr("You're offline"), style = MaterialTheme.typography.titleSmall)
                Small(com.repwise.app.engine.tr("Your workouts still save on this phone."))
            }
        }
    }
    BigButton(com.repwise.app.engine.tr("Try again"), quiet = true, onClick = onRetry)
}

/** Text that fills a page's middle: a picture, a title, a line and one thing to do. */
@Composable
fun ColumnScope.BigTitle(title: String, sub: String?) {
    Text(title, Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    if (sub != null) Small(sub, Modifier.fillMaxWidth(), center = true)
}

/** The scrolling body of a page: 18 at the sides, 12 between cards. */
@Composable
fun PageBody(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)

/** A page that opens over the app: back and title, cards, and (when given) the main button pinned at the bottom. */
@Composable
fun FullPage(
    title: String, onDismiss: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, bottom: (@Composable ColumnScope.() -> Unit)? = null,
    /** Grows out of what you touched (posts, people, photos). Settings, privacy and health pages stay plain. */
    fluid: Boolean = false, content: @Composable ColumnScope.() -> Unit,
) {
    val back = remember { arrayOfNulls<() -> Unit>(1) }
    Dialog(onDismissRequest = { (back[0] ?: onDismiss)() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NoDim()
        val page = @Composable { close: () -> Unit ->
            Page {
                Column(Modifier.fillMaxSize()) {
                    TopAppBar(title = { Text(title) }, navigationIcon = { BackKey(close) }, actions = actions)
                    PageBody(Modifier.weight(1f), content = content)
                    if (bottom != null) Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = bottom)
                }
            }
        }
        if (fluid) FromTouch(onDismiss) { close -> androidx.compose.runtime.SideEffect { back[0] = close }; page(close) } else page(onDismiss)
    }
}

@Composable
fun BackKey(onClick: () -> Unit) = androidx.compose.material3.IconButton(onClick = onClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, com.repwise.app.engine.tr("Back")) }

/** Rows in one card with a thin line between them. */
@Composable
fun Rows(vararg rows: (@Composable () -> Unit)?, hot: Boolean = false) = Surface(
    shape = RoundedCornerShape(20.dp), color = if (hot) Brand.BlueSoft else Brand.Card, border = BorderStroke(1.dp, if (hot) Brand.BlueBorder else Brand.Line), modifier = Modifier.fillMaxWidth(),
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        rows.filterNotNull().forEachIndexed { i, r -> if (i > 0) androidx.compose.material3.HorizontalDivider(color = Brand.Divider); r() }
    }
}

/** A tick (chosen) or an empty circle. */
@Composable
fun Tick(on: Boolean) = if (on) Box(Modifier.size(28.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
else Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(2.dp, Brand.Muted.copy(alpha = 0.6f)), modifier = Modifier.size(28.dp)) {}

/** One icon, words beside it, in a card. */
@Composable
fun NoteCard(icon: ImageVector, text: String, sub: String? = null, end: (@Composable () -> Unit)? = null) = RedCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconTile(icon)
        Column(Modifier.weight(1f)) { Text(text, style = MaterialTheme.typography.titleSmall); if (sub != null) Small(sub) }
        end?.invoke()
    }
}
