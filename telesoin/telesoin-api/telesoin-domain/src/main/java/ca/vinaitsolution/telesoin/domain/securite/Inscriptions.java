package ca.vinaitsolution.telesoin.domain.securite;

import java.util.UUID;

/** Règle commune à toute inscription : elle se désigne et se signe, sans quoi on ne saurait la citer ni l'attribuer. */
final class Inscriptions {

    private Inscriptions() {
    }

    static void exigerIdentite(UUID identifiant, Signature signature) {
        if (identifiant == null || signature == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.inscription-registre-porte-identifiant-signature",
                    "Une inscription au registre porte son identifiant et sa signature.");
        }
    }
}
