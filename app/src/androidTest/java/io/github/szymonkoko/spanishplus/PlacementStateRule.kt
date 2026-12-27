package io.github.szymonkoko.spanishplus

import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.data.placement.placementDataStore
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Stores [initial] before the activity starts. Give it a lower order than the Compose rule. */
class PlacementStateRule(private val initial: PlacementState) : ExternalResource() {
    private val store =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext.placementDataStore

    override fun before() = set(initial)

    fun set(state: PlacementState) {
        runBlocking { store.updateData { state } }
    }

    fun stored(): PlacementState = runBlocking { store.data.first() }
}
