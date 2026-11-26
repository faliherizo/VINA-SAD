package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;

/**
 * La preuve d'une signature personnelle, conservée en ajout seul avec l'acte qu'elle fonde (ADR-0126) : l'enveloppe
 * du fournisseur, son identifiant du signataire, le niveau exigé, la preuve d'authentification que Télésoin a attestée
 * ({@code amr}, {@code auth_time}) et l'instant de la signature. Le CMS horodaté de l'empreinte est le sceau de l'acte
 * ({@link SceauElectronique}), conservé à côté.
 */
public record PreuveDeSignaturePersonnelle(String fournisseur, EnveloppeDeSignature enveloppe, String signataire,
                                           NiveauDeSignature niveau, PreuveDAuthentification authentification,
                                           Instant signeeLe) {

    public PreuveDeSignaturePersonnelle {
        Objects.requireNonNull(fournisseur, "fournisseur");
        Objects.requireNonNull(enveloppe, "enveloppe");
        Objects.requireNonNull(niveau, "niveau");
        Objects.requireNonNull(authentification, "authentification");
        Objects.requireNonNull(signeeLe, "signeeLe");
        if (signataire == null || signataire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.signature.preuve-sans-signataire",
                    "La preuve nomme le signataire chez le fournisseur.");
        }
    }
}
