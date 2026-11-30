// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 EDC contributors

package fr.edcapp.essencecam

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EnseigneSourceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val expected = mapOf("1000001" to "Carrefour Market", "1000002" to "Total")

    private fun saveAndParse(csv: String): Map<String, String> {
        val file = folder.root.resolve("enseignes.csv")
        EnseigneRepository.writeAtomically(file, ByteArrayInputStream(csv.toByteArray()), 10_000)
        return EnseigneRepository.parse(file)
    }

    @Test
    fun `le fichier d'origine est lu`() {
        assertEquals(expected, saveAndParse("id_station_officiel,nom_normalise\n1000001,\"Carrefour Market\"\n1000002,Total\n"))
    }

    @Test
    fun `la copie avec une colonne en tete est lue`() {
        val csv = "__id,id_station_officiel,nom_normalise\n1,1000001,\"Carrefour Market\"\n2,1000002,Total\n"
        assertEquals(expected, saveAndParse(csv))
    }

    @Test
    fun `un fichier sans colonne de nom est refuse`() {
        assertThrows(IOException::class.java) { saveAndParse("id_station_officiel,ville\n1000001,Lyon\n") }
    }

    @Test
    fun `la seconde adresse sert quand la premiere echoue`() {
        val tried = mutableListOf<String>()
        EnseigneRepository.firstSuccessful(listOf("a", "b", "c")) {
            tried += it
            if (it == "a") throw IOException("HTTP 404")
        }
        assertEquals(listOf("a", "b"), tried)
    }

    @Test
    fun `si toutes les adresses echouent la derniere erreur remonte`() {
        val error = assertThrows(IOException::class.java) {
            EnseigneRepository.firstSuccessful(listOf("a", "b")) { throw IOException(it) }
        }
        assertEquals("b", error.message)
    }
}
