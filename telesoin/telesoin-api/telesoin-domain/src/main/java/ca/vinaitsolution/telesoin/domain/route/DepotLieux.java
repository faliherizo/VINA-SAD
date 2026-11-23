package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.Optional;

/** Les lieux déjà localisés d'un établissement (ADR-0062, Liquibase 106) : une adresse ne se géocode qu'une fois. */
public interface DepotLieux {

    Optional<Coordonnees> lieu(IdentifiantEtablissement etablissement, AdresseNormalisee adresse);

    void retenir(IdentifiantEtablissement etablissement, AdresseNormalisee adresse, Coordonnees coordonnees,
                 Instant le);
}
