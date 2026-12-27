package com.vaultbox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.vaultbox.data.backup.BackupService
import com.vaultbox.data.repository.IdeaRepository
import com.vaultbox.data.repository.ProjectRepository
import com.vaultbox.ui.navigation.VaultApp
import com.vaultbox.ui.theme.VaultBoxTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var ideaRepository: IdeaRepository

    @Inject
    lateinit var projectRepository: ProjectRepository

    @Inject
    lateinit var backupService: BackupService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VaultBoxTheme {
                LaunchedEffect(Unit) {
                    projectRepository.ensureDefaultProjects()
                    ideaRepository.schedulePendingPreviews()
                }
                VaultApp(
                    ideaRepository = ideaRepository,
                    projectRepository = projectRepository,
                    backupService = backupService,
                )
            }
        }
    }
}
