package com.vaultbox.app.ui.share

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vaultbox.app.R
import com.vaultbox.app.domain.model.ThemeMode
import com.vaultbox.app.ui.MainActivity
import com.vaultbox.app.ui.theme.VaultBoxTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ShareActivity : ComponentActivity() {

    private val viewModel: ShareViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.setOpenAfterCallback { ideaId ->
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_OPEN_IDEA, ideaId)
            )
            finish()
        }
        viewModel.handleIntent(intent)

        setContent {
            val state by viewModel.state.collectAsState()
            VaultBoxTheme(mode = ThemeMode.DARK) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    QuickSaveSheet(
                        state = state,
                        onSelectProject = viewModel::selectProject,
                        onSelectTarget = viewModel::selectTarget,
                        onNoteChange = viewModel::setNote,
                        onTitleChange = viewModel::setTitle,
                        onSelectLink = viewModel::selectLink,
                        onSave = { openAfter -> viewModel.save(openAfter) },
                        onDismiss = { finish() }
                    )
                }
            }
            LaunchedEffect(state.closed, state.savedIdeaId) {
                if (state.closed && state.savedIdeaId != null) {
                    val projectName = state.projects.firstOrNull { it.id == state.selectedProjectId }?.name
                        ?: getString(R.string.inbox_name)
                    Toast.makeText(this@ShareActivity, getString(R.string.share_saved_toast, projectName), Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.handleIntent(intent)
    }
}
