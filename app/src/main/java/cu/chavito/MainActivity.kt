package cu.chavito

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import cu.chavito.ui.Chavito

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { Chavito(application as ChavitoApp) } }
}
