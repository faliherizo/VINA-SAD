package ca.vinaitsolution.telesoin.domain.signature;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Ce que le fournisseur atteste d'un sceau, pour une empreinte recalculée (critère 4.8, ADR-0093).
 *
 * @param valide vrai si la signature est intacte et porte sur cette empreinte; faux si le contenu a changé
 * @param signataire le titulaire du certificat qui a scellé (sujet X.509), quand le fournisseur en a un
 * @param horodatage l'instant attesté par l'autorité d'horodatage, quand la signature en porte un
 * @param niveau le niveau de signature reconnu (par exemple CAdES-B-T), quand le fournisseur le nomme
 */
public record VerificationDuSceau(boolean valide, Optional<String> signataire, Optional<Instant> horodatage,
                                  Optional<String> niveau) {

    public VerificationDuSceau {
        signataire = Objects.requireNonNullElse(signataire, Optional.<String>empty());
        horodatage = Objects.requireNonNullElse(horodatage, Optional.<Instant>empty());
        niveau = Objects.requireNonNullElse(niveau, Optional.<String>empty());
    }
}
