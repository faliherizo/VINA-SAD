package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un fait reçu d'I-CLSC, rapproché d'un usager et proposé à l'équipe (critère 19.8, ADR-0112) : elle l'accepte — il
 * est pris en compte, et un identifiant I-CLSC est porté à la fiche — ou l'écarte avec un motif. Une seule fois.
 *
 * @param lot le message du journal d'interface qui l'a apporté
 */
public record FaitICLSCPropose(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                               FaitRecuDICLSC fait, UUID lot, Instant recuLe, Optional<Decision> decision) {

    public static final int MOTIF_MAXIMUM = 500;

    /** L'issue retenue par l'équipe. */
    public enum Issue {
        ACCEPTE,
        ECARTE
    }

    /** La décision : l'issue, le motif (exigé pour écarter), qui et quand. */
    public record Decision(Issue issue, String motif, String par, Instant le) {

        public Decision {
            motif = motif == null ? "" : motif.strip();
            if (issue == null || par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.interfacage.decision-issue-auteur-instant",
                        "Une décision a une issue, un auteur et un instant.");
            }
            if (issue == Issue.ECARTE && motif.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.interfacage.ecarter-fait-recu-i-clsc-exige-motif",
                        "Écarter un fait reçu d'I-CLSC exige un motif.");
            }
            if (motif.length() > MOTIF_MAXIMUM) {
                throw new RegleMetierViolee("refus.domaine.interfacage.motif-tient-500-caracteres",
                        "Le motif tient en 500 caractères.");
            }
        }
    }

    public FaitICLSCPropose {
        if (identifiant == null || etablissement == null || usager == null || fait == null || lot == null
                || recuLe == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.fait-propose-vise-usager-nomme-lot-qui",
                    "Un fait proposé vise un usager et nomme le lot qui l'a apporté.");
        }
        decision = decision == null ? Optional.empty() : decision;
    }

    public boolean estADecider() {
        return decision.isEmpty();
    }

    /** Le fait décidé; une seconde décision est refusée. */
    public FaitICLSCPropose decider(Decision retenue) {
        if (!estADecider()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.fait-recu-i-clsc-deja-ete-traite",
                    "Ce fait reçu d'I-CLSC a déjà été traité.");
        }
        return new FaitICLSCPropose(identifiant, etablissement, usager, fait, lot, recuLe, Optional.of(retenue));
    }
}
