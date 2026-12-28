package com.cemcakmak.hydrotracker

import com.cemcakmak.hydrotracker.data.models.BeverageType
import org.junit.Assert.assertEquals
import org.junit.Test

class BeverageTypeTest {
    @Test fun everyPresetCountsByVolume() {
        BeverageType.entries.forEach { assertEquals(it.name, 1.0, it.hydrationMultiplier, 0.0) }
    }

    @Test fun savedKeysStillLoad() {
        BeverageType.entries.forEach {
            assertEquals(it, BeverageType.fromStringOrDefault(it.name))
            assertEquals(it, BeverageType.fromStringOrDefault(it.displayName))
        }
        mapOf(
            "MILK_SKIM" to BeverageType.MILK,
            "COFFEE_DECAF" to BeverageType.COFFEE,
            "TEA_HERBAL" to BeverageType.TEA,
            "SODA_COLA" to BeverageType.SOFT_DRINK,
            "SODA_ZERO" to BeverageType.ZERO_SOFT_DRINK,
            "JUICE_ORANGE" to BeverageType.FRUIT_JUICE,
            "FLAVORED_WATER" to BeverageType.WATER
        ).forEach { (key, type) -> assertEquals(key, type, BeverageType.fromStringOrDefault(key)) }
        assertEquals(BeverageType.WATER, BeverageType.fromStringOrDefault(null))
    }
}
