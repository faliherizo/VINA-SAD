package ca.vinaitsolution.telesoin.domain.exercice;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * La personne détient la permission de consigner, mais aucun des champs d'exercice que la règle de ce
 * type d'information autorise (Devis 4.1). Un refus d'accès, non une règle métier : la donnée n'est pas
 * en cause, l'habilitation de son auteur l'est.
 */
public class ChampDExerciceNonAutorise extends AccesRefuse {

    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public ChampDExerciceNonAutorise(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
