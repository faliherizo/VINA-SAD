package ca.vinaitsolution.telesoin.domain.exercice;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * La personne détient la permission de consigner, mais aucun des champs d'exercice que la règle de ce
 * type d'information autorise (Devis 4.1). Un refus d'accès, non une règle métier : la donnée n'est pas
 * en cause, l'habilitation de son auteur l'est.
 */
public class ChampDExerciceNonAutorise extends AccesRefuse {

    public ChampDExerciceNonAutorise(String message) {
        super(message);
    }
}
