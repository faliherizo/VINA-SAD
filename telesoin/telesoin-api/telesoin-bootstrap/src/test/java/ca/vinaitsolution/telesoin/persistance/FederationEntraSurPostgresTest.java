package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** US-629 sur PostgreSQL réel : le contrat {@link ContratDeLaFederationEntra}, deux établissements neufs. */
@AutoConfigureMockMvc
@Import(ContratDeLaFederationEntra.Doublures.class)
@TestPropertySource(properties = {
        "telesoin.federation.retour=https://telesoin.essai/api/session/federation/retour",
        "telesoin.federation.retour-application=/connexion"})
@DisplayName("Fédération Entra ID sur PostgreSQL : un locataire, deux établissements, certificat, groupes (US-629)")
class FederationEntraSurPostgresTest extends SurPostgresReel implements ContratDeLaFederationEntra {

    @Autowired private MockMvc mvc;
    @Autowired private DepotComptes comptes;
    @Autowired private JdbcTemplate jdbc;

    private IdentifiantEtablissement capitale;
    private IdentifiantEtablissement abitibi;
    private String infirmiere;
    private String infirmier;

    @BeforeEach
    void preparer() throws Exception {
        capitale = nouvelEtablissement();
        abitibi = nouvelEtablissement();
        infirmiere = compte(capitale);
        infirmier = compte(abitibi);
        preparerLaFederation();
    }

    private String compte(IdentifiantEtablissement de) {
        String identifiant = "entra-" + UUID.randomUUID().toString().substring(0, 8);
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, de,
                "Compte " + identifiant, Set.of(Role.ROLE_TS_INTERVENANT), "sans-mot-de-passe", false),
                HORLOGE.instant()));
        return identifiant;
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public IdentifiantEtablissement capitale() {
        return capitale;
    }

    @Override
    public IdentifiantEtablissement abitibi() {
        return abitibi;
    }

    @Override
    public String infirmiere() {
        return infirmiere;
    }

    @Override
    public String infirmier() {
        return infirmier;
    }

    @Override
    public <T> T enBase(String requete, Class<T> type, Object... arguments) {
        return jdbc.queryForObject(requete, type, arguments);
    }

    @Override
    public <T> List<T> listeEnBase(String requete, Class<T> type, Object... arguments) {
        return jdbc.queryForList(requete, type, arguments);
    }
}
