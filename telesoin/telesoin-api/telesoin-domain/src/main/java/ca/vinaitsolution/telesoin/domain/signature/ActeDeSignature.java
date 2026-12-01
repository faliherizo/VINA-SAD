package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un acte de signature, en ajout seul (ADR-0041) : l'étape, son issue, qui l'a fait, quand, et pour un
 * refus, pourquoi.
 */
public record ActeDeSignature(UUID identifiant, Etape etape, Issue issue, Signataire signataire, Instant le,
                              Optional<String> motif) {

    public static final int LONGUEUR_DU_MOTIF = 1000;

    public ActeDeSignature {
        Objects.requireNonNull(identifiant, "identifiant");
        if (etape == null || issue == null || signataire == null || le == null) {
            throw new RegleMetierViolee("refus.domaine.signature.acte-signature-porte-etape-issue-signataire-instant",
                    "Un acte de signature porte son étape, son issue, son signataire et son instant.");
        }
        motif = Objects.requireNonNullElse(motif, Optional.<String>empty()).map(String::strip)
                .filter(texte -> !texte.isEmpty());
        if (issue == Issue.REFUSEE && motif.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.signature.refus-motive-dites-qui-empeche-cosigner-approuver",
                    "Un refus se motive : dites ce qui empêche de cosigner ou d'approuver.");
        }
        if (motif.isPresent() && motif.get().length() > LONGUEUR_DU_MOTIF) {
            throw new RegleMetierViolee("refus.domaine.signature.motif-compte-plus-caracteres",
                    "Un motif compte au plus {{longueurDuMotif}} caractères.",
                    ParametreDeRefus.texte("longueurDuMotif", String.valueOf(LONGUEUR_DU_MOTIF)));
        }
        if (etape == Etape.SIGNATURE && issue == Issue.REFUSEE) {
            throw new RegleMetierViolee("refus.domaine.signature.auteur-refuse-propre-signature-signe",
                    "L'auteur ne refuse pas sa propre signature : il ne signe pas.");
        }
    }

    public boolean estAccordee() {
        return issue == Issue.ACCORDEE;
    }
}
