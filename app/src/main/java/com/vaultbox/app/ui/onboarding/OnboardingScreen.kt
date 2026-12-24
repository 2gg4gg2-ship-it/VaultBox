package com.vaultbox.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vaultbox.app.R
import com.vaultbox.app.ui.theme.ProjectPalette
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val pagerState = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val selected = viewModel.selectedTemplates.collectAsState().value

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            when (page) {
                0 -> OnboardingPage(
                    title = stringResource(R.string.onboarding_1_title),
                    text = stringResource(R.string.onboarding_1_text)
                )
                1 -> OnboardingPage(
                    title = stringResource(R.string.onboarding_2_title),
                    text = stringResource(R.string.onboarding_2_text)
                )
                2 -> OnboardingPage(
                    title = stringResource(R.string.onboarding_3_title),
                    text = stringResource(R.string.onboarding_3_text)
                )
                else -> TemplatesPage(
                    selected = selected,
                    onToggle = viewModel::toggleTemplate
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (pagerState.currentPage < 3) {
                TextButton(onClick = {
                    scope.launch { pagerState.animateScrollToPage(3) }
                }) { Text(stringResource(R.string.onboarding_skip)) }
                Button(onClick = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }) { Text(stringResource(R.string.onboarding_next)) }
            } else {
                Spacer(Modifier.height(48.dp))
                Button(
                    onClick = {
                        viewModel.finish(onDone)
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text(stringResource(R.string.onboarding_start)) }
            }
        }
    }
}

@Composable
private fun OnboardingPage(title: String, text: String) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TemplatesPage(selected: List<OnboardingViewModel.Template>, onToggle: (Int) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.onboarding_projects_title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.onboarding_projects_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OnboardingViewModel.TEMPLATES.forEachIndexed { index, template ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = selected.any { it.index == index },
                    onCheckedChange = { onToggle(index) }
                )
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                        .background(Color(template.color).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(ProjectPalette.iconFor(template.iconKey), null, tint = Color(template.color))
                }
                Text(
                    stringResource(template.nameRes),
                    modifier = Modifier.padding(start = 12.dp),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
