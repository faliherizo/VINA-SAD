package ca.vinaitsolution.telesoin.persistance;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** US-642 — le contrat {@link ContratDuPortailDeLUsager} sur PostgreSQL réel. */
@AutoConfigureMockMvc
@DisplayName("Portail de l'usager par HTTP, sur PostgreSQL (US-642)")
class PortailDeLUsagerSurPostgresTest extends SurPostgresReel implements ContratDuPortailDeLUsager {

    @Autowired private MockMvc mvc;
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
}
