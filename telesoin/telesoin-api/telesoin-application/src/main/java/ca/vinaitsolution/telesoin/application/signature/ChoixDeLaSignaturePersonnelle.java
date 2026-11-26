package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * La signature personnelle retenue pour un établissement (ADR-0126) : une donnée de configuration de l'environnement,
 * jamais une condition du code métier. Aucune : les actes se scellent comme avant (ADR-0093).
 */
@FunctionalInterface
public interface ChoixDeLaSignaturePersonnelle {

    Optional<ReglageDeSignaturePersonnelle> pour(IdentifiantEtablissement etablissement);
}
