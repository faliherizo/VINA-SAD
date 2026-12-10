package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Instant;

/**
 * Qui a inscrit une ligne au registre des événements de sécurité, et quand.
 *
 * <p>Le registre ne se corrige pas : il se complète. Chaque ligne est donc datée et signée, pour qu'on
 * lise après coup qui savait quoi, et à quel moment — c'est ce que l'organisme vérifiera du délai de
 * signalement (10.23.05 b).
 */
public record Signature(String auteur, Instant a) {

    public Signature {
        if (auteur == null || auteur.isBlank() || a == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.inscription-registre-signee-auteur-instant",
                    "Toute inscription au registre est signée : auteur et instant.");
        }
    }
}
