package ca.vinaitsolution.telesoin.application.exercice;

import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Règles et champs d'exercice lus aux registres de l'établissement (ADR-0039). */
final class ReglesEnVigueur implements ReglesDeConsignation {

    private final DepotReglesDeConsignation regles;
    private final DepotChampsDExercice champs;

    ReglesEnVigueur(DepotReglesDeConsignation regles, DepotChampsDExercice champs) {
        this.regles = regles;
        this.champs = champs;
    }

    @Override
    public RegleDeConsignation regle(IdentifiantEtablissement etablissement, NatureDeConsignation nature,
                                     String reference) {
        return regles.enVigueur(etablissement, nature, reference)
                .orElseGet(() -> RegleDeConsignation.parDefaut(etablissement, nature, reference));
    }

    @Override
    public ChampsDExercice champsDe(ContexteAutorisation contexte) {
        return ChampsDExercice.rejouer(champs.mouvements(contexte.etablissement(), contexte.identifiantUtilisateur()));
    }
}
