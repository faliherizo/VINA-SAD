package ca.vinaitsolution.telesoin.persistance;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** US-648 — le contrat {@link ContratDeLIdentifiantIndisponible} sur PostgreSQL réel, entre deux établissements. */
@AutoConfigureMockMvc
@DisplayName("Identifiant indisponible, le même refus d'un établissement à l'autre, sur PostgreSQL (US-648)")
class IdentifiantIndisponibleSurPostgresTest extends SurPostgresReel implements ContratDeLIdentifiantIndisponible {

    @Autowired private MockMvc mvc;
    private String etablissement;
    private String autre;

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement().code();
        autre = nouvelEtablissement().code();
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public String etablissement() {
        return etablissement;
    }

    @Override
    public String autreEtablissement() {
        return autre;
    }
}
