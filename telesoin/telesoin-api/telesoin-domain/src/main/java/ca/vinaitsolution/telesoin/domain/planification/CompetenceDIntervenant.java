package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Une compétence ou qualification reconnue à un intervenant (critère 5.3, ADR-0040), tirée du référentiel
 * « competence » de l'établissement.
 *
 * <p>Elle est attribuée par qui gère la planification, jamais par l'intervenant lui-même : comme le
 * profil ne décide d'aucun accès (ADR-0007), une compétence qu'on se donnerait soi-même ne suffirait pas à
 * lever un conflit d'assignation.
 *
 * <p>Elle porte une date de validité facultative (US-582, ADR-0185) : permis d'exercice, RCR, PDSB, formation. La
 * date est <strong>incluse</strong> et se lit au jour de l'occurrence; sans date, la compétence ne s'échoit pas. Une
 * compétence reconnue déjà échue est acceptée — elle se signalera à l'assignation et au relevé des échéances —
 * plutôt que refusée : rien n'est imposé en silence.
 *
 * @param valideJusquau dernier jour de validité, au calendrier de l'établissement; vide : sans échéance
 */
public record CompetenceDIntervenant(IdentifiantEtablissement etablissement, String intervenant,
                                     IdentifiantValeur competence, String attribueePar, Instant attribueeA,
                                     Optional<LocalDate> valideJusquau) {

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
        valideJusquau = valideJusquau == null ? Optional.empty() : valideJusquau;
    }

    /** Une compétence sans échéance. */
    public CompetenceDIntervenant(IdentifiantEtablissement etablissement, String intervenant,
                                  IdentifiantValeur competence, String attribueePar, Instant attribueeA) {
        this(etablissement, intervenant, competence, attribueePar, attribueeA, Optional.empty());
    }

    /** Vrai si elle qualifie ce jour-là : sans échéance, ou valide jusqu'à ce jour compris. */
    public boolean estValideLe(LocalDate jour) {
        return valideJusquau.map(date -> !jour.isAfter(date)).orElse(true);
    }
}
