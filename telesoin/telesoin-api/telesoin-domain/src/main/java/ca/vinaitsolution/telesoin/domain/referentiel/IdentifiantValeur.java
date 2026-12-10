package ca.vinaitsolution.telesoin.domain.referentiel;

import java.util.UUID;

/** Identité d'une valeur de référentiel : c'est elle, jamais le code, que les données référencent. */
public record IdentifiantValeur(UUID valeur) {

    public IdentifiantValeur {
        if (valeur == null) {
            throw new ReferentielInvalide("refus.domaine.referentiel.valeur-referentiel-identifiant",
                    "Une valeur de référentiel a un identifiant.");
        }
    }
}
