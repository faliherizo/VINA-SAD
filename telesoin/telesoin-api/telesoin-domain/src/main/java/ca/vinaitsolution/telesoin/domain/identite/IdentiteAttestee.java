package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Ce qu'un jeton d'identité validé atteste — et rien de plus (devis 18.2).
 *
 * <p>Ni nom, ni courriel, ni groupe : l'identifiant suffit à retrouver le compte, et les
 * habilitations viennent du compte, jamais du jeton.
 *
 * @param authentifieeA instant de l'authentification chez le fournisseur ({@code auth_time}), s'il
 *                      le dit
 * @param mfaAttestee   le jeton atteste une authentification multifacteur
 */
public record IdentiteAttestee(String identifiant, Instant authentifieeA, boolean mfaAttestee) {

    public IdentiteAttestee {
        if (identifiant == null || identifiant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.identite-attestee-porte-identifiant",
                    "Une identité attestée porte un identifiant.");
        }
        identifiant = identifiant.strip().toLowerCase();
    }

    public Optional<Instant> instantDAuthentification() {
        return Optional.ofNullable(authentifieeA);
    }
}
