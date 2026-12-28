package com.cemcakmak.hydrotracker

import com.cemcakmak.hydrotracker.presentation.drink.Mesh
import com.cemcakmak.hydrotracker.presentation.drink.VESSELS
import com.cemcakmak.hydrotracker.presentation.drink.WAVE_AMPLITUDE
import com.cemcakmak.hydrotracker.presentation.drink.buildVessel
import com.cemcakmak.hydrotracker.presentation.drink.buildWater
import com.cemcakmak.hydrotracker.presentation.drink.waterHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class DrinkMeshTest {
    private fun assertFinite(mesh: Mesh) {
        for (i in 0 until mesh.vertexCount) {
            assertTrue(mesh.x[i].isFinite() && mesh.y[i].isFinite() && mesh.z[i].isFinite())
        }
        for (i in 0 until mesh.quadCount * 4) assertTrue(mesh.quads[i] in 0 until mesh.vertexCount)
    }

    @Test fun vesselsAreFinite() {
        val mesh = Mesh()
        for (vessel in VESSELS) {
            buildVessel(vessel, mesh)
            assertTrue(mesh.quadCount > 0)
            assertFinite(mesh)
        }
    }

    @Test fun waterStaysBetweenTheBottomAndTheLevel() {
        val mesh = Mesh()
        for (vessel in VESSELS) for (level in listOf(-1f, 0f, 0.01f, 0.5f, 1f, 3f)) {
            buildWater(vessel, level, 2.3f, mesh)
            if (level <= 0f) assertEquals(0, mesh.quadCount)
            assertFinite(mesh)
            val top = waterHeight(vessel, level)
            assertTrue(top <= vessel.waterTop + 1e-5f)
            for (i in 0 until mesh.vertexCount) {
                assertTrue(mesh.y[i] >= vessel.waterBottom - 1e-5f)
                assertTrue(mesh.y[i] <= top + WAVE_AMPLITUDE + 1e-5f)
            }
        }
    }

    @Test fun tipArraysMatchAcrossLanguages() {
        fun sizes(dir: String): Map<String, Int> {
            val arrays = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(File("src/main/res/$dir/strings_drink.xml"))
                .getElementsByTagName("string-array")
            return (0 until arrays.length).associate { i ->
                val array = arrays.item(i) as org.w3c.dom.Element
                array.getAttribute("name") to array.getElementsByTagName("item").length
            }
        }
        val english = sizes("values")
        assertEquals(english, sizes("values-pt"))
        assertEquals(english, sizes("values-es"))
        assertTrue(english.values.sum() >= 50)
    }
}
