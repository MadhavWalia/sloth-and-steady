package app.slothandsteady

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.slothandsteady.ui.AppRoot
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import app.slothandsteady.ui.theme.SlothTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // the Appearance setting (D62): the theme, and the status and navigation bar icons with it
            val settings by SlothApp.model.state.collectAsState()
            val dark = app.slothandsteady.ui.theme.isDark(settings.settings.theme)
            androidx.compose.runtime.LaunchedEffect(dark) {
                enableEdgeToEdge(SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                    SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark })
            }
            SlothTheme(dark) {
                // test tags double as resource ids, so Maestro and uiautomator see them (lld/12-ui-testing.md, phase 5)
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.semantics { testTagsAsResourceId = true }) {
                    AppRoot(SlothApp.model)
                }
            }
        }
    }
}
