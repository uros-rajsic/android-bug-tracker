package com.example.bugtracker

import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Retrofit
import retrofit2.Response
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

interface IssueApi {
 @GET("issues") suspend fun list(): List<Issue>
 @PUT("issues/{id}") suspend fun put(@Path("id") id: String, @Body issue: Issue): Response<Issue>
}
class Synchronizer(private val db: TrackerDatabase, private val api: IssueApi = defaultApi) {
 companion object {
 private val mutex = Mutex()
 val defaultApi: IssueApi = Retrofit.Builder().baseUrl("http://10.0.2.2:8000/").addConverterFactory(GsonConverterFactory.create()).build().create(IssueApi::class.java)
 }
 suspend fun sync(): Boolean = mutex.withLock {
 var temporaryFailure = false
 for (sent in db.issues().pending()) {
 try {
 val response = api.put(sent.id, sent)
 db.withTransaction {
 val current = db.issues().get(sent.id) ?: return@withTransaction
 if (response.isSuccessful) {
 val remote = requireNotNull(response.body())
 if (current.revision == sent.revision) db.issues().put(remote.copy(syncState = "Synchronized", error = null))
 else db.issues().put(current.copy(version = remote.version))
 } else {
 val temporary = response.code() >= 500 || response.code() == 429 || response.code() == 408
 temporaryFailure = temporaryFailure || temporary
 if (current.revision == sent.revision) db.issues().put(current.copy(
 syncState = if (temporary) "Pending" else "Error",
 error = if (response.code() == 409) "Conflict: server changed. Local changes preserved." else "HTTP ${response.code()}"))
 }
 }
 } catch (e: java.io.IOException) {
 temporaryFailure = true
 db.withTransaction {
 val current = db.issues().get(sent.id)
 if (current?.revision == sent.revision) db.issues().put(current.copy(error = "Connection failed; will retry"))
 }
 }
 }
 try {
 val remote = api.list()
 db.withTransaction {
 for (issue in remote) {
 val local = db.issues().get(issue.id)
 if (local == null || local.syncState == "Synchronized") db.issues().put(issue.copy(syncState = "Synchronized", error = null))
 }
 }
 } catch (e: java.io.IOException) { temporaryFailure = true }
 catch (e: retrofit2.HttpException) { temporaryFailure = temporaryFailure || e.code() >= 500 || e.code() == 429 }
 !temporaryFailure
 }
}
