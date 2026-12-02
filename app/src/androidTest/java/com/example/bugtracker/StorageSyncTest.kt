package com.example.bugtracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import retrofit2.Response
import okhttp3.ResponseBody
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class StorageSyncTest {
 private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
 private class FakeApi : IssueApi {
 var offline = false
 var code = 200
 val records = mutableMapOf<String, Issue>()
 override suspend fun list(): List<Issue> { if (offline) throw IOException(); return records.values.toList() }
 override suspend fun put(id: String, issue: Issue): Response<Issue> {
 if (offline) throw IOException()
 if (code != 200) return Response.error(code, ResponseBody.create(null, "{}"))
 val remote = issue.copy(version = issue.version + 1)
 records[id] = remote
 return Response.success(remote)
 }
 }
 @Test fun offlineCrudReconnectConflictAndValidation() = runBlocking {
 val name = "test-${System.nanoTime()}.db"
 fun open() = androidx.room.Room.databaseBuilder(context, TrackerDatabase::class.java, name).build()
 var db = open()
 try {
 var repo = IssueRepository(db)
 val issue = Issue(title = "Offline")
 repo.save(issue)
 val api = FakeApi().also { it.offline = true }
 assertFalse(Synchronizer(db, api).sync())
 db.close(); db = open(); repo = IssueRepository(db)
 assertEquals("Offline", db.issues().get(issue.id)!!.title)
 repo.save(db.issues().get(issue.id)!!.copy(title = "Edited"))
 api.offline = false
 api.code = 503
 assertFalse(Synchronizer(db, api).sync())
 assertEquals("Pending", db.issues().get(issue.id)!!.syncState)
 api.code = 200
 assertTrue(Synchronizer(db, api).sync())
 assertEquals("Synchronized", db.issues().get(issue.id)!!.syncState)
 repo.save(db.issues().get(issue.id)!!.copy(title = "Local conflict"))
 api.code = 409
 assertTrue(Synchronizer(db, api).sync())
 assertEquals("Local conflict", db.issues().get(issue.id)!!.title)
 assertEquals("Error", db.issues().get(issue.id)!!.syncState)
 assertTrue(db.issues().pending().isEmpty())
 repo.save(db.issues().get(issue.id)!!)
 api.code = 422
 Synchronizer(db, api).sync()
 assertTrue(db.issues().pending().isEmpty())
 repo.delete(db.issues().get(issue.id)!!)
 assertTrue(db.issues().get(issue.id)!!.deleted)
 api.code = 200
 Synchronizer(db, api).sync()
 assertTrue(api.records[issue.id]!!.deleted)
 assertEquals("Synchronized", db.issues().get(issue.id)!!.syncState)
 } finally { db.close(); context.deleteDatabase(name) }
 }
}
