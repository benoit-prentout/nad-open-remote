package org.openremote.nad

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SmokeTest {
    @get:Rule val ui = createComposeRule()

    @Test fun showsTheVolume() {
        ui.setContent { AmpTheme(ThemeChoice.Dark) { Screen(ampWith("Power" to "On", "Volume" to "-27.0"), Calls().actions) } }
        ui.onNodeWithText("-27.0").assertIsDisplayed()
    }
}
