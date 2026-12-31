package com.example.scoutface

import com.example.scoutface.brain.ScoutFaceMatch
import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PeopleDb private constructor(context: Context, private val guard: MemoryGuard) :
    SQLiteOpenHelper(context, "scout_people.db", null, 5, guard) {

    constructor(context: Context) : this(context, MemoryGuard(context, "scout_people.db"))

    /** Background thread only: keeps the safety copy current. */
    fun refreshCopy() = guard.refreshIfDue { writableDatabase }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS people (" +
                    "id INTEGER PRIMARY KEY, " +
                    "name TEXT, " +
                    "face_hash TEXT UNIQUE, " +
                    "first_met INTEGER, " +
                    "last_seen INTEGER, " +
                    "embedding BLOB" +
                    ");"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS person_embeddings (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, " +
                    "embedding BLOB NOT NULL" +
                    ");"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE people ADD COLUMN embedding BLOB;")
        }
        if (oldVersion < 3) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS person_embeddings (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "name TEXT NOT NULL, " +
                        "embedding BLOB NOT NULL" +
                        ");"
            )
        }
        if (oldVersion < 4) {
            // Face model upgraded from 192-dim to 512-dim (ArcFace). Old embeddings
            // are incompatible — clear them so Scout re-learns faces fresh.
            // Names are preserved; only the stored face vectors are removed.
            db.execSQL("DELETE FROM person_embeddings;")
            db.execSQL("UPDATE people SET embedding = NULL;")
        }
        if (oldVersion < 5) {
            // New face model (AuraFace). Its numbers cannot be compared with the old ones,
            // so everyone is introduced once more. Names and everything else stay.
            db.execSQL("DELETE FROM person_embeddings;")
            db.execSQL("UPDATE people SET embedding = NULL;")
        }
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        // Earlier versions kept face data for people nobody had introduced. Remove it.
        if (!db.isReadOnly) {
            db.execSQL("UPDATE people SET embedding=NULL WHERE embedding IS NOT NULL AND (name IS NULL OR name='');")
        }
    }

    fun touchSeen(faceHash: String) {
        try {
            writableDatabase.execSQL(
                "INSERT OR IGNORE INTO people(name, face_hash, first_met, last_seen) VALUES(?, ?, ?, ?);",
                arrayOf(
                    "",
                    faceHash,
                    System.currentTimeMillis(),
                    System.currentTimeMillis()
                )
            )
            writableDatabase.execSQL(
                "UPDATE people SET last_seen=? WHERE face_hash=?;",
                arrayOf(System.currentTimeMillis(), faceHash)
            )
        } catch (_: Exception) {
        }
    }

    fun getName(faceHash: String): String? {
        return try {
            val cursor = readableDatabase.rawQuery(
                "SELECT name FROM people WHERE face_hash=? AND name != '' LIMIT 1;",
                arrayOf(faceHash)
            )
            val result = if (cursor.moveToFirst()) cursor.getString(0) else null
            cursor.close()
            result
        } catch (_: Exception) {
            null
        }
    }

    fun setName(faceHash: String, name: String) {
        try {
            val cv = ContentValues()
            cv.put("name", name)
            writableDatabase.update("people", cv, "face_hash=?", arrayOf(faceHash))
        } catch (_: Exception) {
        }
    }

    fun isKnown(faceHash: String): Boolean {
        return getName(faceHash) != null
    }

    fun storeEmbedding(faceHash: String, embedding: FloatArray) {
        try {
            val cv = ContentValues()
            cv.put("embedding", floatArrayToBytes(embedding))
            writableDatabase.update("people", cv, "face_hash=?", arrayOf(faceHash))
        } catch (_: Exception) {
        }
    }

    // Accumulates embeddings per named person across varied lighting/angles.
    // More coverage = better match rate in real-world conditions.
    private val MAX_EMBEDDINGS_PER_PERSON = 12

    fun addNamedEmbedding(name: String, embedding: FloatArray) {
        try {
            val db = writableDatabase
            val cursor = db.rawQuery(
                "SELECT id, embedding FROM person_embeddings WHERE name=?;", arrayOf(name)
            )
            val existing = mutableListOf<Pair<Long, FloatArray>>()
            cursor.use {
                while (it.moveToNext()) {
                    val id = it.getLong(0)
                    val blob = it.getBlob(1) ?: continue
                    val stored = bytesToFloatArray(blob)
                    if (stored.size == embedding.size) existing.add(id to stored)
                }
            }
            if (existing.size >= MAX_EMBEDDINGS_PER_PERSON) {
                // Replace the most redundant embedding (most similar to the incoming one)
                // so the stored set stays diverse as conditions change over time.
                val mostRedundant = existing.maxByOrNull { (_, stored) ->
                    cosineSimilarity(embedding, stored)
                }
                if (mostRedundant != null) {
                    val cv = ContentValues()
                    cv.put("embedding", floatArrayToBytes(embedding))
                    db.update("person_embeddings", cv, "id=?", arrayOf(mostRedundant.first.toString()))
                }
                return
            }
            val cv = ContentValues()
            cv.put("name", name)
            cv.put("embedding", floatArrayToBytes(embedding))
            db.insert("person_embeddings", null, cv)
        } catch (_: Exception) {
        }
    }

    // Computes the best cosine similarity score per distinct person against the given embedding.
    private fun scoreByPerson(embedding: FloatArray): Map<String, Float> {
        val cursor = readableDatabase.rawQuery("SELECT name, embedding FROM person_embeddings;", null)
        val best = mutableMapOf<String, Float>()
        cursor.use {
            while (it.moveToNext()) {
                val name = it.getString(0)
                val blob = it.getBlob(1) ?: continue
                val stored = bytesToFloatArray(blob)
                if (stored.size != embedding.size) continue
                val score = cosineSimilarity(embedding, stored)
                val prev = best[name]
                if (prev == null || score > prev) best[name] = score
            }
        }
        return best
    }

    /**
     * Removes pictures of this face that were saved under other names: only under [wrongName] when
     * given, otherwise under every name but [rightName]. One such picture is enough to make him
     * use the wrong name. Real pictures of other people do not resemble it this much.
     */
    fun removeMisfiled(face: FloatArray, rightName: String?, wrongName: String? = null) {
        try {
            val db = writableDatabase
            val wrong = { name: String ->
                if (wrongName != null) name.equals(wrongName, true) else !name.equals(rightName, true)
            }
            for ((table, id) in listOf("person_embeddings" to "id", "people" to "id")) {
                val bad = mutableListOf<Long>()
                db.rawQuery("SELECT $id, name, embedding FROM $table WHERE embedding IS NOT NULL AND name IS NOT NULL AND name != '';", null).use {
                    while (it.moveToNext()) {
                        val saved = bytesToFloatArray(it.getBlob(2))
                        if (saved.size == face.size && wrong(it.getString(1)) &&
                            cosineSimilarity(face, saved) >= ScoutFaceMatch.LIKELY) bad.add(it.getLong(0))
                    }
                }
                for (row in bad) {
                    if (table == "people") db.execSQL("UPDATE people SET name='', embedding=NULL WHERE id=?;", arrayOf<Any>(row))
                    else db.execSQL("DELETE FROM person_embeddings WHERE id=?;", arrayOf<Any>(row))
                }
            }
        } catch (_: Exception) {
        }
    }

    fun hasFaceFor(name: String): Boolean = try {
        readableDatabase.rawQuery("SELECT 1 FROM person_embeddings WHERE LOWER(name)=LOWER(?) LIMIT 1;", arrayOf(name)).use { it.moveToFirst() }
    } catch (_: Exception) {
        false
    }

    /** How much this face resembles the most similar person he knows, other than [name]. */
    fun closestOtherThan(name: String, embedding: FloatArray): Float = try {
        scoreByPerson(embedding).filterKeys { !it.equals(name, ignoreCase = true) }.values.maxOrNull() ?: 0f
    } catch (_: Exception) {
        1f
    }

    // Returns the matched name, or null when no candidate passes the threshold OR when the
    // top two candidates are too close to call (margin < minMargin). The margin check prevents
    // Scout from guessing when two people score similarly — it says nothing rather than picking wrong.
    fun findBestMatchName(embedding: FloatArray, threshold: Float = ScoutFaceMatch.SAME_PERSON, minMargin: Float = 0.08f): String? {
        return try {
            val sorted = scoreByPerson(embedding).entries.sortedByDescending { it.value }
            val best = sorted.firstOrNull() ?: return null
            if (best.value < threshold) return null
            val second = sorted.getOrNull(1)
            if (second != null && best.value - second.value < minMargin) return null
            best.key
        } catch (_: Exception) {
            null
        }
    }

    // Same as findBestMatchName but also returns the winning score so callers can gate on confidence.
    fun findBestMatchNameWithScore(embedding: FloatArray, threshold: Float = ScoutFaceMatch.SAME_PERSON, minMargin: Float = 0.08f): Pair<String, Float>? {
        return try {
            val sorted = scoreByPerson(embedding).entries.sortedByDescending { it.value }
            val best = sorted.firstOrNull() ?: return null
            if (best.value < threshold) return null
            val second = sorted.getOrNull(1)
            if (second != null && best.value - second.value < minMargin) return null
            best.key to best.value
        } catch (_: Exception) {
            null
        }
    }

    fun forgetPerson(name: String) {
        try {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.execSQL(
                    "UPDATE people SET name='', embedding=NULL WHERE LOWER(name)=LOWER(?);",
                    arrayOf(name)
                )
                db.execSQL(
                    "DELETE FROM person_embeddings WHERE LOWER(name)=LOWER(?);",
                    arrayOf(name)
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (_: Exception) {
        }
        guard.discardCopy()
    }

    fun findBestMatch(embedding: FloatArray, threshold: Float = ScoutFaceMatch.SAME_PERSON): String? {
        return try {
            val cursor = readableDatabase.rawQuery(
                "SELECT face_hash, embedding FROM people WHERE embedding IS NOT NULL AND name IS NOT NULL AND name != '';",
                null
            )
            var bestHash: String? = null
            var bestScore = threshold
            cursor.use {
                while (it.moveToNext()) {
                    val hash = it.getString(0)
                    val blob = it.getBlob(1) ?: continue
                    val stored = bytesToFloatArray(blob)
                    if (stored.size != embedding.size) continue
                    val score = cosineSimilarity(embedding, stored)
                    if (score > bestScore) {
                        bestScore = score
                        bestHash = hash
                    }
                }
            }
            bestHash
        } catch (_: Exception) {
            null
        }
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }

    private fun floatArrayToBytes(fa: FloatArray): ByteArray {
        val bb = ByteBuffer.allocate(fa.size * 4)
        bb.order(ByteOrder.LITTLE_ENDIAN)
        fa.forEach { bb.putFloat(it) }
        return bb.array()
    }

    private fun bytesToFloatArray(bytes: ByteArray): FloatArray {
        val bb = ByteBuffer.wrap(bytes)
        bb.order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { bb.getFloat() }
    }

}
