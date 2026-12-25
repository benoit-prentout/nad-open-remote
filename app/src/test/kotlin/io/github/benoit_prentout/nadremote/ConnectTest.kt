package io.github.benoit_prentout.nadremote

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w392dp-h844dp-xhdpi")
class ConnectTest {
    @get:Rule val ui = createComposeRule()
    private val calls = Calls()
    private var menu = 0

    private fun show(amp: Amp = Amp()) = ui.setContent { FacadeTheme(FinishChoice.Graphite) { ConnectScreen(amp, calls.actions) { menu++ } } }
    private fun type(text: String) = ui.onNode(hasSetTextAction()).performScrollTo().performTextInput(text)

    @Test fun searching() {
        show(Amp().apply { scanning = true; message = R.string.searching })
        ui.onNodeWithText("Searching your network…").assertIsDisplayed()
        ui.onNodeWithContentDescription("Search my network").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Settings").assertIsEnabled().performClick()
        assertEquals(1, menu)
    }

    @Test fun savedAmpNotAnsweringYet() {
        show(Amp().apply { host = "192.168.1.30" })
        ui.onNodeWithText("Connecting to 192.168.1.30…").assertIsDisplayed()
    }

    @Test fun searchAgain() {
        show(Amp().apply { message = R.string.none_found })
        ui.onNodeWithContentDescription("Search my network").performClick()
        assertEquals(listOf("find"), calls.log)
    }

    @Test fun choosesOneOfSeveralAmps() {
        show(Amp().apply { found = linkedMapOf("192.168.1.30" to "NADC338", "192.168.1.31" to "NADT778") })
        ui.onNodeWithText("192.168.1.30").assertIsDisplayed()
        ui.onNodeWithText("192.168.1.31").performClick()
        assertEquals(listOf("connect 192.168.1.31:30001"), calls.log)
    }

    @Test fun invalidAddress() {
        show(); type("host:abc")
        ui.onNodeWithText("Connect").performScrollTo().performClick()
        ui.onNodeWithText("This address is not valid.").performScrollTo().assertIsDisplayed()
        assertEquals(emptyList<String>(), calls.log)
    }

    @Test fun validAddress() {
        show(); type("192.168.1.30")
        ui.onNodeWithText("Connect").performScrollTo().performClick()
        assertEquals(listOf("connect 192.168.1.30:30001"), calls.log)
    }

    @Test fun keyboardActionConnectsToo() {
        show(); type("192.168.1.30")
        ui.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("connect 192.168.1.30:30001"), calls.log)
    }
}
