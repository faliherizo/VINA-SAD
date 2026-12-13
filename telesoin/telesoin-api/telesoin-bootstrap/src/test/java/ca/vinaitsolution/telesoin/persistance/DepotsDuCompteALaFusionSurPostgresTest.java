package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.DepotReportsDeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.DepotAvisAuxComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** US-647 — le contrat {@link ContratDesDepotsDuCompteALaFusion} sur PostgreSQL réel. */
@DisplayName("Dépôts du compte de l'usager à la fusion sur PostgreSQL : contrat commun aux SGBD")
class DepotsDuCompteALaFusionSurPostgresTest extends ContratJpaSurPostgres implements ContratDesDepotsDuCompteALaFusion {

    @Autowired private DepotSuspensionsDeComptes suspensions;
    @Autowired private DepotAvisAuxComptes avis;
    @Autowired private DepotReportsDeConsentement reports;

    @Override
    public DepotSuspensionsDeComptes suspensions() {
        return sousLaPortee(DepotSuspensionsDeComptes.class, suspensions);
    }

    @Override
    public DepotAvisAuxComptes avis() {
        return sousLaPortee(DepotAvisAuxComptes.class, avis);
    }

    @Override
    public DepotReportsDeConsentement reports() {
        return sousLaPortee(DepotReportsDeConsentement.class, reports);
    }
}
