package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat du dépôt JPA des demandes sur PostgreSQL réel (ADR-0229). */
@DisplayName("Dépôt JPA des demandes sur PostgreSQL : contrat commun aux SGBD")
class DepotDemandesJpaSurPostgresTest extends ContratJpaSurPostgres
        implements ContratDuDepotDesDemandes {

    @Autowired private DepotDemandes demandes;

    @Override
    public DepotDemandes depotDesDemandes() {
        return demandes;
    }
}
