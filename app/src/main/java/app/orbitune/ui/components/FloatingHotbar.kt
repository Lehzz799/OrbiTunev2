package app.orbitune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orbitune.i18n.AppStrings
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.theme.LocalOrbiTuneColors
import app.orbitune.ui.theme.SilverBlueGlow
import app.orbitune.ui.theme.SilverBluePrimary

enum class MainTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    SEARCH(Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    LIBRARY(Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
    ACCOUNT(Icons.Filled.Person, Icons.Outlined.Person, "nav_account");

    fun label(s: AppStrings): String = when (this) {
        HOME -> s.navHome
        SEARCH -> s.navSearch
        LIBRARY -> s.navLibrary
        ACCOUNT -> s.navAccount
    }
}

@Composable
fun FloatingHotbar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            SilverBlueGlow.copy(alpha = if (colors.isLight) 0.45f else 0.35f),
                            colors.floatingBarBorder,
                            colors.floatingBarBorder,
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(600f, 180f),
                    ),
                    shape = RoundedCornerShape(30.dp),
                ),
            shape = RoundedCornerShape(30.dp),
            color = colors.floatingBarSurface,
            shadowElevation = if (colors.isLight) 16.dp else 10.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MainTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            if (colors.isLight) SilverBluePrimary else SilverBlueGlow
                        } else {
                            colors.textSecondary
                        },
                        label = "tab_color",
                    )

                    val activeBrush = Brush.linearGradient(
                        colors = listOf(
                            SilverBlueGlow.copy(alpha = if (colors.isLight) 0.34f else 0.28f),
                            colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.14f),
                            colors.accentSoft.copy(alpha = 0.08f),
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(180f, 140f),
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(activeBrush)
                                        .border(
                                            width = 0.8.dp,
                                            brush = Brush.linearGradient(
                                                colors = listOf(
                                                    SilverBlueGlow.copy(alpha = 0.65f),
                                                    Color.Transparent,
                                                ),
                                                start = Offset(0f, 0f),
                                                end = Offset(90f, 70f),
                                            ),
                                            shape = RoundedCornerShape(24.dp),
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelectTab(tab) },
                            )
                            .testTag(tab.testTag),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val tabLabel = tab.label(s)
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tabLabel,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
