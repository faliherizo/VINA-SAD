package ca.vinaitsolution.telesoin.domain.tournee;

import java.util.List;

/**
 * Les listes dont la saisie hors ligne a besoin, emportées avec le paquet (critère 6.8 du Devis, ADR-0050) :
 * les statuts de réalisation et les motifs de non-réalisation actifs (ADR-0043), et les types de note que la
 * personne peut consigner selon ses champs d'exercice (ADR-0039). Sans elles, l'appareil ne pourrait proposer
 * que des identifiants.
 */
public record ListesDeSaisie(List<Choix> statuts, List<Choix> motifs, List<Choix> typesDeNote) {

    /**
     * Une valeur proposée.
     *
     * @param nature           pour un statut, sa nature (REALISE, NON_REALISE…), qui dit si la période est exigée
     * @param precisionExigee  pour un motif, s'il exige une précision
     */
    public record Choix(String id, String libelle, String nature, boolean precisionExigee) {
    }

    public ListesDeSaisie {
        statuts = statuts == null ? List.of() : List.copyOf(statuts);
        motifs = motifs == null ? List.of() : List.copyOf(motifs);
        typesDeNote = typesDeNote == null ? List.of() : List.copyOf(typesDeNote);
    }
}
