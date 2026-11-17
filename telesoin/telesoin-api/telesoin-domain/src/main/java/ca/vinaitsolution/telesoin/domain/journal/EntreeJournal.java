package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Trace d'un acte : qui, quoi, quand, sur quel usager, depuis quel établissement.
 *
 * <p>Fait en écriture seule (décision AD-12). Aucun compteur n'est incrémenté : l'agrégation a lieu à
 * la lecture. C'est plus coûteux à interroger, mais c'est ce qui permet de <strong>recalculer</strong>
 * les indicateurs si l'équipe d'évaluation change la définition de l'intervenant actif — un compteur
 * pré-agrégé ne saurait pas revenir en arrière, et la réponse à la question 9 promet explicitement ce
 * recalcul rétroactif.
 */
public record EntreeJournal(
        UUID identifiant,
        IdentifiantEtablissement etablissement,
        String auteur,
        Set<Role> rolesDeLAuteur,
        ActeJournalise acte,
        IdentifiantUsager usagerConcerne,
        Instant survenuA,
        long dureeMillisecondes,
        boolean reussi) {

    public EntreeJournal {
        if (identifiant == null) {
            throw new RegleMetierViolee("L'identifiant de l'entrée de journal est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("Une entrée de journal porte toujours son établissement.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("Une entrée de journal porte toujours son auteur.");
        }
        if (acte == null || survenuA == null) {
            throw new RegleMetierViolee("L'acte et son horodatage sont obligatoires.");
        }
        rolesDeLAuteur = rolesDeLAuteur == null ? Set.of() : Set.copyOf(rolesDeLAuteur);
    }

    public static EntreeJournal de(IdentifiantEtablissement etablissement, String auteur,
                                   Set<Role> roles, ActeJournalise acte, IdentifiantUsager usager,
                                   Instant survenuA, long dureeMillisecondes, boolean reussi) {
        return new EntreeJournal(UUID.randomUUID(), etablissement, auteur, roles, acte, usager,
                survenuA, dureeMillisecondes, reussi);
    }

    public Optional<IdentifiantUsager> usagerEventuel() {
        return Optional.ofNullable(usagerConcerne);
    }

    /** Un acte compte pour l'activité clinique s'il est clinique et s'il a abouti. */
    public boolean compteCommeActiviteClinique() {
        return acte.estClinique() && reussi;
    }
}
