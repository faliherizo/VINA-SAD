package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Une ligne de l'historique d'une tâche (DYN-08) : d'où elle est partie, où elle est arrivée, par
 * quelle transition de quelle version du cycle, qui l'a voulu, quand, et pourquoi.
 *
 * <p>Le motif est conservé sur <em>chaque</em> ligne. Jusqu'ici, seul celui de la clôture restait
 * sur la tâche; celui d'une étape intermédiaire (« Renvoyer à l'infirmière : dosage à revoir »)
 * n'existait qu'au journal d'utilisation, qui consigne l'acte sans son texte.
 *
 * <p>La ligne d'<strong>origine</strong> n'a ni état de départ ni transition : elle dit dans quel
 * état la tâche a été ouverte, par qui et quand. Une ligne immuable, conservée en ajout seul.
 *
 * @param de         code de l'état de départ; absent pour la ligne d'origine
 * @param vers       code de l'état d'arrivée
 * @param transition code de la transition empruntée; absent pour la ligne d'origine
 */
public record TransitionDeTache(UUID identifiant, String de, String vers, String transition,
                                int versionDuCycle, String auteur, Instant survenueA, String motif) {

    static final int MOTIF_MAXIMAL = 512;

    public TransitionDeTache {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(survenueA, "survenueA");
        if (vers == null || vers.isBlank() || versionDuCycle < 1) {
            throw new RegleMetierViolee("Une ligne d'historique dit où la tâche est arrivée, sous quelle version.");
        }
        if ((de == null) != (transition == null)) {
            throw new RegleMetierViolee("Seule l'ouverture d'une tâche n'a ni état de départ ni transition.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("Chaque pas d'une tâche est imputable.");
        }
        motif = motif == null || motif.isBlank() ? null : motif.strip();
        // Même borne que le motif de clôture : un motif refusé ici l'est avant que la tâche ne bouge,
        // plutôt qu'à l'écriture, par une erreur de base que personne ne saurait lire.
        if (motif != null && motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("Un motif tient en %d caractères.".formatted(MOTIF_MAXIMAL));
        }
    }

    /** L'ouverture : la tâche naît dans l'état initial de sa version, sans transition ni motif. */
    public static TransitionDeTache origine(String etatInitial, int versionDuCycle, String auteur,
                                            Instant survenueA) {
        return new TransitionDeTache(UUID.randomUUID(), null, etatInitial, null, versionDuCycle, auteur,
                survenueA, null);
    }

    public boolean estOrigine() {
        return transition == null;
    }
}
