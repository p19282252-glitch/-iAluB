package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AssemblyStep
import com.example.data.model.BomItem
import com.example.data.model.HardwareBlueprint
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BlueprintRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id),
    ),
  )

  private fun requireMatchingUser(userId: String): String {
    val uid = auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing blueprints.")
    check(uid == userId && uid.isNotBlank()) {
      "Signed-in user changed; refusing cross-user Firestore operation."
    }
    return uid
  }

  fun observeBlueprints(userId: String): Flow<List<HardwareBlueprint>> {
    val path = "users/$userId/blueprints"
    return db.collection("users")
      .document(userId)
      .collection("blueprints")
      .snapshots()
      .map { snapshot ->
        snapshot.toObjects(
          HardwareBlueprint::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
          handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
      }
  }

  fun observeBlueprint(userId: String, blueprintId: String): Flow<HardwareBlueprint?> {
    val path = "users/$userId/blueprints/$blueprintId"
    return db.collection("users")
      .document(userId)
      .collection("blueprints")
      .document(blueprintId)
      .snapshots()
      .map { snapshot ->
        if (snapshot.exists()) {
          snapshot.toObject(
            HardwareBlueprint::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        } else {
          null
        }
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
          handleFirestoreError(exceptionToLog, OperationType.GET, path)
        }
        throw error
      }
  }

  suspend fun createBlueprint(userId: String, blueprint: HardwareBlueprint): Result<String> {
    var docPath = "users/$userId/blueprints"
    return try {
      val uid = requireMatchingUser(userId)
      val docRef = db.collection("users").document(uid).collection("blueprints").document()
      docPath = docRef.path
      docRef.set(blueprint.toCreateMap(uid)).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateBomItems(
    userId: String,
    blueprintId: String,
    items: List<BomItem>,
  ): Result<Unit> {
    val docPath = "users/$userId/blueprints/$blueprintId"
    return try {
      val uid = requireMatchingUser(userId)
      require(blueprintId.isNotBlank()) { "Blueprint ID must not be blank" }
      db.collection("users")
        .document(uid)
        .collection("blueprints")
        .document(blueprintId)
        .update(
          mapOf(
            "bomItems" to items.take(40).map { it.toMap() },
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateAssemblySteps(
    userId: String,
    blueprintId: String,
    steps: List<AssemblyStep>,
  ): Result<Unit> {
    val docPath = "users/$userId/blueprints/$blueprintId"
    return try {
      val uid = requireMatchingUser(userId)
      require(blueprintId.isNotBlank()) { "Blueprint ID must not be blank" }
      db.collection("users")
        .document(uid)
        .collection("blueprints")
        .document(blueprintId)
        .update(
          mapOf(
            "assemblySteps" to steps.take(30).map { it.toMap() },
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateStarred(
    userId: String,
    blueprintId: String,
    starred: Boolean,
  ): Result<Unit> {
    val docPath = "users/$userId/blueprints/$blueprintId"
    return try {
      val uid = requireMatchingUser(userId)
      require(blueprintId.isNotBlank()) { "Blueprint ID must not be blank" }
      db.collection("users")
        .document(uid)
        .collection("blueprints")
        .document(blueprintId)
        .update(
          mapOf(
            "starred" to starred,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateBlueprintContent(
    userId: String,
    blueprintId: String,
    updated: HardwareBlueprint,
  ): Result<Unit> {
    val docPath = "users/$userId/blueprints/$blueprintId"
    return try {
      val uid = requireMatchingUser(userId)
      require(blueprintId.isNotBlank()) { "Blueprint ID must not be blank" }
      db.collection("users")
        .document(uid)
        .collection("blueprints")
        .document(blueprintId)
        .update(updated.toRefinementUpdateMap())
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteBlueprint(userId: String, blueprintId: String): Result<Unit> {
    val docPath = "users/$userId/blueprints/$blueprintId"
    return try {
      val uid = requireMatchingUser(userId)
      require(blueprintId.isNotBlank()) { "Blueprint ID must not be blank" }
      db.collection("users")
        .document(uid)
        .collection("blueprints")
        .document(blueprintId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
