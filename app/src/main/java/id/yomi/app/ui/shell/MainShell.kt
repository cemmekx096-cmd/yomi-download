package id.yomi.app.ui.shell

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.ThemeMode
import id.yomi.app.ui.theme.YomiTheme

/**
 * Cangkang aplikasi: banner Mode penyamaran (bila aktif), isi tab, dan navigasi bawah lima tab.
 * Isi tab diberikan lewat [content]; padding dari Scaffold harus dipasang oleh isi itu.
 */
@Composable
fun MainShell(
    state: ShellUiState,
    actions: ShellActions,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = { if (state.incognito) IncognitoBanner() },
        bottomBar = { MainNavigationBar(state = state, actions = actions) },
        content = content,
    )
}

@Composable
private fun IncognitoBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Text(
            text = stringResource(R.string.shell_incognito_banner),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun MainNavigationBar(state: ShellUiState, actions: ShellActions) {
    NavigationBar {
        MainTab.entries.forEach { tab ->
            val selected = tab == state.tab
            val badge = when (tab) {
                MainTab.UPDATES -> state.newEpisodeCount
                MainTab.DOWNLOADS -> state.queueCount
                else -> 0
            }
            // Sumber interaksi dipakai untuk membaca status "sedang ditekan" agar ikon bisa mengecil.
            val interaction = remember(tab) { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            NavigationBarItem(
                selected = selected,
                onClick = { actions.onTab(tab) },
                icon = { TabIcon(tab = tab, selected = selected, pressed = pressed, badgeCount = badge) },
                label = { Text(stringResource(tab.labelRes())) },
                alwaysShowLabel = true,
                interactionSource = interaction,
            )
        }
    }
}

/**
 * Ikon tab beranimasi: memantul (pegas) saat ditekan dan saat dipilih, dan berganti mulus
 * antara ikon garis dan ikon terisi.
 */
@Composable
private fun TabIcon(tab: MainTab, selected: Boolean, pressed: Boolean, badgeCount: Int) {
    val scale by animateFloatAsState(
        targetValue = tabIconScale(pressed = pressed, selected = selected),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tabIconScale",
    )
    BadgedBox(
        badge = {
            if (badgeCount > 0) {
                Badge { Text(badgeText(badgeCount)) }
            }
        },
    ) {
        Crossfade(
            targetState = selected,
            animationSpec = tween(durationMillis = 200),
            label = "tabIconFill",
        ) { isSelected ->
            // Ikon dekoratif: label teks tab sudah dibaca oleh pembaca layar.
            Icon(
                imageVector = tab.icon(isSelected),
                contentDescription = null,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
    }
}

@StringRes
private fun MainTab.labelRes(): Int = when (this) {
    MainTab.HOME -> R.string.tab_home
    MainTab.BROWSE -> R.string.tab_browse
    MainTab.UPDATES -> R.string.tab_updates
    MainTab.DOWNLOADS -> R.string.tab_downloads
    MainTab.HISTORY -> R.string.tab_history
}

private fun MainTab.icon(selected: Boolean): ImageVector = when (this) {
    MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    MainTab.BROWSE -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
    MainTab.UPDATES -> if (selected) Icons.Filled.NewReleases else Icons.Outlined.NewReleases
    MainTab.DOWNLOADS -> if (selected) Icons.Filled.Download else Icons.Outlined.Download
    MainTab.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
}

@Preview(showBackground = true, name = "Terang")
@Composable
private fun MainShellPreview() {
    YomiTheme(display = DisplaySettings()) {
        MainShell(
            state = ShellUiState(tab = MainTab.HOME, queueCount = 2, newEpisodeCount = 120, incognito = true),
            actions = ShellActions {},
        ) { padding ->
            TabPlaceholder(title = "Home", stageLabel = "T4", modifier = Modifier.padding(padding))
        }
    }
}

@Preview(showBackground = true, name = "Gelap")
@Composable
private fun MainShellDarkPreview() {
    YomiTheme(display = DisplaySettings(themeMode = ThemeMode.DARK)) {
        MainShell(
            state = ShellUiState(tab = MainTab.DOWNLOADS, queueCount = 5, newEpisodeCount = 0, incognito = false),
            actions = ShellActions {},
        ) { padding ->
            TabPlaceholder(title = "Unduhan", stageLabel = "T7", modifier = Modifier.padding(padding))
        }
    }
}
