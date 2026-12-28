package com.gadgeski.voxtrace

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun control(label: Int) = compose.onNodeWithText(compose.activity.getString(label))

    @Test
    fun noFileDisablesProcessingPlaybackAndExport() {
        control(R.string.open_file).assertIsEnabled()
        control(R.string.process).assertIsNotEnabled()
        control(R.string.original).assertIsNotEnabled()
        control(R.string.processed).assertIsNotEnabled()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.play))
            .assertIsNotEnabled()
        control(R.string.save).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun effectsAreIndependentAndSurviveRecreation() {
        control(R.string.voice).performScrollTo().assertIsOn().performClick().assertIsOff()
        control(R.string.noise).assertIsOn()
        compose.activityRule.scenario.recreate()
        control(R.string.voice).assertIsOff()
        control(R.string.noise).performScrollTo().performClick().assertIsOff()
    }
}
