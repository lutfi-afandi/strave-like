package com.mecut.track.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.mecut.track.container
import com.mecut.track.data.Settings
import com.mecut.track.ui.intro.BrandIntro
import com.mecut.track.ui.onboarding.OnboardingScreen
import kotlinx.coroutines.launch

private enum class Stage { Intro, Loading, Onboarding, App }

/**
 * App entry flow: animated brand intro → first-run setup (only until completed once) → main app.
 * [settings] is null until DataStore has loaded; the system splash stays up until then.
 */
@Composable
fun JejakRoot(settings: Settings?) {
    val container = LocalContext.current.container
    val scope = rememberCoroutineScope()
    // Reopening the app mid-run (e.g. from the tracking notification) skips the intro.
    var introDone by rememberSaveable { mutableStateOf(container.trackingManager.state.value.isActive) }

    val stage = when {
        !introDone -> Stage.Intro
        settings == null -> Stage.Loading
        !settings.onboarded -> Stage.Onboarding
        else -> Stage.App
    }
    AnimatedContent(
        stage,
        transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(260)) },
        label = "root",
    ) { s ->
        when (s) {
            Stage.Intro -> BrandIntro(onDone = { introDone = true })
            Stage.Loading -> Box(Modifier.fillMaxSize())
            Stage.Onboarding -> OnboardingScreen(onDone = { scope.launch { container.settings.setOnboarded() } })
            Stage.App -> JejakNavHost()
        }
    }
}
