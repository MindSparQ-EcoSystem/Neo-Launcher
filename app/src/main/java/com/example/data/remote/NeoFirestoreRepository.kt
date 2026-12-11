package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AiMemory
import com.example.data.model.AiMessage
import com.example.data.model.AutomationRule
import com.example.data.model.CountdownCategory
import com.example.data.model.CountdownEvent
import com.example.data.model.Habit
import com.example.data.model.HomeShortcut
import com.example.data.model.UserProfile
import com.example.data.model.WaterLog
import com.example.ui.theme.NeoThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NeoFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing cloud sync.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user operation.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- Real-time Observers ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.GET, path); throw error }
        )
    }

    fun observeCountdowns(userId: String): Flow<List<CountdownEvent>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/countdowns"
        emitAll(
            userDoc(uid).collection("countdowns")
                .orderBy("targetEpochMillis", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(CountdownEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.LIST, path); throw error }
        )
    }

    fun observeWaterLogs(userId: String): Flow<List<WaterLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/water_logs"
        emitAll(
            userDoc(uid).collection("water_logs")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { it.toObjects(WaterLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.LIST, path); throw error }
        )
    }

    fun observeHabits(userId: String): Flow<List<Habit>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/habits"
        emitAll(
            userDoc(uid).collection("habits")
                .snapshots()
                .map { it.toObjects(Habit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.LIST, path); throw error }
        )
    }

    fun observeAiMemories(userId: String): Flow<List<AiMemory>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/ai_memories"
        emitAll(
            userDoc(uid).collection("ai_memories")
                .snapshots()
                .map { it.toObjects(AiMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.LIST, path); throw error }
        )
    }

    fun observeAiMessages(userId: String): Flow<List<AiMessage>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/ai_messages"
        emitAll(
            userDoc(uid).collection("ai_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .snapshots()
                .map { it.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.LIST, path); throw error }
        )
    }

    fun observeHomeShortcuts(userId: String): Flow<List<HomeShortcut>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/home_shortcuts"
        emitAll(
            userDoc(uid).collection("home_shortcuts")
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(HomeShortcut::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.LIST, path); throw error }
        )
    }

    fun observeAutomations(userId: String): Flow<List<AutomationRule>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/automations"
        emitAll(
            userDoc(uid).collection("automations")
                .snapshots()
                .map { it.toObjects(AutomationRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorIfSignedIn(error, uid, OperationType.LIST, path); throw error }
        )
    }

    // --- Profile & Preferences Mutations ---

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val cleanName = displayName.trim().take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "themeMode" to NeoThemeMode.OBSIDIAN_DARK.name,
                    "dayStartHour" to 6L,
                    "nightStartHour" to 18L,
                    "clock24h" to false,
                    "showSeconds" to true,
                    "analogClock" to false,
                    "weatherCity" to "Kathmandu",
                    "weatherCelsius" to true,
                    "waterGoalMl" to 2000L,
                    "waterServingMl" to 250L,
                    "gridColumns" to 4L,
                    "showDock" to true,
                    "enabledCards" to UserProfile.DEFAULT_DASHBOARD_CARDS,
                    "onboardingComplete" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(userId: String, fields: Map<String, Any>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val mutable = fields.toMutableMap()
            mutable["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).update(mutable).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Countdowns ---

    suspend fun addCountdown(
        userId: String,
        title: String,
        category: CountdownCategory,
        targetEpochMillis: Long,
        allDay: Boolean,
        repeatYearly: Boolean
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Title cannot be empty."))
        var path = "users/$userId/countdowns"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("countdowns").document()
            path = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "category" to category.name,
                "targetEpochMillis" to targetEpochMillis.coerceAtLeast(0L),
                "allDay" to allDay,
                "repeatYearly" to repeatYearly,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCountdown(userId: String, countdownId: String): Result<Unit> {
        val path = "users/$userId/countdowns/$countdownId"
        return try {
            val uid = requireUserId(userId)
            require(countdownId.isNotBlank())
            userDoc(uid).collection("countdowns").document(countdownId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Water Intake ---

    suspend fun logWaterIntake(
        userId: String,
        deltaMl: Long,
        deltaGlasses: Long,
        goalMl: Long,
        dateKey: String = todayDateKey()
    ): Result<Unit> {
        val path = "users/$userId/water_logs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("water_logs").document(dateKey)
            val snap = ref.get().await()
            val safeGoal = goalMl.coerceIn(250L, 10000L)
            if (snap.exists()) {
                val curMl = snap.getLong("consumedMl") ?: 0L
                val curGlasses = snap.getLong("glassesCount") ?: 0L
                val nextMl = (curMl + deltaMl).coerceIn(0L, 15000L)
                val nextGlasses = (curGlasses + deltaGlasses).coerceIn(0L, 60L)
                ref.update(
                    mapOf(
                        "consumedMl" to nextMl,
                        "goalMl" to safeGoal,
                        "glassesCount" to nextGlasses,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val initMl = deltaMl.coerceIn(0L, 15000L)
                val initGlasses = deltaGlasses.coerceIn(0L, 60L)
                ref.set(
                    mapOf(
                        "dateKey" to dateKey,
                        "consumedMl" to initMl,
                        "goalMl" to safeGoal,
                        "glassesCount" to initGlasses,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Habits ---

    suspend fun addHabit(userId: String, title: String, iconName: String = "bolt", targetDays: Long = 7L): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Habit title required."))
        var path = "users/$userId/habits"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("habits").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to cleanTitle,
                    "iconName" to iconName.take(40).ifBlank { "bolt" },
                    "streakCount" to 0L,
                    "lastCompletedDate" to "",
                    "targetDaysPerWeek" to targetDays.coerceIn(1L, 7L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleHabitToday(userId: String, habit: Habit): Result<Unit> {
        val path = "users/$userId/habits/${habit.id}"
        return try {
            val uid = requireUserId(userId)
            require(habit.id.isNotBlank())
            val today = todayDateKey()
            val alreadyDone = habit.lastCompletedDate == today
            val nextStreak = if (alreadyDone) (habit.streakCount - 1L).coerceAtLeast(0L) else (habit.streakCount + 1L).coerceAtMost(3650L)
            val nextDate = if (alreadyDone) "" else today
            userDoc(uid).collection("habits").document(habit.id).update(
                mapOf(
                    "streakCount" to nextStreak,
                    "lastCompletedDate" to nextDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(userId: String, habitId: String): Result<Unit> {
        val path = "users/$userId/habits/$habitId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("habits").document(habitId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI Memory & Chat History ---

    suspend fun addAiMemory(userId: String, key: String, value: String, source: String = "USER_CONFIRMED"): Result<Unit> {
        val cleanKey = key.trim().take(60)
        val cleanValue = value.trim().take(300)
        if (cleanKey.isBlank() || cleanValue.isBlank()) {
            return Result.failure(IllegalArgumentException("Memory key and value required."))
        }
        val safeSource = if (source == "MANUAL") "MANUAL" else "USER_CONFIRMED"
        var path = "users/$userId/ai_memories"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("ai_memories").document()
            path = ref.path
            ref.set(
                mapOf(
                    "key" to cleanKey,
                    "value" to cleanValue,
                    "source" to safeSource,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAiMemory(userId: String, memoryId: String): Result<Unit> {
        val path = "users/$userId/ai_memories/$memoryId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("ai_memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun appendAiMessage(
        userId: String,
        role: String,
        content: String,
        modelTag: String = "",
        toolSummary: String = ""
    ): Result<Unit> {
        val cleanContent = content.trim().take(8000)
        if (cleanContent.isBlank()) return Result.success(Unit)
        val safeRole = if (role in listOf("USER", "MODEL", "TOOL")) role else "MODEL"
        var path = "users/$userId/ai_messages"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("ai_messages").document()
            path = ref.path
            val payload = mapOf(
                "role" to safeRole,
                "content" to cleanContent,
                "modelTag" to modelTag.take(60),
                "toolSummary" to toolSummary.take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAiMessages(userId: String): Result<Unit> {
        val path = "users/$userId/ai_messages"
        return try {
            val uid = requireUserId(userId)
            val docs = userDoc(uid).collection("ai_messages").get().await().documents
            val batch = db.batch()
            docs.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Home Screen Shortcuts & Folders ---

    suspend fun addHomeShortcut(
        userId: String,
        label: String,
        packageName: String,
        itemType: String = "APP",
        folderApps: List<String> = emptyList(),
        inDock: Boolean = false,
        sortOrder: Long = 0L
    ): Result<Unit> {
        val cleanLabel = label.trim().take(60)
        if (cleanLabel.isBlank()) return Result.failure(IllegalArgumentException("Label required."))
        var path = "users/$userId/home_shortcuts"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("home_shortcuts").document()
            path = ref.path
            val payload = mapOf(
                "label" to cleanLabel,
                "packageName" to packageName.take(160),
                "itemType" to if (itemType == "FOLDER") "FOLDER" else "APP",
                "folderApps" to folderApps.take(20),
                "inDock" to inDock,
                "sortOrder" to sortOrder.coerceIn(0L, 200L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHomeShortcut(userId: String, shortcutId: String): Result<Unit> {
        val path = "users/$userId/home_shortcuts/$shortcutId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("home_shortcuts").document(shortcutId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Automations ---

    suspend fun addAutomationRule(
        userId: String,
        name: String,
        triggerType: String,
        triggerValue: String,
        actionType: String,
        actionValue: String
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Rule name required."))
        val safeTrigger = if (triggerType in listOf("TIME_SCHEDULE", "BATTERY_LOW", "SUNRISE_SUNSET", "MANUAL_ROUTINE")) {
            triggerType
        } else "TIME_SCHEDULE"
        val safeAction = if (actionType in listOf("SET_THEME", "WATER_REMINDER", "OPEN_APP", "FOCUS_MODE")) {
            actionType
        } else "SET_THEME"
        var path = "users/$userId/automations"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("automations").document()
            path = ref.path
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "triggerType" to safeTrigger,
                    "triggerValue" to triggerValue.trim().take(60).ifBlank { "18:00" },
                    "actionType" to safeAction,
                    "actionValue" to actionValue.trim().take(120).ifBlank { "OBSIDIAN_DARK" },
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAutomationRule(userId: String, ruleId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId/automations/$ruleId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("automations").document(ruleId).update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAutomationRule(userId: String, ruleId: String): Result<Unit> {
        val path = "users/$userId/automations/$ruleId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("automations").document(ruleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logFlowErrorIfSignedIn(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
