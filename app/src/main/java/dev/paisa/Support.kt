package dev.paisa

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

private const val project = "https://github.com/rashid-mk/paisa"

@Composable
fun SupportPaisa() {
    val context = LocalContext.current
    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser available. Visit github.com/rashid-mk/paisa", Toast.LENGTH_LONG).show()
        }
    }
    Panel {
        Seal(Icons.Rounded.Favorite, 48)
        Text("Help keep Paisa free", style = MaterialTheme.typography.titleLarge)
        Text("If Paisa makes tracking your money easier, you can help fund its development. Every feature stays free for everyone.")
        Button({ open("$project/blob/main/SUPPORT.md") }, Modifier.fillMaxWidth()) {
            Text("View donation options")
        }
        Hint("Opens GitHub. Paisa sends no balances or transaction details. Always check the recipient before paying.")
    }
    Panel {
        Text("Contribute in other ways", style = MaterialTheme.typography.titleMedium)
        Hint("Report a problem or suggest a feature. GitHub issues are public. Leave out financial details, receipts and backups.")
        OutlinedButton({ open("$project/issues") }, Modifier.fillMaxWidth()) { Text("Give feedback") }
        TextButton({ open(project) }, Modifier.fillMaxWidth()) { Text("View source code · MIT licence") }
        TextButton({ open("$project/blob/main/PRIVACY.md") }, Modifier.fillMaxWidth()) { Text("Privacy policy") }
    }
}
