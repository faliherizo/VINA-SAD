package ca.vinaitsolution.telesoin.configurationgeree

import android.content.Context
import android.content.RestrictionsManager
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

/**
 * Restrictions d'application posées par la console MDM (Android Managed Configurations, critère 23.8, ADR-0129).
 *
 * Rend les paires telles quelles, en texte, booléen ou entier : la validation appartient à l'application
 * (src/geree/configuration-geree.ts), qui écarte et dit toute valeur illisible. Sans restriction, une table vide.
 */
class ConfigurationGereeModule : Module() {
  override fun definition() = ModuleDefinition {
    Name("ConfigurationGeree")

    Function("lire") {
      val contexte = appContext.reactContext ?: return@Function emptyMap<String, Any?>()
      val gestionnaire = contexte.getSystemService(Context.RESTRICTIONS_SERVICE) as? RestrictionsManager
        ?: return@Function emptyMap<String, Any?>()
      val restrictions = gestionnaire.applicationRestrictions
      restrictions.keySet().associateWith { cle ->
        when (val valeur = restrictions.get(cle)) {
          null, is String, is Boolean, is Int -> valeur
          else -> valeur.toString()
        }
      }
    }
  }
}
