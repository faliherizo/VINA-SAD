package ca.vinaitsolution.telesoin.domain.identite;

import java.util.List;

/**
 * Essai de connexion d'un fournisseur, sans personne devant l'écran : découverte, clefs publiées, locataire et moyens
 * d'authentification du client — port du domaine (ADR-0249).
 *
 * <p>Il ne s'authentifie pas : un essai réussi dit que l'aller-retour <em>peut</em> aboutir, pas qu'une personne
 * donnée y est admise.
 */
@FunctionalInterface
public interface EssaiDuFournisseur {

    Resultat essayer(ConfigurationDeFederation configuration);

    /**
     * Une vérification et son issue.
     *
     * @param detail donnée brute (nombre de clefs, date d'échéance, locataire), jamais un texte à afficher
     */
    record Verification(VerificationDuFournisseur code, boolean reussie, String detail) {
    }

    /** Les vérifications faites, dans l'ordre. */
    record Resultat(List<Verification> verifications) {

        public Resultat {
            verifications = List.copyOf(verifications);
        }

        /** Réussi si chaque vérification l'est. */
        public boolean reussi() {
            return verifications.stream().allMatch(Verification::reussie);
        }
    }
}
