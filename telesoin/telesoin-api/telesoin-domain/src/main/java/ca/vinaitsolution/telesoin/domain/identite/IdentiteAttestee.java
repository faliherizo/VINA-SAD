package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * Ce qu'un jeton d'identité validé atteste — et rien de plus (devis 18.2).
 *
 * <p>Ni nom, ni courriel, ni groupe, ni rôle : les habilitations viennent du compte, jamais du jeton.
 *
 * @param identifiant   la valeur de la revendication de rattachement (par exemple l'UPN), qui ne sert qu'à retrouver
 *                      le compte à la première connexion; mise en minuscules, comme l'identifiant de connexion
 * @param sujet         l'identité stable ({@code iss} + {@code sub}) qui fait foi ensuite (ADR-0158)
 * @param authentifieeA instant de l'authentification chez le fournisseur ({@code auth_time}), s'il
 *                      le dit
 * @param mfaAttestee   le jeton atteste une authentification multifacteur
 */
public record IdentiteAttestee(String identifiant, SujetInstitutionnel sujet, Instant authentifieeA,
                               boolean mfaAttestee) {

    public IdentiteAttestee {
        if (identifiant == null || identifiant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.identite-attestee-porte-identifiant",
                    "Une identité attestée porte un identifiant.");
        }
        if (sujet == null) {
            throw new RegleMetierViolee("refus.domaine.identite.identite-attestee-porte-sujet",
                    "Une identité attestée porte le sujet stable que son fournisseur lui attribue.");
        }
        identifiant = identifiant.strip().toLowerCase(Locale.ROOT);
    }

    public Optional<Instant> instantDAuthentification() {
        return Optional.ofNullable(authentifieeA);
    }
}
