package ca.vinaitsolution.telesoin.domain.exercice;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

/**
 * Une attribution d'un champ d'exercice à un compte, ou son retrait (Devis 4.1).
 *
 * <p>Registre en ajout seul, comme celui des rôles (FONC-T05) : il répond à « quel champ d'exercice
 * cette personne détenait-elle le jour où elle a consigné cette note? ». Un retrait ne réécrit pas
 * l'attribution, il la suit.
 *
 * @param attribution vrai pour une attribution, faux pour un retrait
 * @param signature   l'administrateur qui l'a inscrit, et quand
 */
public record MouvementDExercice(IdentifiantEtablissement etablissement, String compte, IdentifiantValeur champ,
                                 boolean attribution, SignatureDeVersion signature) {

    private static final int COMPTE_MAXIMAL = 128;

    public MouvementDExercice {
        if (etablissement == null || champ == null || signature == null) {
            throw new RegleMetierViolee("refus.domaine.exercice.mouvement-champ-exercice-porte-etablissement-champ-signature",
                    "Un mouvement de champ d'exercice porte son établissement, son champ et sa signature.");
        }
        if (compte == null || compte.isBlank() || compte.strip().length() > COMPTE_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.exercice.mouvement-champ-exercice-designe-compte-128-caracteres",
                    "Un mouvement de champ d'exercice désigne un compte (128 caractères au plus).");
        }
        compte = compte.strip();
    }
}
