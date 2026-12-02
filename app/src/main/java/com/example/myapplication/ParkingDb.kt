package com.example.myapplication
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class ParkingRecord(
    val id: Int,
    val plate: String,
    val arrivalTime: Long,
    val departureTime: Long?,
    val fee: Int?
)

class ParkingDbHelper(context: Context) :
    SQLiteOpenHelper(context, "parking.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE parking (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                plate TEXT NOT NULL,
                arrival_time INTEGER NOT NULL,
                departure_time INTEGER,
                fee INTEGER
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS parking")
        onCreate(db)
    }

    fun isPlateParked(plate: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM parking WHERE plate = ? AND departure_time IS NULL",
            arrayOf(plate)
        ).use { return it.moveToFirst() }
    }

    fun insertArrival(plate: String, arrivalTime: Long): Long {
        val values = ContentValues().apply {
            put("plate", plate)
            put("arrival_time", arrivalTime)
            putNull("departure_time")
            putNull("fee")
        }
        return writableDatabase.insert("parking", null, values)
    }

    fun  setDeparture(id: Int, departureTime: Long, fee: Int): Boolean {
        val values = ContentValues().apply {
            put("departure_time", departureTime)
            put("fee", fee)
        }
        return writableDatabase.update(
            "parking", values, "id = ? AND departure_time IS NULL", arrayOf(id.toString())
        ) > 0
    }

    fun deleteHistory(id: Int): Boolean =
        writableDatabase.delete(
            "parking", "id = ? AND departure_time IS NOT NULL", arrayOf(id.toString())
        ) > 0

    fun getActive(): List<ParkingRecord> =
        query("departure_time IS NULL", "arrival_time ASC")

    fun getHistory(): List<ParkingRecord> =
        query("departure_time IS NOT NULL", "departure_time DESC")

    private fun query(where: String, order: String): List<ParkingRecord> {
        val list = mutableListOf<ParkingRecord>()
        readableDatabase.query(
            "parking", null, where, null, null, null, order
        ).use { c ->
            val iId = c.getColumnIndexOrThrow("id")
            val iPlate = c.getColumnIndexOrThrow("plate")
            val iArr = c.getColumnIndexOrThrow("arrival_time")
            val iDep = c.getColumnIndexOrThrow("departure_time")
            val iFee = c.getColumnIndexOrThrow("fee")
            while (c.moveToNext()) {
                list.add(
                    ParkingRecord(
                        id = c.getInt(iId),
                        plate = c.getString(iPlate),
                        arrivalTime = c.getLong(iArr),
                        departureTime = if (c.isNull(iDep)) null else c.getLong(iDep),
                        fee = if (c.isNull(iFee)) null else c.getInt(iFee)
                    )
                )
            }
        }
        return list
    }
}