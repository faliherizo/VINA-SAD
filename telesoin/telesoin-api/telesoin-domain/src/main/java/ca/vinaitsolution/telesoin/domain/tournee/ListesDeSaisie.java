package ca.vinaitsolution.telesoin.domain.tournee;

import java.util.List;

/**
 * Les listes dont la saisie hors ligne a besoin, emportées avec le paquet (critère 6.8 du Devis, ADR-0050) :
 * les statuts de réalisation et les motifs de non-réalisation actifs (ADR-0043), et les types de note que la
 * personne peut consigner selon ses champs d'exercice (ADR-0039). Sans elles, l'appareil ne pourrait proposer
 * que des identifiants.
 *
 * <p>Critère 7.1 (US-620) : les services offerts et les tâches réalisées actifs voyagent aussi, pour que la
 * confirmation sur l'appareil dise, comme à l'écran web, le service rendu et les tâches faites.
 *
 * <p>Addenda 3, Q19 (US-623, ADR-0233) : les modes de réalisation actifs voyagent aussi, pour que la confirmation
 * hors ligne dise comment le service a eu lieu — en présence, par téléphone, en visioconférence…
 *
 * @param services les services que la confirmation peut nommer à la place du service planifié
 * @param taches   les tâches réalisées que la confirmation peut cocher
 * @param modes    les modes de réalisation que la confirmation peut nommer
 */
public record ListesDeSaisie(List<Choix> statuts, List<Choix> motifs, List<Choix> typesDeNote, List<Choix> services,
                             List<Choix> taches, List<Choix> modes) {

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
        services = services == null ? List.of() : List.copyOf(services);
        taches = taches == null ? List.of() : List.copyOf(taches);
        modes = modes == null ? List.of() : List.copyOf(modes);
    }

    /** Les listes sans modes de réalisation : la confirmation le laisse alors non précisé. */
    public ListesDeSaisie(List<Choix> statuts, List<Choix> motifs, List<Choix> typesDeNote, List<Choix> services,
                          List<Choix> taches) {
        this(statuts, motifs, typesDeNote, services, taches, List.of());
    }

    /** Les listes sans services ni tâches : la confirmation garde alors ceux du planifié. */
    public ListesDeSaisie(List<Choix> statuts, List<Choix> motifs, List<Choix> typesDeNote) {
        this(statuts, motifs, typesDeNote, List.of(), List.of());
    }
}
