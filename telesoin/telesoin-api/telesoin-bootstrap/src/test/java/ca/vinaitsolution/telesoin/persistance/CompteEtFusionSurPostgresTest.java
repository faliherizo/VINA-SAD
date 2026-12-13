package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** US-647 — le contrat {@link ContratDuCompteEtDeLaFusion} sur PostgreSQL réel. */
@AutoConfigureMockMvc
@DisplayName("Compte de l'usager et fusion de dossiers par HTTP, sur PostgreSQL (US-647)")
class CompteEtFusionSurPostgresTest extends SurPostgresReel implements ContratDuCompteEtDeLaFusion {

    @Autowired private MockMvc mvc;
    @Autowired private DepotDoublonsDUsagers doublons;
    @Autowired private DepotConsentements consentements;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    private String ici;
    private String ailleurs;

    @BeforeEach
    void preparer() {
        ici = nouvelEtablissement().code();
        ailleurs = nouvelEtablissement().code();
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public String etablissement() {
        return ici;
    }

    @Override
    public String autreEtablissement() {
        return ailleurs;
    }

    @Override
    public DepotDoublonsDUsagers doublons() {
        return doublons;
    }

    @Override
    public DepotConsentements consentements() {
        return consentements;
    }

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnement;
    }
}
