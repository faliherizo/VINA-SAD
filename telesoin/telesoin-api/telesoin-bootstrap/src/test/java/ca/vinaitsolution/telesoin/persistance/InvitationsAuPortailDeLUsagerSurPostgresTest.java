package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des invitations au portail de l'usager sur PostgreSQL réel (US-642). */
@DisplayName("Invitations au portail de l'usager sur PostgreSQL : contrat commun aux SGBD")
class InvitationsAuPortailDeLUsagerSurPostgresTest extends ContratJpaSurPostgres
        implements ContratDesInvitationsAuPortailDeLUsager {

    @Autowired private DepotInvitationsAuPortailDeLUsager depot;

    @Override
    public DepotInvitationsAuPortailDeLUsager depotDesInvitations() {
        return depot;
    }
}
