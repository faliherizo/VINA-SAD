package ca.vinaitsolution.telesoin.domain.route;

import java.util.Optional;

/**
 * Port du géocodeur (critère 6.1, ADR-0062) : une adresse en clair, ses coordonnées, s'il la trouve. Seule l'adresse
 * du lieu lui est transmise, jamais le nom de l'usager ni rien du dossier.
 */
public interface Geocodeur {

    Optional<Coordonnees> geocoder(String adresse);
}
