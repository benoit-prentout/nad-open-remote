package io.github.benoit_prentout.nadremote

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SmokeTest {
    @get:Rule val ui = createComposeRule()

    @Test fun showsTheVolume() {
        ui.setContent { FacadeTheme(FinishChoice.Graphite) { RemoteScreen(ampWith("Power" to "On", "Volume" to "-27.0"), Calls().actions) {} } }
        ui.onNodeWithContentDescription("-27.0 dB").assertIsDisplayed()
    }
}
