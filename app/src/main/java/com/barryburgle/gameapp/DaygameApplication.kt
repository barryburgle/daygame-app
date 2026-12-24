package com.barryburgle.gameapp

import android.app.Application
import androidx.room.InvalidationTracker
import com.barryburgle.gameapp.database.DaygameAppDatabase
import com.barryburgle.gameapp.widget.WidgetUpdateManager

class DaygameApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val database = DaygameAppDatabase.getInstance(this) ?: return
        val tables = setOf(
            "abstract_session", "single_set", "meeting", "lead", "challenge", "setting"
        )
        database.invalidationTracker.addObserver(object :
            InvalidationTracker.Observer(tables.toTypedArray()) {
            override fun onInvalidated(tables: Set<String>) {
                WidgetUpdateManager.updateAllWidgets(this@DaygameApplication)
            }
        })
        WidgetUpdateManager.updateAllWidgets(this)
    }
}
