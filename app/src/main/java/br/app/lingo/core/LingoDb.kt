package br.app.lingo.core

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import br.app.lingo.feature.languages.createLearningSchema
import br.app.lingo.feature.nutrition.createNutritionSchema

class LingoDb(context: Context, name: String = "lingo-local.db") :
    SQLiteOpenHelper(context.applicationContext, name, null, 1) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createLearningSchema(db)
        createNutritionSchema(db)
        db.execSQL("""CREATE TABLE nutrition_reference(
            id INTEGER PRIMARY KEY CHECK(id=1), energy REAL, protein REAL,
            carbohydrate REAL, fat REAL, fiber REAL, maintenance REAL
        )""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 has no predecessors. Future versions require explicit migrations.
        error("Migração de esquema ausente: $oldVersion → $newVersion")
    }
}
