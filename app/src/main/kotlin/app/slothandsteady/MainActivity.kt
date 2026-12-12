package app.slothandsteady

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.slothandsteady.ui.AppRoot
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import app.slothandsteady.ui.theme.SlothTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SlothTheme {
                // test tags double as resource ids, so Maestro and uiautomator see them (lld/12-ui-testing.md, phase 5)
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.semantics { testTagsAsResourceId = true }) {
                    AppRoot(SlothApp.model)
                }
            }
        }
    }
}
