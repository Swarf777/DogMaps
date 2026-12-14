package com.dogwalkmap.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One recorded dog walk. Distance is kept up to date while the walk is being recorded. */
@Entity(tableName = "walks")
data class Walk(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val distanceMeters: Double = 0.0,
    val notes: String = "",
) {
    val isActive: Boolean get() = endedAt == null
    val durationMillis: Long get() = (endedAt ?: System.currentTimeMillis()) - startedAt
}

/** A GPS fix belonging to a walk; the ordered list makes up the walk's route line. */
@Entity(
    tableName = "walk_points",
    foreignKeys = [ForeignKey(
        entity = Walk::class,
        parentColumns = ["id"],
        childColumns = ["walkId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("walkId")],
)
data class WalkPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val walkId: Long,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis(),
)

/** A personal note pinned to a spot on the map (water bowl, off-leash area, aggressive dog, etc). */
@Entity(tableName = "place_notes")
data class PlaceNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String = "",
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class ContactCategory(val label: String) {
    VET("Veterinarian"),
    EMERGENCY_VET("Emergency vet"),
    GROOMER("Groomer"),
    BOARDING("Boarding / kennel"),
    SITTER("Pet sitter"),
    WALKER("Dog walker"),
    DAYCARE("Daycare"),
    TRAINER("Trainer"),
    PET_STORE("Pet store"),
    DOG_PARK("Dog park"),
    OTHER("Other"),
}

/** A dog-related business or person, with the owner's private notes about them. */
@Entity(tableName = "dog_contacts")
data class DogContact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: ContactCategory = ContactCategory.OTHER,
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val hours: String = "",
    val personalNotes: String = "",
    val rating: Int = 0, // 0 = unrated, 1..5 = owner's own rating
    val latitude: Double? = null,
    val longitude: Double? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
