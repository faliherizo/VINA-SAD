package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat de la fusion d'un dossier sur PostgreSQL réel (US-637, ADR-0243). */
@DisplayName("Fusion d'un dossier sur PostgreSQL : contrat commun aux SGBD")
class FusionDuDossierSurPostgresTest extends ContratJpaSurPostgres implements ContratDeLaFusionDuDossier {

    @Autowired private ConsulterLaFusionDuDossier fusion;
    @Autowired private DepotDoublonsDUsagers doublons;

    @Override
    public ConsulterLaFusionDuDossier fusion() {
        return fusion;
    }

    @Override
    public DepotDoublonsDUsagers doublons() {
        return doublons;
    }
}
