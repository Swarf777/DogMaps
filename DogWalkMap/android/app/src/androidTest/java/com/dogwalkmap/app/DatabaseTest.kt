package com.dogwalkmap.app

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dogwalkmap.app.data.AppDatabase
import com.dogwalkmap.app.data.ContactCategory
import com.dogwalkmap.app.data.DogContact
import com.dogwalkmap.app.data.PlaceNote
import com.dogwalkmap.app.data.Walk
import com.dogwalkmap.app.data.WalkPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build()
    }

    @After fun tearDown() = db.close()

    @Test fun walkWithPointsAndCascadeDelete() = runTest {
        val dao = db.walkDao()
        val id = dao.insert(Walk(name = "Morning loop"))
        assertNotNull(dao.findActive())
        dao.insertPoint(WalkPoint(walkId = id, latitude = 46.0, longitude = -114.0))
        dao.insertPoint(WalkPoint(walkId = id, latitude = 46.001, longitude = -114.0))
        assertEquals(2, dao.observePoints(id).first().size)

        dao.update(dao.get(id)!!.copy(endedAt = System.currentTimeMillis()))
        assertNull(dao.findActive())

        dao.delete(dao.get(id)!!)
        assertTrue(dao.observePoints(id).first().isEmpty())
    }

    @Test fun contactsAndNotesRoundTrip() = runTest {
        val cid = db.dogContactDao().upsert(DogContact(name = "Rattlesnake Vet", category = ContactCategory.VET, phone = "406-555-0100"))
        assertEquals(ContactCategory.VET, db.dogContactDao().get(cid)!!.category)

        val nid = db.placeNoteDao().upsert(PlaceNote(title = "Water bowl", latitude = 46.0, longitude = -114.0))
        db.placeNoteDao().upsert(db.placeNoteDao().get(nid)!!.copy(body = "Refilled daily"))
        assertEquals("Refilled daily", db.placeNoteDao().get(nid)!!.body)
        assertEquals(1, db.placeNoteDao().observeAll().first().size)
    }
}
