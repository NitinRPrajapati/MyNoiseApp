package com.ahmedabad.noisemeter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.theme.appColors

/**
 * A page: title bar, content on the grey background, and an optional bar fixed at the bottom.
 *
 * @param onBack shows a back arrow; null on a tab's first page.
 * @param scrollable false when the content manages its own scrolling or fills the height.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().background(appColors.background)) {
        TopAppBar(
            title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                }
            },
            actions = actions,
            windowInsets = WindowInsets(0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = appColors.surface,
                scrolledContainerColor = appColors.surface,
            ),
        )
        HorizontalDivider(thickness = 1.dp, color = appColors.divider)
        val body = Modifier.weight(1f).fillMaxWidth()
        Column(
            if (scrollable) body.verticalScroll(rememberScrollState()) else body,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (scrollable) Spacer(Modifier.height(0.dp))
            content()
            if (scrollable) Spacer(Modifier.height(12.dp))
        }
        if (bottomBar != null) {
            HorizontalDivider(thickness = 1.dp, color = appColors.divider)
            Column(Modifier.fillMaxWidth().background(appColors.surface)) { bottomBar() }
        }
    }
}

/** Body text inside a section. */
@Composable
fun BodyText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium)
}
