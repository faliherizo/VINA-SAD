package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.Optional;

/**
 * Qui a fait un acte de signature, figé tel qu'il était à cet instant (ADR-0041) : un nom ou un rôle
 * changé plus tard ne réécrit pas ce qui a été signé.
 *
 * @param qualite    rôle exercé : pour la signature de l'auteur, tous ses rôles; pour une cosignature ou
 *                   une approbation, le rôle exigé par la règle
 * @param profession profession déclarée au profil, si elle l'est
 */
public record Signataire(String identifiant, String nom, Intervenant.Role qualite, Optional<String> profession) {

    public Signataire {
        if (identifiant == null || identifiant.isBlank() || nom == null || nom.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.signature.signataire-porte-identifiant-nom",
                    "Un signataire porte son identifiant et son nom.");
        }
        Objects.requireNonNull(qualite, "qualité");
        profession = Objects.requireNonNullElse(profession, Optional.<String>empty());
    }
}
