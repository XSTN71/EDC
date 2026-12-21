// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 EDC contributors

package fr.edcapp.essencecam

import fr.edcapp.essencecam.AlcoolEstimation.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AlcoolEstimationTest {

    @Test
    fun `grammes d'alcool pur`() {
        assertEquals(10.0, AlcoolEstimation.grams(25.0, 5.0), 1e-9)
        assertEquals(12.0, AlcoolEstimation.grams(12.5, 12.0), 1e-9)
        assertEquals(12.8, AlcoolEstimation.grams(4.0, 40.0), 1e-9)
    }

    @Test
    fun `fourchette pour quatre verres deux heures plus tard`() {
        // Haut : 40 / (75 × 0,51) − 0,20 = 0,846 ; bas : 40 / (75 × 0,85) − 0,30 = 0,327.
        val range = AlcoolEstimation.estimate(40.0, 75, Sex.MALE, 2.0)
        assertEquals(0.3, range.low, 1e-9)
        assertEquals(0.9, range.high, 1e-9)
    }

    @Test
    fun `le haut est arrondi vers le haut et le bas vers le bas`() {
        // 10 / (75 × 0,85) = 0,157 ; 10 / (75 × 0,51) = 0,261.
        val range = AlcoolEstimation.estimate(10.0, 75, Sex.MALE, 0.0)
        assertEquals(0.1, range.low, 1e-9)
        assertEquals(0.3, range.high, 1e-9)
    }

    @Test
    fun `le haut couvre les chiffres de la securite routiere pour un verre`() {
        // 0,25 g/L en moyenne, 0,30 pour une personne mince.
        assertTrue(AlcoolEstimation.estimate(10.0, 75, Sex.MALE, 0.0).high >= 0.25)
        assertTrue(AlcoolEstimation.estimate(10.0, 55, Sex.FEMALE, 0.0).high >= 0.30)
    }

    @Test
    fun `jamais de taux negatif`() {
        val range = AlcoolEstimation.estimate(10.0, 80, Sex.MALE, 24.0)
        assertEquals(0.0, range.low, 1e-9)
        assertEquals(0.0, range.high, 1e-9)
    }

    @Test
    fun `limite atteinte des le haut de la fourchette`() {
        val range = AlcoolEstimation.Range(0.2, 0.5)
        assertTrue(AlcoolEstimation.reachesLimit(range, probation = false))
        assertFalse(AlcoolEstimation.reachesLimit(AlcoolEstimation.Range(0.1, 0.4), probation = false))
        assertTrue(AlcoolEstimation.reachesLimit(AlcoolEstimation.Range(0.0, 0.2), probation = true))
        assertFalse(AlcoolEstimation.reachesLimit(AlcoolEstimation.Range(0.0, 0.1), probation = true))
    }

    @Test
    fun `fourchette femme avec l'intervalle a 95 pour cent de plus ou moins 0,15`() {
        // Haut : 40 / (75 × 0,40) = 1,333 ; bas : 40 / (75 × 0,70) = 0,762.
        val range = AlcoolEstimation.estimate(40.0, 75, Sex.FEMALE, 0.0)
        assertEquals(0.7, range.low, 1e-9)
        assertEquals(1.4, range.high, 1e-9)
    }

    @Test
    fun `une femme a un taux plus eleve a poids egal`() {
        val man = AlcoolEstimation.estimate(30.0, 65, Sex.MALE, 1.0)
        val woman = AlcoolEstimation.estimate(30.0, 65, Sex.FEMALE, 1.0)
        assertTrue(woman.high > man.high)
    }

    @Test
    fun `poids hors limites refuse`() {
        assertThrows(IllegalArgumentException::class.java) { AlcoolEstimation.estimate(10.0, 0, Sex.MALE, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { AlcoolEstimation.estimate(10.0, 400, Sex.MALE, 0.0) }
    }
}
