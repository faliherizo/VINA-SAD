package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Le déplacement d'une occurrence, tel qu'il se consigne (critères 5.3, 5.5 et 5.8, ADR-0040, ADR-0184) : la période
 * quittée et la nouvelle, qui l'a décidé, quand, et les conflits que ses participants y rencontraient, acceptés ou
 * levés par dérogation avec leur gravité et le motif qui les justifie.
 *
 * <p>C'est au déplacement la trace que {@link Participant} est à l'assignation : le journal nomme les conflits sans le
 * motif — texte libre, qui peut citer l'usager —, et le motif se garde ici, en ajout seul. Comme à l'assignation, le
 * motif est obligatoire dès qu'un conflit est accepté, et oublié s'il n'y en a aucun.
 *
 * @param de               la période que l'occurrence quitte
 * @param vers             sa nouvelle période
 * @param conflitsAcceptes les conflits relevés pour ses participants et acceptés, dans l'ordre du contrôle
 */
public record Deplacement(Intervalle de, Intervalle vers, String deplacePar, Instant deplaceA,
                          String motifDAcceptation, List<Conflit> conflitsAcceptes) {

    public Deplacement {
        if (de == null || vers == null) {
            throw new RegleMetierViolee("refus.domaine.planification.deplacement-nomme-periode-quittee-nouvelle",
                    "Un déplacement nomme la période quittée et la nouvelle.");
        }
        if (deplacePar == null || deplacePar.isBlank() || deplaceA == null) {
            throw new RegleMetierViolee("refus.domaine.planification.deplacement-nomme-son-auteur-sa-date",
                    "Un déplacement nomme son auteur et sa date.");
        }
        conflitsAcceptes = conflitsAcceptes == null ? List.of() : List.copyOf(conflitsAcceptes);
        motifDAcceptation = MotifDAcceptation.retenu(motifDAcceptation, conflitsAcceptes);
    }

    /** Vrai si le déplacement a levé un conflit bloquant (US-585) : une dérogation, décidée par un profil autorisé. */
    public boolean estUneDerogation() {
        return conflitsAcceptes.stream().anyMatch(Conflit::estBloquant);
    }
}
