package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un écart ou un événement nécessitant un suivi, signalé par le partenaire sur un mandat (critère 8.5,
 * ADR-0047). Sa nature est une valeur du référentiel {@code nature-de-signalement-partenaire}. L'équipe qui
 * suit le mandat le prend en charge une fois, en disant la suite qu'elle y donne.
 */
public record Signalement(UUID identifiant, UUID mandat, IdentifiantValeur nature, String description,
                          String signalePar, Instant signaleLe, Optional<PriseEnCharge> priseEnCharge) {

    static final int TEXTE_MAXIMAL = 2000;

    /** La prise en charge par l'établissement : qui, quand, et quelle suite. */
    public record PriseEnCharge(String par, Instant le, String suite) {

        public PriseEnCharge {
            suite = Coordonnees.nettoyer(suite, TEXTE_MAXIMAL, "La suite donnée");
            if (par == null || par.isBlank() || le == null || suite == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.prise-charge-dit-faite-quand-quelle-suite-donne",
                        "Une prise en charge dit qui l'a faite, quand et quelle suite elle donne.");
            }
        }
    }

    public Signalement {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(mandat, "mandat");
        priseEnCharge = priseEnCharge == null ? Optional.empty() : priseEnCharge;
        description = Coordonnees.nettoyer(description, TEXTE_MAXIMAL, "La description du signalement");
        if (nature == null || description == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.signalement-nature-description",
                    "Un signalement a une nature et une description.");
        }
        if (signalePar == null || signalePar.isBlank() || signaleLe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.signalement-imputable-date",
                    "Un signalement est imputable et daté.");
        }
    }

    public boolean estPrisEnCharge() {
        return priseEnCharge.isPresent();
    }

    /** Prend le signalement en charge, une fois. */
    public Signalement prendreEnCharge(PriseEnCharge laPrise) {
        Objects.requireNonNull(laPrise, "priseEnCharge");
        if (estPrisEnCharge()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.signalement-deja-pris-charge",
                    "Ce signalement est déjà pris en charge.");
        }
        return new Signalement(identifiant, mandat, nature, description, signalePar, signaleLe, Optional.of(laPrise));
    }
}
