package app.slothandsteady

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.slothandsteady.ui.AppRoot
import app.slothandsteady.ui.theme.SlothTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SlothTheme { AppRoot(SlothApp.model) } }
    }
}
