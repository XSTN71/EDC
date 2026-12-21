// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 EDC contributors

package fr.edcapp.essencecam

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * Estimation d'alcoolémie par la formule de Widmark : alcool pur (g) / (poids × r) − élimination × heures.
 * Toujours une fourchette, jamais un chiffre unique, et jamais de conclusion « vous pouvez conduire » :
 * le calcul ne remplace pas un éthylotest.
 *
 * Élimination 0,10 à 0,15 g/L par heure : valeurs de la Sécurité routière (page « Réglementation de
 * l'alcool au volant »). Coefficient r : moyennes usuelles 0,68 (homme) et 0,55 (femme) ; ces deux
 * moyennes viennent d'un résumé de recherche attribuant les valeurs au NIST, non relues dans le document.
 * Largeur de l'intervalle : au moins l'intervalle à 95 % mesuré par Maskell et coll. (Forensic Sci Int 2019,
 * PMID 30553124) : ± 0,13 L/kg chez l'homme, ± 0,15 chez la femme. Chez l'homme on garde ± 0,17 (résumé
 * attribué au NIST), plus large. Le haut de fourchette dépasse les 0,25 g/L par verre de la Sécurité
 * routière jusqu'à environ 75 kg chez l'homme.
 */
object AlcoolEstimation {

    enum class Sex(val rLow: Double, val rHigh: Double) {
        MALE(0.51, 0.85),
        FEMALE(0.40, 0.70),
    }

    /** Fourchette en g/L de sang, arrondie au dixième : le bas vers le bas, le haut vers le haut. */
    data class Range(val low: Double, val high: Double)

    const val LIMIT = 0.5
    const val LIMIT_PROBATION = 0.2
    const val MIN_WEIGHT_KG = 30
    const val MAX_WEIGHT_KG = 250

    private const val ELIMINATION_SLOW = 0.10
    private const val ELIMINATION_FAST = 0.15
    private const val ETHANOL_DENSITY = 0.8
    private const val EPSILON = 1e-9

    /** Grammes d'alcool pur dans [volumeCl] centilitres à [degree] degrés. */
    fun grams(volumeCl: Double, degree: Double): Double = volumeCl * 10 * degree / 100 * ETHANOL_DENSITY

    /**
     * [hoursSinceLastDrink] compte depuis le DERNIER verre : pour une soirée étalée, l'élimination est
     * ainsi sous-estimée, donc le résultat penche du côté prudent.
     */
    fun estimate(alcoholGrams: Double, weightKg: Int, sex: Sex, hoursSinceLastDrink: Double): Range {
        require(weightKg in MIN_WEIGHT_KG..MAX_WEIGHT_KG) { "poids hors limites" }
        require(alcoholGrams >= 0 && hoursSinceLastDrink >= 0) { "valeur négative" }
        val low = max(0.0, alcoholGrams / (weightKg * sex.rHigh) - ELIMINATION_FAST * hoursSinceLastDrink)
        val high = max(0.0, alcoholGrams / (weightKg * sex.rLow) - ELIMINATION_SLOW * hoursSinceLastDrink)
        return Range(floor(low * 10 + EPSILON) / 10, ceil(high * 10 - EPSILON) / 10)
    }

    fun limit(probation: Boolean): Double = if (probation) LIMIT_PROBATION else LIMIT

    /** true si le haut de la fourchette affichée atteint la limite légale. */
    fun reachesLimit(range: Range, probation: Boolean): Boolean = range.high >= limit(probation) - EPSILON
}
