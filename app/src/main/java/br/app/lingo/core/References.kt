package br.app.lingo.core

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

data class References(val values: List<Double?> = List(6) { null }) {
    init { require(values.size == 6 && values.all { it == null || (it.isFinite() && it >= 0) })
        require(values[5] == null || values[5]!! > 0)
    }

    fun save(db: SQLiteDatabase) {
        val row=ContentValues().apply {
            put("id",1)
            columns.zip(values).forEach { (column,value) -> if (value==null) putNull(column) else put(column,value) }
        }
        db.insertWithOnConflict("nutrition_reference", null, row, SQLiteDatabase.CONFLICT_REPLACE)
            .also { check(it != -1L) }
    }

    companion object {
        private val columns = arrayOf("energy","protein","carbohydrate","fat","fiber","maintenance")
        fun read(db: SQLiteDatabase): References =
            db.query("nutrition_reference",columns,"id=1",null,null,null,null).use {
                if (!it.moveToFirst()) References() else References(columns.indices.map { index ->
                    if (it.isNull(index)) null else it.getDouble(index)
                })
            }
    }
}
