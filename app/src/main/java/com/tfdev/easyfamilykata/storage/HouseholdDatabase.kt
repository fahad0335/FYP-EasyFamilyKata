package com.tfdev.easyfamilykata.storage

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal class HouseholdDatabase(context: Context, name: String) :
    SQLiteOpenHelper(context, name, null, 2) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE families (
            id INTEGER PRIMARY KEY, invite TEXT UNIQUE NOT NULL)""")
        db.execSQL("""CREATE TABLE accounts (
            id INTEGER PRIMARY KEY, family INTEGER NOT NULL REFERENCES families(id),
            name TEXT NOT NULL, email TEXT NOT NULL UNIQUE,
            role TEXT NOT NULL CHECK(role IN ('head','member')),
            approval TEXT NOT NULL DEFAULT 'approved',
            salt BLOB NOT NULL, algorithm TEXT NOT NULL, password_hash BLOB NOT NULL,
            recovery_hash BLOB NOT NULL, session_hash TEXT UNIQUE)""")
        db.execSQL("""CREATE TABLE members (
            id INTEGER PRIMARY KEY, family INTEGER NOT NULL REFERENCES families(id),
            account INTEGER UNIQUE REFERENCES accounts(id), name TEXT NOT NULL,
            relation TEXT NOT NULL DEFAULT 'Member')""")
        db.execSQL("""CREATE TABLE months (
            family INTEGER NOT NULL REFERENCES families(id), period INTEGER NOT NULL,
            opening INTEGER NOT NULL, income INTEGER NOT NULL, budget INTEGER NOT NULL,
            PRIMARY KEY(family, period))""")
        db.execSQL("""CREATE TABLE allowances (
            member INTEGER NOT NULL REFERENCES members(id), period INTEGER NOT NULL,
            amount INTEGER NOT NULL CHECK(amount >= 0), PRIMARY KEY(member, period))""")
        db.execSQL("""CREATE TABLE categories (
            account INTEGER NOT NULL REFERENCES accounts(id), period INTEGER NOT NULL,
            name TEXT NOT NULL, amount INTEGER NOT NULL CHECK(amount >= 0),
            PRIMARY KEY(account, period, name))""")
        db.execSQL("""CREATE TABLE expenses (
            id INTEGER PRIMARY KEY, family INTEGER NOT NULL REFERENCES families(id),
            account INTEGER NOT NULL REFERENCES accounts(id),
            member INTEGER REFERENCES members(id), period INTEGER NOT NULL,
            name TEXT NOT NULL, category TEXT NOT NULL, amount INTEGER NOT NULL CHECK(amount > 0))""")
        db.execSQL("CREATE INDEX household_expenses ON expenses(family, period, member)")
        db.execSQL("CREATE INDEX account_expenses ON expenses(account, period, category)")
        db.execSQL("CREATE INDEX household_members ON members(family)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE accounts ADD COLUMN approval TEXT NOT NULL DEFAULT 'approved'")
        }
    }
}

internal fun <T> SQLiteDatabase.rows(sql: String, vararg args: Any, map: (Cursor) -> T): List<T> =
    rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { cursor ->
        buildList { while (cursor.moveToNext()) add(map(cursor)) }
    }

internal fun SQLiteDatabase.insertRow(sql: String, vararg args: Any): Int =
    compileStatement(sql).use { stmt ->
        args.forEachIndexed { index, value ->
            when (value) {
                is Int -> stmt.bindLong(index + 1, value.toLong())
                is ByteArray -> stmt.bindBlob(index + 1, value)
                is String -> stmt.bindString(index + 1, value)
                else -> error("Unsupported field")
            }
        }
        val id = stmt.executeInsert()
        check(id in 1..Int.MAX_VALUE.toLong())
        id.toInt()
    }

internal fun Cursor.intOrNull(i: Int) = if (isNull(i)) null else getInt(i)
