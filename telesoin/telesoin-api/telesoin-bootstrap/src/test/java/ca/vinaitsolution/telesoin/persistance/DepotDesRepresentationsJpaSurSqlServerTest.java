package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.usager.ContratDesRepresentations;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Le contrat des ports de la représentation, commun au double en mémoire, joué sur SQL Server réel contre les dépôts JPA
 * (US-646, ADR-0263, Liquibase 395) : chaque appel sous la portée de l'établissement qu'il vise, la qualité tirée
 * d'une vraie valeur du référentiel.
 */
@DisplayName("Dépôts JPA de la représentation sur SQL Server : contrat commun aux SGBD")
class DepotDesRepresentationsJpaSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private DepotRepresentations representations;
    @Autowired private DepotInaptitudes inaptitudes;

    @Nested
    @DisplayName("Contrat des représentations et des inaptitudes")
    class Contrat extends ContratDesRepresentations {

        @Override
        protected DepotRepresentations representations() {
            return sousLaPortee(DepotRepresentations.class, representations);
        }

        @Override
        protected DepotInaptitudes inaptitudes() {
            return sousLaPortee(DepotInaptitudes.class, inaptitudes);
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return etablissementNeuf();
        }

        @Override
        protected IdentifiantValeur valeurDeQualite(IdentifiantEtablissement etablissement) {
            return valeurDeReferentiel(etablissement, QualiteDeRepresentation.REFERENTIEL, null);
        }
    }
}
