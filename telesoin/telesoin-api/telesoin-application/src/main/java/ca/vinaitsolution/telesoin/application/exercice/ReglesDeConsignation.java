package ca.vinaitsolution.telesoin.application.exercice;

import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Ce que les cas d'utilisation cliniques consultent avant de consigner ou de corriger (Devis 4.1, 4.7;
 * ADR-0039) : la règle du type d'information, et les champs d'exercice de la personne.
 *
 * <p>Une lecture de configuration, sans usager : elle n'est pas journalisée en propre; l'acte clinique
 * qui la demande l'est.
 */
public interface ReglesDeConsignation {

    /**
     * Aucune règle définie, aucun champ attribué : tout est ouvert, le motif de correction est exigé —
     * le comportement d'avant le lot, pour les cas d'utilisation construits sans registre.
     */
    ReglesDeConsignation AUCUNE = new ReglesDeConsignation() {
        @Override
        public RegleDeConsignation regle(IdentifiantEtablissement etablissement, NatureDeConsignation nature,
                                         String reference) {
            return RegleDeConsignation.parDefaut(etablissement, nature, reference);
        }

        @Override
        public ChampsDExercice champsDe(ContexteAutorisation contexte) {
            return ChampsDExercice.aucun();
        }
    };

    /** La règle en vigueur, ou la règle par défaut si l'établissement n'en a défini aucune. */
    RegleDeConsignation regle(IdentifiantEtablissement etablissement, NatureDeConsignation nature, String reference);

    /** Les champs d'exercice que l'établissement reconnaît à la personne du contexte. */
    ChampsDExercice champsDe(ContexteAutorisation contexte);

    /** La règle du type, après avoir refusé la personne dont aucun champ ne l'ouvre (Devis 4.1). */
    default RegleDeConsignation exigerOuverte(ContexteAutorisation contexte, NatureDeConsignation nature,
                                              String reference) {
        RegleDeConsignation regle = regle(contexte.etablissement(), nature, reference);
        regle.exigerOuverteA(champsDe(contexte));
        return regle;
    }

    /** Ce type est-il ouvert à la personne? Sert aux listes : l'écran ne propose que les types permis. */
    default boolean estOuverte(ContexteAutorisation contexte, NatureDeConsignation nature, String reference) {
        return regle(contexte.etablissement(), nature, reference).estOuverteA(champsDe(contexte));
    }

    /** Les règles et les champs tels que l'établissement les a inscrits. */
    static ReglesDeConsignation depuis(DepotReglesDeConsignation regles, DepotChampsDExercice champs) {
        return new ReglesEnVigueur(regles, champs);
    }
}
