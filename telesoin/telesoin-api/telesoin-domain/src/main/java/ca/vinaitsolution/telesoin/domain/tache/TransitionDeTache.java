package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Une ligne de l'historique d'une tâche (DYN-08) : d'où elle est partie, où elle est arrivée, par
 * quelle transition de quelle version du cycle, qui l'a voulu, quand, et pourquoi.
 *
 * <p>Le motif est conservé sur <em>chaque</em> ligne. Jusqu'ici, seul celui de la clôture restait
 * sur la tâche; celui d'une étape intermédiaire (« Renvoyer à l'infirmière : dosage à revoir »)
 * n'existait qu'au journal d'utilisation, qui consigne l'acte sans son texte.
 *
 * <p>Trois natures de ligne, toutes immuables et conservées en ajout seul :
 *
 * <ul>
 *   <li>l'<strong>ouverture</strong>, sans état de départ ni transition : dans quel état la tâche a
 *       été ouverte, par qui et quand ;</li>
 *   <li>la <strong>transition</strong> du cycle de vie, d'un état à un autre ;</li>
 *   <li>la <strong>réassignation</strong> (Devis 2.7 et 5.5), qui change le porteur et non l'état :
 *       elle part de l'état courant et y reste, sans transition, et dit à qui la tâche était confiée
 *       et à qui elle l'est désormais. Elle vit dans le même historique que les transitions parce
 *       que c'est là que se relit la suite d'une tâche : une tâche passée de main en main pendant une
 *       absence doit se lire d'un trait, et non en recoupant deux registres.</li>
 * </ul>
 *
 * @param de            code de l'état de départ; absent pour la ligne d'origine
 * @param vers          code de l'état d'arrivée
 * @param transition    code de la transition empruntée; absent pour l'origine et la réassignation
 * @param reassignation le changement de porteur; présent pour la seule réassignation
 * @param realisation   la note de réalisation (Devis 5.7, ADR-0052); présente sur la seule transition
 *                      qui achève la tâche
 */
public record TransitionDeTache(UUID identifiant, String de, String vers, String transition,
                                int versionDuCycle, String auteur, Instant survenueA, String motif,
                                ChangementDePorteur reassignation, NoteDeRealisation realisation) {

    static final int MOTIF_MAXIMAL = 512;

    public TransitionDeTache {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(survenueA, "survenueA");
        if (vers == null || vers.isBlank() || versionDuCycle < 1) {
            throw new RegleMetierViolee("refus.domaine.tache.ligne-historique-dit-tache-arrivee-sous-quelle",
                    "Une ligne d'historique dit où la tâche est arrivée, sous quelle version.");
        }
        exigerUneNatureCoherente(de, vers, transition, reassignation);
        // Une réassignation n'a jamais de transition (contrôlé ci-dessus) : l'absence de transition suffit.
        if (realisation != null && transition == null) {
            throw new RegleMetierViolee("refus.domaine.tache.seule-transition-cycle-porte-note-realisation",
                    "Seule une transition du cycle porte une note de réalisation.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tache.chaque-tache-imputable",
                    "Chaque pas d'une tâche est imputable.");
        }
        motif = motif == null || motif.isBlank() ? null : motif.strip();
        // Même borne que le motif de clôture : un motif refusé ici l'est avant que la tâche ne bouge,
        // plutôt qu'à l'écriture, par une erreur de base que personne ne saurait lire.
        if (motif != null && motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.tache.motif-tient-caracteres",
                    "Un motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
    }

    /** Un pas du cycle de vie, ou l'ouverture : aucune réassignation. */
    public TransitionDeTache(UUID identifiant, String de, String vers, String transition, int versionDuCycle,
                             String auteur, Instant survenueA, String motif) {
        this(identifiant, de, vers, transition, versionDuCycle, auteur, survenueA, motif, null, null);
    }

    /** Une réassignation, ou un pas sans note de réalisation. */
    public TransitionDeTache(UUID identifiant, String de, String vers, String transition, int versionDuCycle,
                             String auteur, Instant survenueA, String motif, ChangementDePorteur reassignation) {
        this(identifiant, de, vers, transition, versionDuCycle, auteur, survenueA, motif, reassignation, null);
    }

    private static void exigerUneNatureCoherente(String de, String vers, String transition,
                                                 ChangementDePorteur reassignation) {
        if (reassignation == null && (de == null) != (transition == null)) {
            throw new RegleMetierViolee("refus.domaine.tache.seule-ouverture-tache-ni-etat-depart-ni",
                    "Seule l'ouverture d'une tâche n'a ni état de départ ni transition.");
        }
        if (reassignation != null && (transition != null || !vers.equals(de))) {
            throw new RegleMetierViolee(
                    "refus.domaine.tache.reassignation-change-porteur-non-etat-reste-etat", "Une réassignation change le porteur, non l'état : elle reste dans l'état courant, sans transition.");
        }
    }

    /**
     * Qui portait la tâche, et qui la porte désormais. Un intervenant absent signifie que la tâche
     * revient à son équipe seule — l'équipe, elle, ne change pas à la réassignation.
     */
    public record ChangementDePorteur(String intervenantAvant, String intervenantApres) {

        public ChangementDePorteur {
            intervenantAvant = intervenantAvant == null || intervenantAvant.isBlank() ? null : intervenantAvant.strip();
            intervenantApres = intervenantApres == null || intervenantApres.isBlank() ? null : intervenantApres.strip();
            if (Objects.equals(intervenantAvant, intervenantApres)) {
                throw new RegleMetierViolee("refus.domaine.tache.tache-deja-confiee-porteur-rien-reassigne",
                        "La tâche est déjà confiée à ce porteur : rien n'est réassigné.");
            }
        }
    }

    /** L'ouverture : la tâche naît dans l'état initial de sa version, sans transition ni motif. */
    public static TransitionDeTache origine(String etatInitial, int versionDuCycle, String auteur,
                                            Instant survenueA) {
        return new TransitionDeTache(UUID.randomUUID(), null, etatInitial, null, versionDuCycle, auteur,
                survenueA, null);
    }

    public boolean estOrigine() {
        return de == null;
    }

    public boolean estReassignation() {
        return reassignation != null;
    }

    /** La note de réalisation, présente sur la seule transition qui a achevé la tâche (Devis 5.7). */
    public Optional<NoteDeRealisation> noteDeRealisation() {
        return Optional.ofNullable(realisation);
    }
}
