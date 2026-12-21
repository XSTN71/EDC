// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 EDC contributors

package fr.edcapp.essencecam

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.tabs.TabLayout

/**
 * Écran d'accueil de l'app EDC (Essence + Dash Cam) : bandeau de titre + onglets qui basculent
 * entre les fragments. Essence et Dash cam existent dans les deux éditions ; les onglets Vigilance
 * (zone de contrôle de vitesse au format légal, voir VigilanceZone.kt) et Alcool (voir
 * AlcoolEstimation.kt) n'existent que dans l'édition publique (EditionHooks) — retirés du TabLayout au
 * démarrage sinon.
 *
 * Les fragments sont ajoutés une seule fois puis seulement montrés/cachés (show/hide) au
 * changement d'onglet — jamais recréés (replace()) — pour que les champs en cours de saisie
 * survivent à un aller-retour entre onglets sans avoir à valider (bouton Générer/Démarrer) avant
 * de changer d'onglet. Cf. Prefs : chaque champ persiste aussi en direct à chaque modification,
 * pour survivre en plus à une fermeture complète de l'app.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG_ESSENCE = "essence"
        private const val TAG_DASHCAM = "dashcam"
        private const val TAG_VIGILANCE = "vigilance"
        private const val TAG_ALCOOL = "alcool"
    }

    private lateinit var essenceFragment: Fragment
    private lateinit var dashcamFragment: Fragment
    private var vigilanceFragment: Fragment? = null
    private var alcoolFragment: Fragment? = null
    private lateinit var tabFragments: List<Fragment>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)


        findViewById<TextView>(R.id.btnAbout).setOnClickListener { startActivity(Intent(this, AboutActivity::class.java)) }

        val tabLayout = findViewById<TabLayout>(R.id.tabLayout)
        val showsVigilance = EditionHooks.showsVigilanceTab()
        val showsAlcool = EditionHooks.showsAlcoolTab()
        // Du dernier vers le premier : retirer un onglet décale les suivants.
        if (!showsAlcool) {
            tabLayout.removeTabAt(3)
        }
        if (!showsVigilance) {
            tabLayout.removeTabAt(2)
        }

        if (savedInstanceState == null) {
            essenceFragment = EssenceFragment()
            dashcamFragment = DashcamFragment()
            val transaction = supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, dashcamFragment, TAG_DASHCAM)
                .hide(dashcamFragment)
            if (showsVigilance) {
                val vf = VigilanceFragment()
                vigilanceFragment = vf
                transaction.add(R.id.fragmentContainer, vf, TAG_VIGILANCE).hide(vf)
            }
            if (showsAlcool) {
                val af = AlcoolFragment()
                alcoolFragment = af
                transaction.add(R.id.fragmentContainer, af, TAG_ALCOOL).hide(af)
            }
            transaction.add(R.id.fragmentContainer, essenceFragment, TAG_ESSENCE).commit()
        } else {
            essenceFragment = supportFragmentManager.findFragmentByTag(TAG_ESSENCE)!!
            dashcamFragment = supportFragmentManager.findFragmentByTag(TAG_DASHCAM)!!
            if (showsVigilance) {
                vigilanceFragment = supportFragmentManager.findFragmentByTag(TAG_VIGILANCE)
            }
            if (showsAlcool) {
                alcoolFragment = supportFragmentManager.findFragmentByTag(TAG_ALCOOL)
            }
        }
        tabFragments = listOfNotNull(essenceFragment, dashcamFragment, vigilanceFragment, alcoolFragment)

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                val show = tabFragments[tab.position]
                supportFragmentManager.beginTransaction()
                    .apply { tabFragments.filter { it !== show }.forEach { hide(it) } }
                    .show(show)
                    .commit()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
    }
}
