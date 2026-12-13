package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-650 — le contrat {@link ContratDesDemandesDAcces} sur SQL Server 2022 réel, l'API entière sous le compte de
 * l'application soumis à la Security Policy, entre les deux établissements de la cohorte de démonstration.
 */
@SpringBootTest(properties = {"telesoin.cloisonnement.compte-d-execution-separe=true",
        "telesoin.notifications.canal=courriel", "telesoin.notifications.expediteur=telesoin@essai.invalid",
        "telesoin.invitations.adresse-publique=https://telesoin.essai.invalid"})
@Import(BoiteDesCourrielsDEssai.class)
@AutoConfigureMockMvc
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Demandes d'accès au portail par HTTP, sur SQL Server (US-650)")
class DemandesDAccesSurSqlServerTest extends SurSqlServerReel implements ContratDesDemandesDAcces {

    @Autowired private MockMvc mvc;
    @Autowired private JavaMailSender relais;
    @Autowired private TraiterLesDemandesDAcces traiter;
    @Autowired private JdbcTemplate jdbcDeLApplication;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    @DynamicPropertySource
    static void brancher(DynamicPropertyRegistry registre) {
        brancherLApplication(registre);
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public String etablissement() {
        return "SQ-CN";
    }

    @Override
    public String autreEtablissement() {
        return "SQ-AT";
    }

    @Override
    public BoiteDesCourrielsDEssai.Boite boite() {
        return (BoiteDesCourrielsDEssai.Boite) relais;
    }

    @Override
    public void traiter() {
        cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR,
                () -> traiter.traiter(new IdentifiantEtablissement(etablissement())));
    }

    @Override
    public void faireEchoir(String demande) {
        Instant passe = Instant.now().minus(Duration.ofHours(1));
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> jdbcDeLApplication.update(
                "update demande_d_acces_au_portail set recue_a = ?, echeance = ? where identifiant = ?",
                Timestamp.from(passe.minus(Duration.ofDays(30))), Timestamp.from(passe), demande));
    }

    @Override
    public boolean enBase(String demande) {
        return cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> jdbcDeLApplication.queryForObject(
                "select count(*) from demande_d_acces_au_portail where identifiant = ?", Integer.class, demande)) > 0;
    }
}
