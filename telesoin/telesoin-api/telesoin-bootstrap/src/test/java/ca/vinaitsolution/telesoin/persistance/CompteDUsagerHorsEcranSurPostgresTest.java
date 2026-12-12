package ca.vinaitsolution.telesoin.persistance;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** US-641 — le contrat {@link ContratDuCompteDUsagerHorsEcran} sur PostgreSQL réel. */
@AutoConfigureMockMvc
@DisplayName("Compte d'usager refusé à l'écran des comptes, sur PostgreSQL (US-641)")
class CompteDUsagerHorsEcranSurPostgresTest extends SurPostgresReel implements ContratDuCompteDUsagerHorsEcran {

    @Autowired private MockMvc mvc;
    private String etablissement;

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement().code();
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public String etablissementDeLAdministration() {
        return etablissement;
    }
}
