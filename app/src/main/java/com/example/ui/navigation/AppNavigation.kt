package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.ai.BlueprintAiGenerator
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOut
import com.example.data.repository.BlueprintRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlueprintWorkspaceScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.viewmodel.GenerationState
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_STUDIO = "studio"
const val ROUTE_WORKSPACE = "workspace/{blueprintId}"

@Composable
fun AppNavigation(
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  auth: FirebaseAuth = Firebase.auth,
) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    val uid = user.uid
    key(uid) {
      AuthenticatedStudioNav(
        currentUserId = uid,
        userEmail = user.email,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme,
      )
    }
  }
}

@Composable
private fun AuthenticatedStudioNav(
  currentUserId: String,
  userEmail: String?,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val studioViewModel: StudioViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(databaseId)
        StudioViewModel(
          repository = BlueprintRepository(firestore),
          aiGenerator = BlueprintAiGenerator(),
          currentUserId = currentUserId,
        )
      }
    },
  )

  val navController = rememberNavController()
  val blueprintsState by studioViewModel.blueprintsState.collectAsStateWithLifecycle()
  val promptText by studioViewModel.promptText.collectAsStateWithLifecycle()
  val constraints by studioViewModel.constraints.collectAsStateWithLifecycle()
  val generationState by studioViewModel.generationState.collectAsStateWithLifecycle()
  val actionError by studioViewModel.actionError.collectAsStateWithLifecycle()
  val advisorState by studioViewModel.advisorState.collectAsStateWithLifecycle()

  NavHost(
    navController = navController,
    startDestination = ROUTE_STUDIO,
  ) {
    composable(ROUTE_STUDIO) {
      LaunchedEffect(generationState) {
        val state = generationState
        if (state is GenerationState.Success) {
          studioViewModel.clearGenerationState()
          navController.navigate("workspace/${state.blueprintId}")
        }
      }

      StudioHomeScreen(
        blueprintsState = blueprintsState,
        promptText = promptText,
        constraints = constraints,
        generationState = generationState,
        actionError = actionError,
        isDarkTheme = isDarkTheme,
        userEmail = userEmail,
        onToggleTheme = onToggleTheme,
        onSignOut = {
          signOut(credentialManager = credentialManager, scope = scope)
        },
        onPromptChanged = studioViewModel::updatePrompt,
        onConstraintsChanged = studioViewModel::updateConstraints,
        onGenerateClick = studioViewModel::generateAndSaveBlueprint,
        onClearGenerationError = studioViewModel::clearGenerationState,
        onClearActionError = studioViewModel::clearActionError,
        onOpenBlueprint = { blueprintId ->
          studioViewModel.clearAdvisorChat()
          navController.navigate("workspace/$blueprintId")
        },
        onToggleStarred = studioViewModel::toggleStarred,
        onDeleteBlueprint = { blueprintId ->
          studioViewModel.deleteBlueprint(blueprintId)
        },
      )
    }

    composable(
      route = ROUTE_WORKSPACE,
      arguments = listOf(navArgument("blueprintId") { type = NavType.StringType }),
    ) { backStackEntry ->
      val blueprintId = backStackEntry.arguments?.getString("blueprintId").orEmpty()
      val activeBlueprint = (blueprintsState as? UiState.Success)
        ?.data
        ?.firstOrNull { it.id == blueprintId }

      BlueprintWorkspaceScreen(
        blueprint = activeBlueprint,
        generationState = generationState,
        advisorState = advisorState,
        onNavigateBack = {
          studioViewModel.clearAdvisorChat()
          navController.popBackStack()
        },
        onToggleStarred = studioViewModel::toggleStarred,
        onToggleBomSourced = studioViewModel::toggleBomItemSourced,
        onToggleStepCompleted = studioViewModel::toggleAssemblyStepCompleted,
        onRefineBlueprint = studioViewModel::refineBlueprint,
        onClearGenerationState = studioViewModel::clearGenerationState,
        onAskAdvisor = studioViewModel::askAdvisor,
      )
    }
  }
}
