package com.decio.plaza

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val OuterCorner = 21.dp
private val InnerCorner = 7.dp
private val JoinGap = 3.dp

private enum class SettingsPage(val label: String, val icon: ImageVector) {
    Appearance("Appearance", Icons.Rounded.Palette),
    Shorts("Shorts", Icons.Rounded.SmartDisplay),
    SearchButton("Search button", Icons.Rounded.Search),
    SponsorBlock("SponsorBlock", Icons.Rounded.Shield),
    Language("Language", Icons.Rounded.Translate),
    Content("Content", Icons.Rounded.Public),
    About("About", Icons.Rounded.Info),
}

@Composable
fun SettingsScreen(onSignIn: () -> Unit, onSignedOut: () -> Unit, onBack: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var page by remember { mutableStateOf<SettingsPage?>(null) }
    val goBack: () -> Unit = { if (page != null) page = null else onBack() }
    BackHandler(onBack = goBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(c.surface)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).pressable(onClick = goBack), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back"))
            }
            Spacer(Modifier.width(6.dp))
            Text(
                page?.let { tr(it.label) } ?: tr("Settings"),
                fontFamily = RoundedHeavy, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Crossfade(targetState = page, label = "settingsPage", modifier = Modifier.weight(1f)) { current ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp),
            ) {
                if (current == null) {
                    FrontPage(onSignIn, onSignedOut) { page = it }
                } else {
                    PageBody(current)
                }
            }
        }
    }
}

@Composable
private fun FrontPage(onSignIn: () -> Unit, onSignedOut: () -> Unit, onOpen: (SettingsPage) -> Unit) {
    val c = MaterialTheme.colorScheme
    AccountCard(onSignIn, onSignedOut)
    if (Account.profile == null) {
        Spacer(Modifier.height(8.dp))
        Text(
            tr("Google treats unofficial apps as against its terms and can suspend accounts that use them. ") +
                tr("A secondary Google account keeps that risk away from your main one."),
            color = c.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
    Spacer(Modifier.height(16.dp))
    val pages = SettingsPage.entries
    Joined(pages.size) { i, shape ->
        val page = pages[i]
        Tile(page.icon, tr(page.label), summaryOf(page), shape) { onOpen(page) }
    }
    Spacer(Modifier.height(16.dp))
    DeveloperCard()
}

@Composable
private fun PageBody(page: SettingsPage) {
    when (page) {
        SettingsPage.Appearance -> SettingsCard { AppearanceSettings() }
        SettingsPage.Shorts -> SettingsCard { ShortsSettings() }
        SettingsPage.SearchButton -> SettingsCard { SearchButtonSettings() }
        SettingsPage.SponsorBlock -> SettingsCard { SponsorBlockSettings() }
        SettingsPage.Language -> SettingsCard { LanguageSettings() }
        SettingsPage.Content -> SettingsCard { ContentSettings() }
        SettingsPage.About -> AboutPage()
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().tonedSurface(RoundedCornerShape(24.dp), c.surfaceContainer).padding(18.dp)) {
        content()
    }
}

@Composable
private fun AccountCard(onSignIn: () -> Unit, onSignedOut: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val profile = Account.profile
    val shape = RoundedCornerShape(OuterCorner)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (profile == null) Modifier.pressable(pressedScale = 0.98f, onClick = onSignIn) else Modifier)
            .clip(shape)
            .background(c.surfaceContainer)
            .padding(horizontal = 17.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (profile == null) {
            IconSquare(Icons.Rounded.AccountCircle)
        } else {
            ChannelAvatar(profile.avatar, profile.name, size = 44)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                profile?.name ?: tr("Sign in with Google"),
                fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                profile?.handle ?: tr("Likes, subscriptions and history sync to your account"),
                color = c.onSurfaceVariant, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        if (profile != null) {
            Spacer(Modifier.width(10.dp))
            PillButton(tr("Sign out"), { Account.signOut(); onSignedOut() })
        } else {
            Icon(Icons.Rounded.ChevronRight, null, tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun DeveloperCard() {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OuterCorner))
            .background(c.surfaceContainer)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            tr("Made by") + " " + AboutInfo.DEVELOPER,
            fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            tr("Say hi, or support the project"),
            color = c.onSurfaceVariant, fontSize = 12.5.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LinkPill(Icons.AutoMirrored.Rounded.Send, "Telegram", Modifier.weight(1f)) { context.openLink(AboutInfo.TELEGRAM_URL) }
            LinkPill(Icons.Rounded.LocalCafe, tr("Support"), Modifier.weight(1f)) { context.openLink(AboutInfo.SUPPORT_URL) }
        }
        Spacer(Modifier.height(10.dp))
        LinkPill(Icons.Rounded.MailOutline, tr("Email the developer"), Modifier.fillMaxWidth()) { context.writeEmail("Plaza feedback") }
    }
}

@Composable
private fun LinkPill(icon: ImageVector, text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .clip(CircleShape)
            .background(c.secondaryContainer)
            .height(48.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.onSecondaryContainer, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = c.onSecondaryContainer, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1)
    }
}

@Composable
private fun AboutPage() {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val sendReport = rememberProblemReportSender()
    Spacer(Modifier.height(4.dp))
    Joined(2) { i, shape ->
        if (i == 0) {
            Tile(Icons.Rounded.SystemUpdateAlt, tr("Version") + " " + BuildConfig.VERSION_NAME, updateLine(), shape) {
                if (AppUpdate.available != null) AppUpdate.install(context) else AppUpdate.checkNow()
            }
        } else {
            Tile(Icons.Rounded.BugReport, tr("Send problem report"), tr("Opens your email app with the report filled in"), shape, onClick = sendReport)
        }
    }
    Spacer(Modifier.height(22.dp))
    Text(
        tr("About the developer"),
        color = c.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp,
        modifier = Modifier.padding(start = 16.dp, bottom = 9.dp),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OuterCorner))
            .background(c.surfaceContainer)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(AboutInfo.DEVELOPER, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("Plaza is made and maintained by Hanz Dev Official. Questions, ideas and bug reports are welcome."),
            color = c.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp,
        )
    }
    Spacer(Modifier.height(JoinGap + 8.dp))
    Joined(3) { i, shape ->
        when (i) {
            0 -> Tile(Icons.AutoMirrored.Rounded.Send, "Telegram", AboutInfo.TELEGRAM_URL.removePrefix("https://"), shape) { context.openLink(AboutInfo.TELEGRAM_URL) }
            1 -> Tile(Icons.Rounded.LocalCafe, tr("Support the developer"), AboutInfo.SUPPORT_URL.removePrefix("https://"), shape) { context.openLink(AboutInfo.SUPPORT_URL) }
            else -> Tile(Icons.Rounded.MailOutline, "Email", AboutInfo.EMAIL, shape) { context.writeEmail("Plaza feedback") }
        }
    }
}

@Composable
private fun updateLine(): String {
    val available = AppUpdate.available
    if (available != null) {
        return when (AppUpdate.phase) {
            AppUpdate.Phase.Ready -> tr("Update available") + " " + available.version + " · " + tr("Tap to install")
            AppUpdate.Phase.Downloading -> "${(AppUpdate.progress * 100).toInt()}%"
            AppUpdate.Phase.Installing -> tr("Installing")
            AppUpdate.Phase.Failed -> tr("Update failed. Tap to try again")
        }
    }
    return when (AppUpdate.check) {
        AppUpdate.Check.Idle -> tr("Tap to check for updates")
        AppUpdate.Check.Checking -> tr("Checking…")
        AppUpdate.Check.UpToDate -> tr("You're on the latest version")
        AppUpdate.Check.Failed -> tr("Couldn't check. Try again later")
        AppUpdate.Check.Disabled -> tr("Updates aren't set up in this build")
    }
}

@Composable
private fun summaryOf(page: SettingsPage): String {
    val on = tr("On")
    val off = tr("Off")
    return when (page) {
        SettingsPage.Appearance -> {
            val mode = when (ThemeSettings.mode) {
                "light" -> tr("Light")
                "dark" -> tr("Dark")
                "amoled" -> "AMOLED"
                else -> tr("System")
            }
            val theme = PLAZA_THEMES.firstOrNull { it.hex.equals(ThemeSettings.seed, ignoreCase = true) }?.name ?: tr("Wallpaper")
            "$theme · $mode"
        }
        SettingsPage.Shorts -> if (ShortsSetting.enabled) on else off
        SettingsPage.SearchButton -> if (SearchPlacement.top) tr("Top") else tr("Navigation")
        SettingsPage.SponsorBlock -> if (SponsorBlock.enabled) on else off
        SettingsPage.Language -> if (AppLanguage.code == AppLanguage.ID) "Bahasa Indonesia" else "English"
        SettingsPage.Content -> {
            val language = LocaleSettings.languages.firstOrNull { it.code == LocaleSettings.language }?.label ?: LocaleSettings.language
            val country = LocaleSettings.countries.firstOrNull { it.code == LocaleSettings.country }?.label ?: LocaleSettings.country
            "$language · ${tr(country)}"
        }
        SettingsPage.About -> tr("Version") + " " + BuildConfig.VERSION_NAME
    }
}

@Composable
private fun Joined(count: Int, item: @Composable (index: Int, shape: Shape) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(JoinGap)) {
        for (i in 0 until count) item(i, joinedShape(i, count))
    }
}

private fun joinedShape(index: Int, count: Int): Shape {
    val top = if (index == 0) OuterCorner else InnerCorner
    val bottom = if (index == count - 1) OuterCorner else InnerCorner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun Tile(icon: ImageVector, title: String, line: String?, shape: Shape, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .clip(shape)
            .background(c.surfaceContainer)
            .heightIn(min = 78.dp)
            .padding(horizontal = 17.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconSquare(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (line != null) {
                Spacer(Modifier.height(4.dp))
                Text(line, color = c.onSurfaceVariant, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun IconSquare(icon: ImageVector) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(c.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = c.primary, modifier = Modifier.size(22.dp))
    }
}
