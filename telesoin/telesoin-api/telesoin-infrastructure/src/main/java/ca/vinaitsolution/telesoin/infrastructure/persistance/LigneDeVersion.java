package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;

/**
 * Ce que toute ligne fille d'une version de plan répète (Liquibase 077 et 194) : la version, et l'établissement et
 * l'usager qui la cloisonnent.
 */
record LigneDeVersion(UUID version, String etablissement, UUID usager) {
}
