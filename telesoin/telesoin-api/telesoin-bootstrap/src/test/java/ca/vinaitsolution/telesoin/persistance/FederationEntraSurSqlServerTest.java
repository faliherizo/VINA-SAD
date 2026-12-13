package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-629 sur SQL Server 2022 réel (Liquibase 385) : le contrat {@link ContratDeLaFederationEntra}, l'API entière sous le
 * compte de l'application soumis à la Security Policy, entre les deux établissements de la cohorte de démonstration.
 */
@SpringBootTest(properties = {"telesoin.cloisonnement.compte-d-execution-separe=true",
        "telesoin.federation.retour=https://telesoin.essai/api/session/federation/retour",
        "telesoin.federation.retour-application=/connexion"})
@AutoConfigureMockMvc
@Import(ContratDeLaFederationEntra.Doublures.class)
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Fédération Entra ID sur SQL Server : un locataire, deux établissements, certificat, groupes (US-629)")
class FederationEntraSurSqlServerTest extends SurSqlServerReel implements ContratDeLaFederationEntra {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();

    @Autowired private MockMvc mvc;
    @Autowired private DepotComptes comptes;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    private String infirmiere;
    private String infirmier;

    @DynamicPropertySource
    static void brancher(DynamicPropertyRegistry registre) {
        brancherLApplication(registre);
    }

    @BeforeEach
    void preparer() throws Exception {
        infirmiere = compte(CAPITALE);
        infirmier = compte(ABITIBI);
        preparerLaFederation();
    }

    private String compte(IdentifiantEtablissement de) {
        String identifiant = "entra-" + UUID.randomUUID().toString().substring(0, 8);
        cloisonnement.restreindreA(de, () -> {
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, de,
                    "Compte " + identifiant, Set.of(Role.ROLE_TS_INTERVENANT), "sans-mot-de-passe", false),
                    HORLOGE.instant()));
            return null;
        });
        return identifiant;
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public IdentifiantEtablissement capitale() {
        return CAPITALE;
    }

    @Override
    public IdentifiantEtablissement abitibi() {
        return ABITIBI;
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
        return cloisonnement.contourner(MotifDeContournement.MIGRATION,
                () -> jdbc.queryForObject(requete, type, arguments));
    }

    @Override
    public <T> List<T> listeEnBase(String requete, Class<T> type, Object... arguments) {
        return cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> jdbc.queryForList(requete, type, arguments));
    }
}
