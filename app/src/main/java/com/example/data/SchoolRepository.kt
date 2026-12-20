package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class SchoolRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun workspaceRef(workspaceId: String) =
        db.collection("workspaces").document(workspaceId)

    private fun subCol(workspaceId: String, name: String) =
        workspaceRef(workspaceId).collection(name)

    private fun <T> observeSubCollection(
        workspaceId: String,
        colName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        if (workspaceId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "workspaces/$workspaceId/$colName"
        emitAll(
            subCol(workspaceId, colName)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // ---- Bootstrap user profile & workspace ----

    suspend fun ensureUserAndWorkspace(): Result<Pair<UserProfile, Workspace>> {
        var docPath = "users"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Belum login.")
            val uid = user.uid
            val email = user.email.orEmpty()
            val isBootstrapAdmin = user.isEmailVerified &&
                email.equals(DefaultSchoolConfig.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)

            docPath = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()

            var profile = if (userSnap.exists()) {
                userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            val defaultWsId = "ws_$uid".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)

            if (profile == null) {
                val role = if (isBootstrapAdmin) UserRole.ADMIN_UTAMA.name else UserRole.USER.name
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email.ifBlank { null },
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@").ifBlank { "Admin Sekolah" }),
                    "photoUrl" to user.photoUrl?.toString()?.takeIf { it.isNotBlank() },
                    "systemRole" to role,
                    "activeWorkspaceId" to defaultWsId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
                profile = userRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, email = email, displayName = "Admin Sekolah", systemRole = role, activeWorkspaceId = defaultWsId)
            }

            val wsId = profile.activeWorkspaceId.ifBlank { defaultWsId }
            docPath = "workspaces/$wsId"
            val wsRef = workspaceRef(wsId)
            val wsSnap = wsRef.get().await()
            val workspace = if (wsSnap.exists()) {
                wsSnap.toObject(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)!!
            } else {
                val wsPayload = mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "schoolSmpName" to DefaultSchoolConfig.SCHOOL_SMP_NAME,
                    "schoolSmaName" to DefaultSchoolConfig.SCHOOL_SMA_NAME,
                    "foundationName" to DefaultSchoolConfig.FOUNDATION_NAME,
                    "schoolAddress" to DefaultSchoolConfig.SCHOOL_ADDRESS,
                    "academicYear" to DefaultSchoolConfig.ACADEMIC_YEAR,
                    "activeSemester" to Semester.GANJIL.name,
                    "effectiveDays" to DefaultSchoolConfig.EFFECTIVE_DAYS,
                    "maxTeacherHoursPerDay" to 8L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                wsRef.set(wsPayload).await()

                // Seed owner as ADMIN_UTAMA workspace member
                val memberRef = subCol(wsId, "members").document(uid)
                val memberPayload = mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "memberUid" to uid,
                    "displayName" to profile.displayName,
                    "email" to email.ifBlank { null },
                    "role" to UserRole.ADMIN_UTAMA.name,
                    "schoolUnit" to "ALL",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                memberRef.set(memberPayload).await()

                // Seed standard structural KBM bell slots (no fake teachers/schedules)
                seedDefaultTimeSlotsInternal(wsId, uid, listOf(uid))

                // Write initial audit log
                appendAuditLogInternal(
                    wsId, uid, listOf(uid),
                    action = "INIT",
                    entityType = "Workspace",
                    entityId = wsId,
                    summary = "Inisialisasi ruang kerja ${DefaultSchoolConfig.SCHOOL_SMP_NAME} & ${DefaultSchoolConfig.SCHOOL_SMA_NAME} T.A. ${DefaultSchoolConfig.ACADEMIC_YEAR}",
                    actorName = profile.displayName,
                    actorRole = UserRole.ADMIN_UTAMA.name
                )

                wsRef.get().await()
                    .toObject(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: Workspace(id = wsId, ownerId = uid, memberUids = listOf(uid))
            }

            Result.success(profile to workspace)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultTimeSlotsInternal(
        workspaceId: String,
        ownerId: String,
        memberUids: List<String>
    ) {
        val batch = db.batch()
        DefaultSchoolConfig.DEFAULT_DAILY_SLOTS.forEachIndexed { idx, tpl ->
            val ref = subCol(workspaceId, "timeSlots").document("slot_all_$idx")
            val payload = mapOf(
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "periodNumber" to tpl.periodNumber.toLong(),
                "label" to tpl.label,
                "dayOfWeek" to "ALL",
                "startTime" to tpl.startTime,
                "endTime" to tpl.endTime,
                "slotType" to tpl.slotType.name,
                "unit" to SchoolUnit.BOTH.name,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(ref, payload)
        }
        batch.commit().await()
    }

    // ---- Observations ----

    fun observeWorkspace(workspaceId: String): Flow<Workspace?> = flow {
        val uid = requireUserId()
        emitAll(
            workspaceRef(workspaceId).snapshots()
                .map { it.toObject(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, "workspaces/$workspaceId")
                    }
                    throw error
                }
        )
    }

    fun observeMembers(workspaceId: String) = observeSubCollection(workspaceId, "members", WorkspaceMember::class.java)
    fun observeTeachers(workspaceId: String) = observeSubCollection(workspaceId, "teachers", Teacher::class.java)
    fun observeClasses(workspaceId: String) = observeSubCollection(workspaceId, "schoolClasses", SchoolClass::class.java)
    fun observeSubjects(workspaceId: String) = observeSubCollection(workspaceId, "subjects", Subject::class.java)
    fun observeRooms(workspaceId: String) = observeSubCollection(workspaceId, "rooms", Room::class.java)
    fun observeTimeSlots(workspaceId: String) = observeSubCollection(workspaceId, "timeSlots", TimeSlot::class.java)
    fun observeAllocations(workspaceId: String) = observeSubCollection(workspaceId, "allocations", TeachingAllocation::class.java)
    fun observeSchedules(workspaceId: String) = observeSubCollection(workspaceId, "schedules", ScheduleEntry::class.java)
    fun observeVersions(workspaceId: String) = observeSubCollection(workspaceId, "scheduleVersions", ScheduleVersion::class.java)
    fun observeAuditLogs(workspaceId: String) = observeSubCollection(workspaceId, "auditLogs", AuditLog::class.java)

    // ---- Workspace settings ----

    suspend fun updateWorkspace(ws: Workspace, actorName: String, actorRole: String): Result<Unit> {
        val path = "workspaces/${ws.id}"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "memberUids" to ws.memberUids.ifEmpty { listOf(uid) },
                "schoolSmpName" to ws.schoolSmpName.trim().take(150),
                "schoolSmaName" to ws.schoolSmaName.trim().take(150),
                "foundationName" to ws.foundationName.trim().take(160).ifBlank { null },
                "schoolAddress" to ws.schoolAddress.trim().take(300).ifBlank { null },
                "academicYear" to ws.academicYear.trim().take(20),
                "activeSemester" to ws.activeSemester,
                "effectiveDays" to ws.effectiveDays.ifEmpty { DefaultSchoolConfig.EFFECTIVE_DAYS },
                "maxTeacherHoursPerDay" to ws.maxTeacherHoursPerDay.coerceIn(1L, 14L),
                "principalSmpName" to ws.principalSmpName.trim().take(120).ifBlank { null },
                "principalSmaName" to ws.principalSmaName.trim().take(120).ifBlank { null },
                "curriculumCoordinator" to ws.curriculumCoordinator.trim().take(120).ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            workspaceRef(ws.id).update(payload).await()
            appendAuditLogInternal(
                ws.id, ws.ownerId.ifBlank { uid }, ws.memberUids.ifEmpty { listOf(uid) },
                "UPDATE", "Workspace", ws.id,
                "Memperbarui pengaturan sekolah (${ws.academicYear} / ${Semester.fromRaw(ws.activeSemester).label})",
                actorName, actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Audit helper ----

    private suspend fun appendAuditLogInternal(
        workspaceId: String,
        ownerId: String,
        memberUids: List<String>,
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        actorName: String,
        actorRole: String
    ) {
        val ref = subCol(workspaceId, "auditLogs").document()
        val payload = mapOf(
            "ownerId" to ownerId,
            "memberUids" to memberUids,
            "action" to action.take(60),
            "entityType" to entityType.take(60),
            "entityId" to entityId.take(128).ifBlank { null },
            "summary" to summary.take(400),
            "actorName" to actorName.ifBlank { "Admin" }.take(120),
            "actorRole" to actorRole.ifBlank { UserRole.ADMIN_UTAMA.name }.take(40),
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
    }

    // ---- Generic Master CRUD helpers ----

    suspend fun saveTeacher(ws: Workspace, item: Teacher, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "teachers")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = item.memberUids.ifEmpty { ws.memberUids.ifEmpty { listOf(uid) } }
        return try {
            if (item.id.isBlank()) {
                val payload = mapOf(
                    "ownerId" to owner,
                    "memberUids" to members,
                    "nip" to item.nip.trim().take(50).ifBlank { null },
                    "name" to item.name.trim().take(150),
                    "code" to item.code.trim().uppercase().take(30),
                    "photoUrl" to item.photoUrl.trim().take(500).ifBlank { null },
                    "unit" to item.unit,
                    "subjectIds" to item.subjectIds.take(30),
                    "maxHoursPerWeek" to item.maxHoursPerWeek.coerceIn(0L, 60L),
                    "maxHoursPerDay" to item.maxHoursPerDay.coerceIn(1L, 14L),
                    "unavailableSlots" to item.unavailableSlots.take(80),
                    "active" to item.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val payload = mapOf(
                    "memberUids" to members,
                    "nip" to item.nip.trim().take(50).ifBlank { null },
                    "name" to item.name.trim().take(150),
                    "code" to item.code.trim().uppercase().take(30),
                    "photoUrl" to item.photoUrl.trim().take(500).ifBlank { null },
                    "unit" to item.unit,
                    "subjectIds" to item.subjectIds.take(30),
                    "maxHoursPerWeek" to item.maxHoursPerWeek.coerceIn(0L, 60L),
                    "maxHoursPerDay" to item.maxHoursPerDay.coerceIn(1L, 14L),
                    "unavailableSlots" to item.unavailableSlots.take(80),
                    "active" to item.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(payload).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "Teacher", ref.id,
                "${if (item.id.isBlank()) "Menambah" else "Mengubah"} guru ${item.name} (${item.code})",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (item.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveClass(ws: Workspace, item: SchoolClass, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "schoolClasses")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = item.memberUids.ifEmpty { ws.memberUids.ifEmpty { listOf(uid) } }
        return try {
            val base = mutableMapOf<String, Any?>(
                "memberUids" to members,
                "name" to item.name.trim().take(60),
                "grade" to item.grade.trim().take(20),
                "unit" to item.unit,
                "studentCount" to item.studentCount.coerceIn(0L, 100L),
                "homeroomTeacherId" to item.homeroomTeacherId.take(128).ifBlank { null },
                "defaultRoomId" to item.defaultRoomId.take(128).ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (item.id.isBlank()) {
                base["ownerId"] = owner
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
            } else {
                ref.update(base.filterValues { it != null }).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "SchoolClass", ref.id,
                "${if (item.id.isBlank()) "Menambah" else "Mengubah"} kelas ${item.name} (${item.unit})",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveSubject(ws: Workspace, item: Subject, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "subjects")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = item.memberUids.ifEmpty { ws.memberUids.ifEmpty { listOf(uid) } }
        return try {
            val base = mutableMapOf<String, Any?>(
                "memberUids" to members,
                "name" to item.name.trim().take(120),
                "code" to item.code.trim().uppercase().take(30),
                "unit" to item.unit,
                "grade" to item.grade.trim().take(40).ifBlank { null },
                "weeklyHours" to item.weeklyHours.coerceIn(1L, 20L),
                "colorHex" to item.colorHex.take(12).ifBlank { "#243F73" },
                "heavy" to item.heavy,
                "requiresSpecialRoom" to item.requiresSpecialRoom,
                "specialRoomType" to item.specialRoomType.take(40).ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (item.id.isBlank()) {
                base["ownerId"] = owner
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
            } else {
                ref.update(base.filterValues { it != null }).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "Subject", ref.id,
                "${if (item.id.isBlank()) "Menambah" else "Mengubah"} mapel ${item.name} (${item.code})",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveRoom(ws: Workspace, item: Room, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "rooms")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = item.memberUids.ifEmpty { ws.memberUids.ifEmpty { listOf(uid) } }
        return try {
            val base = mutableMapOf<String, Any?>(
                "memberUids" to members,
                "name" to item.name.trim().take(80),
                "capacity" to item.capacity.coerceIn(1L, 500L),
                "roomType" to item.roomType,
                "unit" to item.unit,
                "available" to item.available,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (item.id.isBlank()) {
                base["ownerId"] = owner
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
            } else {
                ref.update(base.filterValues { it != null }).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "Room", ref.id,
                "${if (item.id.isBlank()) "Menambah" else "Mengubah"} ruangan ${item.name}",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveTimeSlot(ws: Workspace, item: TimeSlot, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "timeSlots")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = item.memberUids.ifEmpty { ws.memberUids.ifEmpty { listOf(uid) } }
        return try {
            val base = mutableMapOf<String, Any?>(
                "memberUids" to members,
                "periodNumber" to item.periodNumber.coerceIn(0L, 20L),
                "label" to item.label.trim().take(80),
                "dayOfWeek" to item.dayOfWeek.trim().take(20),
                "startTime" to item.startTime.trim().take(10),
                "endTime" to item.endTime.trim().take(10),
                "slotType" to item.slotType,
                "unit" to item.unit,
                "active" to item.active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (item.id.isBlank()) {
                base["ownerId"] = owner
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
            } else {
                ref.update(base.filterValues { it != null }).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "TimeSlot", ref.id,
                "${if (item.id.isBlank()) "Menambah" else "Mengubah"} jam KBM ${item.label} (${item.startTime}-${item.endTime})",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveAllocation(ws: Workspace, item: TeachingAllocation, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "allocations")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = item.memberUids.ifEmpty { ws.memberUids.ifEmpty { listOf(uid) } }
        return try {
            val base = mutableMapOf<String, Any?>(
                "memberUids" to members,
                "teacherId" to item.teacherId,
                "classId" to item.classId,
                "subjectId" to item.subjectId,
                "roomId" to item.roomId.ifBlank { null },
                "weeklyHours" to item.weeklyHours.coerceIn(1L, 20L),
                "maxPerDay" to item.maxPerDay.coerceIn(1L, 10L),
                "unit" to item.unit,
                "preferredDays" to item.preferredDays.take(7),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (item.id.isBlank()) {
                base["ownerId"] = owner
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
            } else {
                ref.update(base.filterValues { it != null }).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "TeachingAllocation", ref.id,
                "${if (item.id.isBlank()) "Menambah" else "Mengubah"} alokasi ${item.weeklyHours} JP/minggu",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveScheduleEntry(ws: Workspace, item: ScheduleEntry, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "schedules")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = item.memberUids.ifEmpty { ws.memberUids.ifEmpty { listOf(uid) } }
        return try {
            val base = mutableMapOf<String, Any?>(
                "memberUids" to members,
                "academicYear" to item.academicYear.ifBlank { ws.academicYear },
                "semester" to item.semester.ifBlank { ws.activeSemester },
                "unit" to item.unit,
                "dayOfWeek" to item.dayOfWeek,
                "periodNumber" to item.periodNumber.coerceIn(0L, 20L),
                "durationPeriods" to item.durationPeriods.coerceIn(1L, 6L),
                "classId" to item.classId,
                "subjectId" to item.subjectId,
                "teacherId" to item.teacherId,
                "roomId" to item.roomId.ifBlank { null },
                "locked" to item.locked,
                "status" to item.status,
                "notes" to item.notes.take(300).ifBlank { null },
                "versionLabel" to item.versionLabel.take(80).ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (item.id.isBlank()) {
                base["ownerId"] = owner
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
            } else {
                ref.update(base.filterValues { it != null }).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "ScheduleEntry", ref.id,
                "Jadwal ${item.dayOfWeek} Jam ${item.periodNumber} (${item.unit})",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveMember(ws: Workspace, item: WorkspaceMember, actorName: String, actorRole: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val col = subCol(ws.id, "members")
        val ref = if (item.id.isBlank()) col.document(item.memberUid.ifBlank { col.document().id }) else col.document(item.id)
        val owner = item.ownerId.ifBlank { ws.ownerId.ifBlank { uid } }
        val members = (item.memberUids + ws.memberUids + listOf(uid)).distinct().take(50)
        return try {
            val base = mutableMapOf<String, Any?>(
                "memberUids" to members,
                "displayName" to item.displayName.trim().take(120),
                "email" to item.email.trim().take(160).ifBlank { null },
                "role" to item.role,
                "schoolUnit" to item.schoolUnit,
                "linkedTeacherId" to item.linkedTeacherId.take(128).ifBlank { null },
                "active" to item.active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (item.id.isBlank()) {
                base["ownerId"] = owner
                base["memberUid"] = item.memberUid.ifBlank { ref.id }.take(128)
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base.filterValues { it != null }).await()
            } else {
                ref.update(base.filterValues { it != null }).await()
            }
            appendAuditLogInternal(
                ws.id, owner, members,
                if (item.id.isBlank()) "CREATE" else "UPDATE",
                "WorkspaceMember", ref.id,
                "Hak akses ${item.displayName} → ${UserRole.fromRaw(item.role).label}",
                actorName, actorRole
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(
        ws: Workspace,
        collectionName: String,
        docId: String,
        label: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val path = "workspaces/${ws.id}/$collectionName/$docId"
        return try {
            subCol(ws.id, collectionName).document(docId).delete().await()
            appendAuditLogInternal(
                ws.id, ws.ownerId.ifBlank { uid }, ws.memberUids.ifEmpty { listOf(uid) },
                "DELETE", collectionName, docId,
                "Menghapus $label",
                actorName, actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun replaceSchedulesBatch(
        ws: Workspace,
        existingToDelete: List<ScheduleEntry>,
        newEntries: List<ScheduleEntry>,
        versionLabel: String,
        qualityScore: Int,
        totalUnplaced: Int,
        conflictCount: Int,
        actorName: String,
        actorRole: String,
        notes: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val owner = ws.ownerId.ifBlank { uid }
        val members = ws.memberUids.ifEmpty { listOf(uid) }
        return try {
            val col = subCol(ws.id, "schedules")
            // Commit in chunks of 400 to stay safely within Firestore 500-op batch limit
            val ops = mutableListOf<suspend () -> Unit>()
            val deleteChunks = existingToDelete.filter { it.id.isNotBlank() }.chunked(400)
            for (chunk in deleteChunks) {
                val batch = db.batch()
                chunk.forEach { batch.delete(col.document(it.id)) }
                batch.commit().await()
            }
            val addChunks = newEntries.chunked(400)
            for (chunk in addChunks) {
                val batch = db.batch()
                chunk.forEach { entry ->
                    val ref = if (entry.id.isNotBlank()) col.document(entry.id) else col.document()
                    val payload = mapOf(
                        "ownerId" to owner,
                        "memberUids" to members,
                        "academicYear" to ws.academicYear,
                        "semester" to ws.activeSemester,
                        "unit" to entry.unit,
                        "dayOfWeek" to entry.dayOfWeek,
                        "periodNumber" to entry.periodNumber.coerceIn(0L, 20L),
                        "durationPeriods" to entry.durationPeriods.coerceIn(1L, 6L),
                        "classId" to entry.classId,
                        "subjectId" to entry.subjectId,
                        "teacherId" to entry.teacherId,
                        "roomId" to entry.roomId.ifBlank { null },
                        "locked" to entry.locked,
                        "status" to entry.status,
                        "notes" to entry.notes.take(300).ifBlank { null },
                        "versionLabel" to versionLabel.take(80).ifBlank { null },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                }
                batch.commit().await()
            }
            // Record version snapshot
            val vRef = subCol(ws.id, "scheduleVersions").document()
            val vPayload = mapOf(
                "ownerId" to owner,
                "memberUids" to members,
                "label" to versionLabel.take(100),
                "academicYear" to ws.academicYear,
                "semester" to ws.activeSemester,
                "unit" to SchoolUnit.BOTH.name,
                "qualityScore" to qualityScore.toLong().coerceIn(0L, 100L),
                "totalPlaced" to newEntries.size.toLong(),
                "totalUnplaced" to totalUnplaced.toLong().coerceAtLeast(0L),
                "conflictCount" to conflictCount.toLong().coerceAtLeast(0L),
                "notes" to notes.take(400).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            vRef.set(vPayload).await()

            appendAuditLogInternal(
                ws.id, owner, members,
                "GENERATE", "Schedule", vRef.id,
                "Menyimpan versi jadwal '$versionLabel' (${newEntries.size} slot, skor $qualityScore/100)",
                actorName, actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "workspaces/${ws.id}/schedules")
            Result.failure(e)
        }
    }

    suspend fun resetTimeSlotsToDefault(ws: Workspace, existing: List<TimeSlot>, actorName: String, actorRole: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val owner = ws.ownerId.ifBlank { uid }
        val members = ws.memberUids.ifEmpty { listOf(uid) }
        return try {
            val col = subCol(ws.id, "timeSlots")
            val delChunks = existing.filter { it.id.isNotBlank() }.chunked(400)
            for (chunk in delChunks) {
                val batch = db.batch()
                chunk.forEach { batch.delete(col.document(it.id)) }
                batch.commit().await()
            }
            seedDefaultTimeSlotsInternal(ws.id, owner, members)
            appendAuditLogInternal(
                ws.id, owner, members,
                "RESET", "TimeSlot", ws.id,
                "Mengembalikan pengaturan jam KBM ke pola default sekolah",
                actorName, actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "workspaces/${ws.id}/timeSlots")
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        ws: Workspace,
        teachers: List<Teacher>,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        rooms: List<Room>,
        timeSlots: List<TimeSlot>,
        allocations: List<TeachingAllocation>,
        schedules: List<ScheduleEntry>
    ): String {
        val root = JSONObject()
        root.put("app", "School Schedule Pro")
        root.put("schoolSmp", ws.schoolSmpName)
        root.put("schoolSma", ws.schoolSmaName)
        root.put("academicYear", ws.academicYear)
        root.put("semester", ws.activeSemester)
        root.put("exportedAtMillis", System.currentTimeMillis())

        root.put("teachers", JSONArray().apply {
            teachers.forEach { t ->
                put(JSONObject().apply {
                    put("name", t.name); put("code", t.code); put("nip", t.nip)
                    put("unit", t.unit); put("maxHoursPerWeek", t.maxHoursPerWeek)
                    put("maxHoursPerDay", t.maxHoursPerDay); put("active", t.active)
                })
            }
        })
        root.put("classes", JSONArray().apply {
            classes.forEach { c ->
                put(JSONObject().apply {
                    put("name", c.name); put("grade", c.grade); put("unit", c.unit)
                    put("studentCount", c.studentCount)
                })
            }
        })
        root.put("subjects", JSONArray().apply {
            subjects.forEach { s ->
                put(JSONObject().apply {
                    put("name", s.name); put("code", s.code); put("unit", s.unit)
                    put("grade", s.grade); put("weeklyHours", s.weeklyHours)
                    put("colorHex", s.colorHex); put("heavy", s.heavy)
                })
            }
        })
        root.put("rooms", JSONArray().apply {
            rooms.forEach { r ->
                put(JSONObject().apply {
                    put("name", r.name); put("capacity", r.capacity)
                    put("roomType", r.roomType); put("unit", r.unit); put("available", r.available)
                })
            }
        })
        root.put("timeSlots", JSONArray().apply {
            timeSlots.forEach { ts ->
                put(JSONObject().apply {
                    put("periodNumber", ts.periodNumber); put("label", ts.label)
                    put("dayOfWeek", ts.dayOfWeek); put("startTime", ts.startTime)
                    put("endTime", ts.endTime); put("slotType", ts.slotType)
                })
            }
        })
        root.put("allocationsCount", allocations.size)
        root.put("schedulesCount", schedules.size)
        return root.toString(2)
    }

    suspend fun commitExcelImportBatch(
        ws: Workspace,
        newTeachers: List<Teacher>,
        newClasses: List<SchoolClass>,
        newSubjects: List<Subject>,
        newRooms: List<Room>,
        newAllocations: List<TeachingAllocation>,
        newSchedules: List<ScheduleEntry>,
        actorName: String,
        actorRole: String,
        sourceFileName: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val owner = ws.ownerId.ifBlank { uid }
        val members = ws.memberUids.ifEmpty { listOf(uid) }
        return try {
            // Map temp local keys to Firestore IDs
            val teacherIdMap = mutableMapOf<String, String>()
            val classIdMap = mutableMapOf<String, String>()
            val subjectIdMap = mutableMapOf<String, String>()
            val roomIdMap = mutableMapOf<String, String>()

            suspend fun writeBatchMaps(colName: String, pairs: List<Pair<String, Map<String, Any>>>) {
                pairs.chunked(380).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (docId, map) ->
                        batch.set(subCol(ws.id, colName).document(docId), map)
                    }
                    batch.commit().await()
                }
            }

            val teacherPairs = newTeachers.map { t ->
                val docId = subCol(ws.id, "teachers").document().id
                teacherIdMap[t.id] = docId
                teacherIdMap[t.code.uppercase()] = docId
                docId to mapOf(
                    "ownerId" to owner, "memberUids" to members,
                    "nip" to t.nip.ifBlank { null }, "name" to t.name.take(150),
                    "code" to t.code.uppercase().take(30), "unit" to t.unit,
                    "subjectIds" to t.subjectIds.take(30),
                    "maxHoursPerWeek" to t.maxHoursPerWeek.coerceIn(0L, 60L),
                    "maxHoursPerDay" to t.maxHoursPerDay.coerceIn(1L, 14L),
                    "unavailableSlots" to emptyList<String>(), "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
            }
            writeBatchMaps("teachers", teacherPairs)

            val classPairs = newClasses.map { c ->
                val docId = subCol(ws.id, "schoolClasses").document().id
                classIdMap[c.id] = docId
                docId to mapOf(
                    "ownerId" to owner, "memberUids" to members,
                    "name" to c.name.take(60), "grade" to c.grade.take(20),
                    "unit" to c.unit, "studentCount" to c.studentCount.coerceIn(0L, 100L),
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            writeBatchMaps("schoolClasses", classPairs)

            val subjectPairs = newSubjects.map { s ->
                val docId = subCol(ws.id, "subjects").document().id
                subjectIdMap[s.id] = docId
                docId to mapOf(
                    "ownerId" to owner, "memberUids" to members,
                    "name" to s.name.take(120), "code" to s.code.uppercase().take(30),
                    "unit" to s.unit, "weeklyHours" to s.weeklyHours.coerceIn(1L, 20L),
                    "colorHex" to s.colorHex.take(12), "heavy" to s.heavy,
                    "requiresSpecialRoom" to s.requiresSpecialRoom,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            writeBatchMaps("subjects", subjectPairs)

            val roomPairs = newRooms.map { r ->
                val docId = subCol(ws.id, "rooms").document().id
                roomIdMap[r.id] = docId
                docId to mapOf(
                    "ownerId" to owner, "memberUids" to members,
                    "name" to r.name.take(80), "capacity" to r.capacity.coerceIn(1L, 500L),
                    "roomType" to r.roomType, "unit" to r.unit, "available" to r.available,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            writeBatchMaps("rooms", roomPairs)

            val allocPairs = newAllocations.map { a ->
                val docId = subCol(ws.id, "allocations").document().id
                val tid = teacherIdMap[a.teacherId] ?: a.teacherId
                val cid = classIdMap[a.classId] ?: a.classId
                val sid = subjectIdMap[a.subjectId] ?: a.subjectId
                val rid = roomIdMap[a.roomId] ?: a.roomId
                docId to mapOf(
                    "ownerId" to owner, "memberUids" to members,
                    "teacherId" to tid, "classId" to cid, "subjectId" to sid,
                    "roomId" to rid.ifBlank { null },
                    "weeklyHours" to a.weeklyHours.coerceIn(1L, 20L),
                    "maxPerDay" to a.maxPerDay.coerceIn(1L, 10L),
                    "unit" to a.unit, "preferredDays" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
            }
            writeBatchMaps("allocations", allocPairs)

            val schedPairs = newSchedules.map { sc ->
                val docId = subCol(ws.id, "schedules").document().id
                val tid = teacherIdMap[sc.teacherId] ?: sc.teacherId
                val cid = classIdMap[sc.classId] ?: sc.classId
                val sid = subjectIdMap[sc.subjectId] ?: sc.subjectId
                val rid = roomIdMap[sc.roomId] ?: sc.roomId
                docId to mapOf(
                    "ownerId" to owner, "memberUids" to members,
                    "academicYear" to ws.academicYear, "semester" to ws.activeSemester,
                    "unit" to sc.unit, "dayOfWeek" to sc.dayOfWeek,
                    "periodNumber" to sc.periodNumber.coerceIn(0L, 20L),
                    "durationPeriods" to sc.durationPeriods.coerceIn(1L, 6L),
                    "classId" to cid, "subjectId" to sid, "teacherId" to tid,
                    "roomId" to rid.ifBlank { null },
                    "locked" to sc.locked, "status" to ScheduleStatus.ACTIVE.name,
                    "notes" to sc.notes.take(300).ifBlank { null },
                    "versionLabel" to "Impor Excel",
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
            }
            writeBatchMaps("schedules", schedPairs)

            val summary = "Impor Excel '$sourceFileName': ${newTeachers.size} guru, ${newClasses.size} kelas, ${newSubjects.size} mapel, ${newSchedules.size} jadwal."
            appendAuditLogInternal(ws.id, owner, members, "IMPORT", "Excel", ws.id, summary, actorName, actorRole)
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "workspaces/${ws.id}/import")
            Result.failure(e)
        }
    }
}
