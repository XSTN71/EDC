// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 EDC contributors

package fr.edcapp.essencecam

import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import java.util.Locale

/**
 * Onglet Alcool : fourchette d'alcoolémie (voir [AlcoolEstimation]). Seuls le sexe, le poids et la case
 * « permis probatoire » sont conservés ; les verres saisis ne le sont pas, pour qu'une soirée passée ne
 * réapparaisse jamais comme la situation présente.
 */
class AlcoolFragment : Fragment() {

    private class Drink(val labelRes: Int, val volumeCl: Double, val degree: Double)

    companion object {
        private const val STATE_COUNTS = "alcool_counts"
        private const val MAX_COUNT = 40

        /** Contenances usuelles ; une boisson différente se saisit sur la ligne « Autre ». */
        private val DRINKS = listOf(
            Drink(R.string.drink_beer_25, 25.0, 5.0),
            Drink(R.string.drink_beer_50, 50.0, 5.0),
            Drink(R.string.drink_beer_strong, 33.0, 8.0),
            Drink(R.string.drink_wine, 12.5, 12.0),
            Drink(R.string.drink_spirit, 4.0, 40.0),
        )

        /** Demi-heures de 0 à 24 h. */
        private val HOURS = (0..48).map { it / 2.0 }
    }

    /** Une case par boisson de [DRINKS], plus la dernière pour « Autre ». */
    private var counts = IntArray(DRINKS.size + 1)
    private val countViews = mutableListOf<TextView>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_alcool, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        savedInstanceState?.getIntArray(STATE_COUNTS)?.takeIf { it.size == counts.size }?.let { counts = it }

        val sexGroup = view.findViewById<RadioGroup>(R.id.groupSex)
        when (Prefs.getAlcoolSex(context)) {
            AlcoolEstimation.Sex.MALE -> sexGroup.check(R.id.radioMale)
            AlcoolEstimation.Sex.FEMALE -> sexGroup.check(R.id.radioFemale)
            null -> Unit
        }
        sexGroup.setOnCheckedChangeListener { _, checkedId ->
            Prefs.setAlcoolSex(context, sexOf(checkedId))
            refresh()
        }

        val weight = view.findViewById<EditText>(R.id.inputWeight)
        Prefs.getAlcoolWeightKg(context)?.let { weight.setText(it.toString()) }
        weight.doAfterTextChanged { text ->
            text?.toString()?.toIntOrNull()?.takeIf { it in validWeights() }?.let { Prefs.setAlcoolWeightKg(context, it) }
            refresh()
        }

        val probation = view.findViewById<CheckBox>(R.id.checkProbation)
        probation.isChecked = Prefs.getAlcoolProbation(context)
        probation.setOnCheckedChangeListener { _, checked ->
            Prefs.setAlcoolProbation(context, checked)
            refresh()
        }

        countViews.clear()
        val rows = view.findViewById<LinearLayout>(R.id.drinkRows)
        DRINKS.forEachIndexed { index, drink -> addRow(rows, index, getString(drink.labelRes)) }
        addRow(view.findViewById(R.id.otherDrinkRow), DRINKS.size, getString(R.string.drink_other))

        val otherDegree = view.findViewById<EditText>(R.id.inputOtherDegree)
        otherDegree.filters = arrayOf<InputFilter>(DecimalDigitsInputFilter(1))
        otherDegree.doAfterTextChanged { refresh() }
        view.findViewById<EditText>(R.id.inputOtherVolume).doAfterTextChanged { refresh() }

        val hours = view.findViewById<Spinner>(R.id.spinnerHours)
        hours.adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, HOURS.map(::hoursLabel))
        hours.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) = refresh()
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        view.findViewById<Button>(R.id.btnResetDrinks).setOnClickListener {
            counts = IntArray(counts.size)
            countViews.forEach { it.text = "0" }
            view.findViewById<EditText>(R.id.inputOtherVolume).text.clear()
            otherDegree.text.clear()
            hours.setSelection(0)
            refresh()
        }

        refresh()
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putIntArray(STATE_COUNTS, counts)
    }

    private fun addRow(parent: LinearLayout, index: Int, label: String) {
        val row = layoutInflater.inflate(R.layout.item_drink, parent, false)
        row.findViewById<TextView>(R.id.txtDrinkLabel).text = label
        val count = row.findViewById<TextView>(R.id.txtDrinkCount)
        count.text = counts[index].toString()
        fun change(delta: Int) {
            counts[index] = (counts[index] + delta).coerceIn(0, MAX_COUNT)
            count.text = counts[index].toString()
            refresh()
        }
        row.findViewById<Button>(R.id.btnDrinkMinus).apply {
            contentDescription = getString(R.string.desc_drink_minus, label)
            setOnClickListener { change(-1) }
        }
        row.findViewById<Button>(R.id.btnDrinkPlus).apply {
            contentDescription = getString(R.string.desc_drink_plus, label)
            setOnClickListener { change(1) }
        }
        countViews.add(count)
        parent.addView(row)
    }

    private fun sexOf(checkedId: Int): AlcoolEstimation.Sex? = when (checkedId) {
        R.id.radioMale -> AlcoolEstimation.Sex.MALE
        R.id.radioFemale -> AlcoolEstimation.Sex.FEMALE
        else -> null
    }

    private fun validWeights() = AlcoolEstimation.MIN_WEIGHT_KG..AlcoolEstimation.MAX_WEIGHT_KG

    private fun hoursLabel(hours: Double): String {
        val whole = hours.toInt()
        val half = hours > whole
        return when {
            hours == 0.0 -> getString(R.string.hours_now)
            whole == 0 -> "30 min"
            half -> "$whole h 30"
            else -> "$whole h"
        }
    }

    /** Recalcule à chaque changement de saisie. */
    private fun refresh() {
        val view = view ?: return
        val rangeView = view.findViewById<TextView>(R.id.txtAlcoolRange)
        val adviceView = view.findViewById<TextView>(R.id.txtAlcoolAdvice)
        val risingView = view.findViewById<TextView>(R.id.txtAlcoolRising)
        risingView.visibility = View.GONE
        adviceView.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))

        fun prompt(messageRes: Int) {
            rangeView.visibility = View.GONE
            adviceView.setText(messageRes)
        }

        val sex = sexOf(view.findViewById<RadioGroup>(R.id.groupSex).checkedRadioButtonId)
        val weight = view.findViewById<EditText>(R.id.inputWeight).text.toString().toIntOrNull()
        if (sex == null || weight == null || weight !in validWeights()) return prompt(R.string.alcool_need_profile)

        var grams = DRINKS.indices.sumOf { counts[it] * AlcoolEstimation.grams(DRINKS[it].volumeCl, DRINKS[it].degree) }
        val otherCount = counts[DRINKS.size]
        if (otherCount > 0) {
            val volume = view.findViewById<EditText>(R.id.inputOtherVolume).text.toString().toIntOrNull()
            val degree = view.findViewById<EditText>(R.id.inputOtherDegree).text.toString().replace(',', '.').toDoubleOrNull()
            // Une boisson « Autre » incomplète bloque le calcul : l'ignorer sous-estimerait le résultat.
            if (volume == null || volume !in 1..200 || degree == null || degree <= 0 || degree > 96) {
                return prompt(R.string.alcool_need_other)
            }
            grams += otherCount * AlcoolEstimation.grams(volume.toDouble(), degree)
        }
        if (grams <= 0) return prompt(R.string.alcool_need_drink)

        val hours = HOURS[view.findViewById<Spinner>(R.id.spinnerHours).selectedItemPosition.coerceIn(HOURS.indices)]
        val probation = view.findViewById<CheckBox>(R.id.checkProbation).isChecked
        val range = AlcoolEstimation.estimate(grams, weight, sex, hours)

        rangeView.visibility = View.VISIBLE
        rangeView.text = if (range.high <= 0) getString(R.string.alcool_range_none)
        else getString(R.string.alcool_range, decimal(range.low), decimal(range.high))

        if (AlcoolEstimation.reachesLimit(range, probation)) {
            adviceView.text = getString(R.string.alcool_do_not_drive, decimal(AlcoolEstimation.limit(probation)))
            adviceView.setTextColor(ContextCompat.getColor(requireContext(), R.color.alert_text))
        } else {
            adviceView.setText(R.string.alcool_cannot_conclude)
        }
        if (hours < 1.0) risingView.visibility = View.VISIBLE
    }

    private fun decimal(value: Double): String = String.format(Locale.FRANCE, "%.1f", value)
}
