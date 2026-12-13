package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.ServicesDeclaresReconnus;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA des partenaires, sur SQL Server réel (US-609-h6, ADR-0229) : répertoire et versions des
 * fiches, ententes, comptes, mandats et leurs échanges, disponibilités, invitations, pièces partagées et déposées,
 * plans partagés, règles des types et services déclarés, chaque appel sous la portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA des partenaires sur SQL Server : contrat commun aux SGBD")
class DepotsDesPartenairesJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesPartenaires {

    @Autowired private DepotPartenaires depotDesPartenaires;
    @Autowired private DepotMandats depotDesMandats;
    @Autowired private DepotDisponibilitesDesPartenaires depotDesDisponibilites;
    @Autowired private DepotInvitationsAuPortail depotDesInvitations;
    @Autowired private DepotPartagesDePieces depotDesPartages;
    @Autowired private DepotPiecesDeposees depotDesPiecesDeposees;
    @Autowired private DepotPlansPartages depotDesPlansPartages;
    @Autowired private DepotReglesDesTypes depotDesReglesDesTypes;
    @Autowired private DepotServicesDeclares depotDesServicesDeclares;
    @Autowired private ServicesDeclaresReconnus servicesDeclaresReconnus;

    @Override
    public DepotPartenaires depotDesPartenaires() {
        return depotDesPartenaires;
    }

    @Override
    public DepotMandats depotDesMandats() {
        return depotDesMandats;
    }

    @Override
    public DepotDisponibilitesDesPartenaires depotDesDisponibilites() {
        return depotDesDisponibilites;
    }

    @Override
    public DepotInvitationsAuPortail depotDesInvitations() {
        return depotDesInvitations;
    }

    @Override
    public DepotPartagesDePieces depotDesPartages() {
        return depotDesPartages;
    }

    @Override
    public DepotPiecesDeposees depotDesPiecesDeposees() {
        return depotDesPiecesDeposees;
    }

    @Override
    public DepotPlansPartages depotDesPlansPartages() {
        return depotDesPlansPartages;
    }

    @Override
    public DepotReglesDesTypes depotDesReglesDesTypes() {
        return depotDesReglesDesTypes;
    }

    @Override
    public DepotServicesDeclares depotDesServicesDeclares() {
        return depotDesServicesDeclares;
    }

    @Override
    public ServicesDeclaresReconnus servicesDeclaresReconnus() {
        return servicesDeclaresReconnus;
    }
}
