package com.example.bugtracker

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.*
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
 override suspend fun doWork(): Result = try {
 if (Synchronizer(TrackerDatabase.get(applicationContext)).sync()) Result.success() else Result.retry()
 } catch (e: CancellationException) { throw e }
 catch (e: Exception) { Result.failure() }
}
fun scheduleSync(context: Context) {
 val work = OneTimeWorkRequestBuilder<SyncWorker>()
 .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
 .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
 WorkManager.getInstance(context).enqueueUniqueWork("sync", ExistingWorkPolicy.APPEND_OR_REPLACE, work)
}
@OptIn(ExperimentalCoroutinesApi::class)
class TrackerViewModel(app: Application) : AndroidViewModel(app) {
 private val repo = IssueRepository(TrackerDatabase.get(app))
 private val prefs = app.getSharedPreferences("draft", Context.MODE_PRIVATE)
 private val gson = Gson()
 private val io = Dispatchers.IO.limitedParallelism(1)
 val issues = repo.issues.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
 private val _draft = MutableStateFlow(prefs.getString("issue", null)?.let { gson.fromJson(it, Issue::class.java) })
 val draft = _draft.asStateFlow()
 val message = MutableStateFlow("")
 val busy = MutableStateFlow(false)
 init { scheduleSync(app) }
 fun edit(issue: Issue) { update(issue) }
 fun update(issue: Issue) {
 _draft.value = issue
 viewModelScope.launch(io) {
 if (!prefs.edit().putString("issue", gson.toJson(issue)).commit()) message.value = "Could not persist draft"
 }
 }
 fun discard() {
 _draft.value = null
 viewModelScope.launch(io) { prefs.edit().clear().commit() }
 }
 fun save() {
 val issue = _draft.value ?: return
 validationError(issue.title, issue.description)?.let { message.value = it; return }
 busy.value = true
 viewModelScope.launch(io) {
 try {
 repo.save(issue)
 prefs.edit().clear().commit()
 _draft.value = null
 scheduleSync(getApplication())
 message.value = ""
 } catch (e: Exception) { message.value = "Could not save issue; draft retained" }
 finally { busy.value = false }
 }
 }
 fun delete(issue: Issue) { viewModelScope.launch(io) {
 try { repo.delete(issue); scheduleSync(getApplication()) }
 catch (e: Exception) { message.value = "Could not delete issue" }
 } }
 fun sync() { scheduleSync(getApplication()); message.value = "Synchronization queued; requires network" }
}
