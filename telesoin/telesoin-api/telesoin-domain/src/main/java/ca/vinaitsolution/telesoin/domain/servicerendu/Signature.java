package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Qui affirme une version d'un service rendu, quand, par quel mécanisme (critère 7.6), d'après quelle
 * pièce quand le mécanisme l'exige, et avec quelle preuve quand le mécanisme en produit une (ADR-0103).
 */
public record Signature(String auteur, Instant le, ModeDeConfirmation mode, Optional<String> provenance,
                        Optional<PreuveDeConfirmation> preuve) {

    static final int PROVENANCE_MAXIMALE = 500;

    public Signature {
        if (auteur == null || auteur.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.confirmation-nomme-son-auteur-sa-date",
                    "Une confirmation nomme son auteur et sa date.");
        }
        if (mode == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.choisissez-mecanisme-confirmation",
                    "Choisissez le mécanisme de confirmation.");
        }
        provenance = provenance == null ? Optional.empty()
                : provenance.map(String::strip).filter(texte -> !texte.isEmpty());
        if (mode.exigeUneProvenance() && provenance.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.saisie-posteriori-cite-sa-provenance-feuille",
                    "Une saisie a posteriori cite sa provenance : feuille de route, appel de "
                    + "l'intervenant…");
        }
        if (provenance.map(String::length).orElse(0) > PROVENANCE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.provenance-tient-caracteres",
                    "La provenance tient en {{provenanceMaximale}} caractères.",
                    ParametreDeRefus.texte("provenanceMaximale", String.valueOf(PROVENANCE_MAXIMALE)));
        }
        preuve = Objects.requireNonNullElse(preuve, Optional.<PreuveDeConfirmation>empty());
        exigerLaPreuve(mode, preuve, le);
    }

    /** Une signature par un mécanisme qui ne produit pas de preuve. */
    public Signature(String auteur, Instant le, ModeDeConfirmation mode, Optional<String> provenance) {
        this(auteur, le, mode, provenance, Optional.empty());
    }

    private static void exigerLaPreuve(ModeDeConfirmation mode, Optional<PreuveDeConfirmation> preuve, Instant le) {
        if (mode.exigeUnePreuve() && preuve.map(PreuveDeConfirmation::mode).filter(mode::equals).isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.mecanisme-confirmation-exige-sa-preuve-signature",
                    "Ce mécanisme de confirmation exige sa preuve : signature de l'usager, "
                    + "position ou appel, selon le cas.");
        }
        if (!mode.exigeUnePreuve() && preuve.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.mecanisme-confirmation-porte-preuve",
                    "Ce mécanisme de confirmation ne porte pas de preuve.");
        }
        if (preuve.filter(AppelDeConfirmation.class::isInstance).map(AppelDeConfirmation.class::cast)
                .filter(appel -> appel.appeleLe().isAfter(le)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.appel-confirmation-eu-lieu-avant-etre-consigne",
                    "Un appel de confirmation a eu lieu avant d'être consigné.");
        }
    }
}
