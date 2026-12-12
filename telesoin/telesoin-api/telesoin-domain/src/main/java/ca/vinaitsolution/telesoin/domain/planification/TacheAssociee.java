package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une tâche de suivi ouverte de l'usager d'un rendez-vous, telle que le relevé des horaires la reprend (critère 17.6;
 * ADR-0230) : ce qui reste à faire chez lui, à quelle échéance, par qui.
 *
 * @param etat       l'état de la tâche dans son cycle (À faire, En cours…), en clair
 * @param assigneeA  l'intervenant qui la porte, s'il est nommé; sinon, c'est l'équipe
 */
public record TacheAssociee(UUID identifiant, IdentifiantUsager usager, String libelle, Instant echeance, String etat,
                            Optional<String> assigneeA) {

    public TacheAssociee {
        if (identifiant == null || usager == null || libelle == null || echeance == null || etat == null) {
            throw new RegleMetierViolee("refus.domaine.planification.tache-releve-complete",
                    "Une tâche relevée a son identifiant, son usager, son libellé, son échéance et son état.");
        }
        assigneeA = assigneeA == null ? Optional.empty() : assigneeA;
    }
}
