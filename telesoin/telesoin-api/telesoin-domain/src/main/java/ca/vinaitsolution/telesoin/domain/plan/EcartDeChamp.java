package ca.vinaitsolution.telesoin.domain.plan;

import java.util.Map;

/**
 * Un champ d'un élément du plan qui diffère entre deux versions, valeur avant et après en clair
 * (critère 4.11).
 *
 * @param champ clé du champ (voir {@link #LIBELLES})
 * @param avant valeur dans la version la plus ancienne, {@code null} si le champ était vide
 * @param apres valeur dans la version la plus récente, {@code null} si le champ a été vidé
 */
public record EcartDeChamp(String champ, String avant, String apres) {

    public static final String PROBLEMATIQUE = "problematique";
    public static final String PROBLEME_DE_SANTE = "problemeDeSante";
    public static final String OBJECTIF = "objectif";
    public static final String MOYENS = "moyens";
    public static final String RESPONSABLES = "responsables";
    public static final String ECHEANCE = "echeance";
    public static final String RESULTAT_ATTENDU = "resultatAttendu";
    public static final String RESULTAT_ATTEINT = "resultatAtteint";
    public static final String ETAT = "etat";
    public static final String MOTIF_DE_CESSATION = "motifDeCessation";

    /** Libellé de chaque champ, tel que la comparaison le présente. */
    public static final Map<String, String> LIBELLES = Map.of(
            PROBLEMATIQUE, "Problématique", PROBLEME_DE_SANTE, "Problème du dossier", OBJECTIF, "Objectif",
            MOYENS, "Moyens et interventions", RESPONSABLES, "Responsables", ECHEANCE, "Échéance",
            RESULTAT_ATTENDU, "Résultat attendu", RESULTAT_ATTEINT, "Résultat atteint", ETAT, "État",
            MOTIF_DE_CESSATION, "Motif de cessation");

    /** Le libellé du champ. */
    public String libelle() {
        return LIBELLES.get(champ);
    }
}
