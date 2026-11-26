package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;

/**
 * Une compétence ou qualification reconnue à un intervenant (critère 5.3, ADR-0040), tirée du référentiel
 * « competence » de l'établissement.
 *
 * <p>Elle est attribuée par qui gère la planification, jamais par l'intervenant lui-même : comme le
 * profil ne décide d'aucun accès (ADR-0007), une compétence qu'on se donnerait soi-même ne suffirait pas à
 * lever un conflit d'assignation.
 */
public record CompetenceDIntervenant(IdentifiantEtablissement etablissement, String intervenant,
                                     IdentifiantValeur competence, String attribueePar, Instant attribueeA) {

    public CompetenceDIntervenant {
        if (etablissement == null || intervenant == null || intervenant.isBlank() || competence == null) {
            throw new RegleMetierViolee("refus.domaine.planification.competence-reconnue-nomme-son-intervenant-sa",
                    "Une compétence reconnue nomme son intervenant et sa compétence.");
        }
        if (attribueePar == null || attribueePar.isBlank() || attribueeA == null) {
            throw new RegleMetierViolee("refus.domaine.planification.competence-reconnue-nomme-attribuee-quand",
                    "Une compétence reconnue nomme qui l'a attribuée et quand.");
        }
        intervenant = intervenant.strip();
    }
}
