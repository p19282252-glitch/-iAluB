package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BlueprintAiGenerator
import com.example.data.model.HardwareBlueprint
import com.example.data.model.HardwareConstraints
import com.example.data.repository.BlueprintRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationState {
  data object Idle : GenerationState
  data class Generating(val stage: String, val charsReceived: Int = 0) : GenerationState
  data class Success(val blueprintId: String) : GenerationState
  data class Error(val message: String) : GenerationState
}

data class AdvisorMessage(
  val role: String,
  val text: String,
)

data class AdvisorUiState(
  val messages: List<AdvisorMessage> = emptyList(),
  val streamingReply: String = "",
  val isStreaming: Boolean = false,
  val errorMessage: String? = null,
)

class StudioViewModel(
  private val repository: BlueprintRepository,
  private val aiGenerator: BlueprintAiGenerator,
  private val currentUserId: String,
) : ViewModel() {

  val blueprintsState: StateFlow<UiState<List<HardwareBlueprint>>> =
    repository.observeBlueprints(currentUserId)
      .map<List<HardwareBlueprint>, UiState<List<HardwareBlueprint>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing blueprints", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load blueprints"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _promptText = MutableStateFlow("")
  val promptText: StateFlow<String> = _promptText.asStateFlow()

  private val _constraints = MutableStateFlow(HardwareConstraints())
  val constraints: StateFlow<HardwareConstraints> = _constraints.asStateFlow()

  private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
  val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

  private val _actionError = MutableStateFlow<String?>(null)
  val actionError: StateFlow<String?> = _actionError.asStateFlow()

  private val _advisorState = MutableStateFlow(AdvisorUiState())
  val advisorState: StateFlow<AdvisorUiState> = _advisorState.asStateFlow()

  fun updatePrompt(text: String) {
    _promptText.value = text
  }

  fun updateConstraints(constraints: HardwareConstraints) {
    _constraints.value = constraints
  }

  fun clearGenerationState() {
    _generationState.value = GenerationState.Idle
  }

  fun clearActionError() {
    _actionError.value = null
  }

  fun generateAndSaveBlueprint() {
    val prompt = _promptText.value.trim()
    if (prompt.length < 4) {
      _generationState.value = GenerationState.Error("Describe your hardware project in at least a few words.")
      return
    }
    if (_generationState.value is GenerationState.Generating) return

    viewModelScope.launch {
      _generationState.value = GenerationState.Generating("Architecting MCU, BOM & pinouts...")
      try {
        val generated = aiGenerator.generateBlueprint(
          prompt = prompt,
          constraints = _constraints.value,
          onProgressCharCount = { chars ->
            val stage = when {
              chars < 800 -> "Synthesizing architecture & BOM..."
              chars < 2200 -> "Routing pin-to-pin wiring schematic..."
              chars < 3500 -> "Computing enclosure CAD dimensions..."
              else -> "Generating assembly guide & firmware..."
            }
            _generationState.value = GenerationState.Generating(stage, chars)
          },
        )
        _generationState.value = GenerationState.Generating("Saving blueprint to cloud studio...")
        val saveResult = repository.createBlueprint(currentUserId, generated)
        saveResult.fold(
          onSuccess = { newId ->
            _promptText.value = ""
            _generationState.value = GenerationState.Success(newId)
          },
          onFailure = { err ->
            Log.e(TAG, "Failed to save generated blueprint", err)
            _generationState.value = GenerationState.Error(
              err.localizedMessage ?: "Generated blueprint could not be saved to Firestore.",
            )
          },
        )
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Blueprint generation timed out", e)
        _generationState.value = GenerationState.Error("Blueprint synthesis timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Blueprint generation failed", e)
        _generationState.value = GenerationState.Error(
          e.localizedMessage ?: "Failed to generate hardware blueprint.",
        )
      }
    }
  }

  fun refineBlueprint(existing: HardwareBlueprint, refinementPrompt: String) {
    val trimmed = refinementPrompt.trim()
    if (trimmed.isEmpty() || existing.id.isBlank()) return
    if (_generationState.value is GenerationState.Generating) return

    viewModelScope.launch {
      _generationState.value = GenerationState.Generating("Refining hardware blueprint...")
      try {
        val refined = aiGenerator.refineBlueprint(
          existing = existing,
          refinementPrompt = trimmed,
          onProgressCharCount = { chars ->
            _generationState.value = GenerationState.Generating("Updating BOM, wiring & CAD...", chars)
          },
        )
        val result = repository.updateBlueprintContent(currentUserId, existing.id, refined)
        result.fold(
          onSuccess = {
            _generationState.value = GenerationState.Success(existing.id)
          },
          onFailure = { err ->
            Log.e(TAG, "Failed to save refined blueprint", err)
            _generationState.value = GenerationState.Error(
              err.localizedMessage ?: "Could not save refined blueprint.",
            )
          },
        )
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Blueprint refinement timed out", e)
        _generationState.value = GenerationState.Error("Refinement timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Blueprint refinement failed", e)
        _generationState.value = GenerationState.Error(
          e.localizedMessage ?: "Failed to refine blueprint.",
        )
      }
    }
  }

  fun toggleBomItemSourced(blueprint: HardwareBlueprint, itemId: String) {
    if (blueprint.id.isBlank()) return
    val updatedItems = blueprint.bomItems.map { item ->
      if (item.id == itemId) item.copy(sourced = !item.sourced) else item
    }
    viewModelScope.launch {
      val res = repository.updateBomItems(currentUserId, blueprint.id, updatedItems)
      if (res.isFailure) {
        _actionError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update BOM item."
      }
    }
  }

  fun toggleAssemblyStepCompleted(blueprint: HardwareBlueprint, stepNumber: Long) {
    if (blueprint.id.isBlank()) return
    val updatedSteps = blueprint.assemblySteps.map { step ->
      if (step.stepNumber == stepNumber) step.copy(completed = !step.completed) else step
    }
    viewModelScope.launch {
      val res = repository.updateAssemblySteps(currentUserId, blueprint.id, updatedSteps)
      if (res.isFailure) {
        _actionError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update step."
      }
    }
  }

  fun toggleStarred(blueprint: HardwareBlueprint) {
    if (blueprint.id.isBlank()) return
    viewModelScope.launch {
      val res = repository.updateStarred(currentUserId, blueprint.id, !blueprint.starred)
      if (res.isFailure) {
        _actionError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update favorite."
      }
    }
  }

  fun deleteBlueprint(blueprintId: String, onDeleted: () -> Unit = {}) {
    if (blueprintId.isBlank()) return
    viewModelScope.launch {
      val res = repository.deleteBlueprint(currentUserId, blueprintId)
      res.fold(
        onSuccess = { onDeleted() },
        onFailure = { err ->
          _actionError.value = err.localizedMessage ?: "Failed to delete blueprint."
        },
      )
    }
  }

  fun askAdvisor(blueprint: HardwareBlueprint, question: String) {
    val trimmed = question.trim()
    if (trimmed.isEmpty() || _advisorState.value.isStreaming) return

    val historyPairs = _advisorState.value.messages.map { it.role to it.text }
    val updatedMessages = _advisorState.value.messages + AdvisorMessage(role = "user", text = trimmed)
    _advisorState.value = AdvisorUiState(
      messages = updatedMessages,
      streamingReply = "",
      isStreaming = true,
      errorMessage = null,
    )

    viewModelScope.launch {
      var latest = ""
      try {
        aiGenerator.streamAdvisorReply(blueprint, historyPairs, trimmed).collect { accumulated ->
          latest = accumulated
          _advisorState.value = _advisorState.value.copy(streamingReply = accumulated)
        }
        _advisorState.value = _advisorState.value.copy(
          messages = updatedMessages + AdvisorMessage(role = "model", text = latest),
          streamingReply = "",
          isStreaming = false,
        )
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Advisor timed out", e)
        _advisorState.value = _advisorState.value.copy(
          isStreaming = false,
          streamingReply = "",
          errorMessage = "Advisor timed out. Please try again.",
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Advisor failed", e)
        _advisorState.value = _advisorState.value.copy(
          isStreaming = false,
          streamingReply = "",
          errorMessage = e.localizedMessage ?: "Advisor request failed.",
        )
      }
    }
  }

  fun clearAdvisorChat() {
    _advisorState.value = AdvisorUiState()
  }

  private companion object {
    const val TAG = "StudioViewModel"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
