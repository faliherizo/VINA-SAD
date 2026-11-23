package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un changement de situation signalé par un système source autorisé (critère 5.4, ADR-0063) : une hospitalisation,
 * un hébergement, un décès ou un retour à domicile, rapproché d'un usager par son identifiant source. C'est une alerte
 * à l'équipe, non une décision : la suspension est proposée, jamais faite d'office. Il se décide une seule fois —
 * suspendre (la suspension est nommée) ou écarter, avec un motif —, et reste au dossier avec le message qui l'a dit.
 */
public record ChangementDeSituation(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                    NatureDeSituation nature, Instant survenue, Signalement signalement,
                                    Optional<Decision> decision) {

    public static final int MOTIF_MAXIMUM = 500;

    /** D'où vient l'alerte : le message au journal, sa source (MSH-3) et l'instant où elle est arrivée. */
    public record Signalement(UUID message, String source, Instant le) {

        public Signalement {
            if (message == null || source == null || source.isBlank() || le == null) {
                throw new RegleMetierViolee("Un changement de situation nomme le message et la source qui l'ont dit.");
            }
        }
    }

    /** L'issue retenue par l'équipe. */
    public enum Issue {
        SUSPENDU,
        ECARTE
    }

    /** La décision : l'issue, la suspension faite s'il y a lieu, le motif, qui et quand. */
    public record Decision(Issue issue, Optional<UUID> suspension, String motif, String par, Instant le) {

        public Decision {
            if (issue == null || par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("Une décision a une issue, un auteur et un instant.");
            }
            suspension = suspension == null ? Optional.empty() : suspension;
            motif = motif == null ? "" : motif.strip();
            if (issue == Issue.SUSPENDU && suspension.isEmpty()) {
                throw new RegleMetierViolee("Suspendre nomme la suspension faite.");
            }
            if (issue == Issue.ECARTE && motif.isEmpty()) {
                throw new RegleMetierViolee("Écarter un changement de situation exige un motif.");
            }
            if (motif.length() > MOTIF_MAXIMUM) {
                throw new RegleMetierViolee("Le motif tient en 500 caractères.");
            }
        }
    }

    public ChangementDeSituation {
        if (identifiant == null || etablissement == null || usager == null || nature == null || survenue == null
                || signalement == null) {
            throw new RegleMetierViolee("Un changement de situation vise un usager, a une nature, une date et une "
                    + "source.");
        }
        decision = decision == null ? Optional.empty() : decision;
    }

    public boolean estADecider() {
        return decision.isEmpty();
    }

    /** Le changement décidé; une seconde décision est refusée. */
    public ChangementDeSituation decider(Decision retenue) {
        if (!estADecider()) {
            throw new RegleMetierViolee("Ce changement de situation a déjà été traité.");
        }
        return new ChangementDeSituation(identifiant, etablissement, usager, nature, survenue, signalement,
                Optional.of(retenue));
    }
}
