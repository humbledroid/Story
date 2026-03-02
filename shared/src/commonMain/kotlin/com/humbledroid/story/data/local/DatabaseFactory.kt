package com.humbledroid.story.data.local

import app.cash.sqldelight.db.SqlDriver
import com.humbledroid.story.database.StoryDatabase

expect class DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

fun createDatabase(driverFactory: DatabaseDriverFactory): StoryDatabase {
    val driver = driverFactory.createDriver()
    return StoryDatabase(driver)
}
