package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-650 — le contrat {@link ContratDesDemandesDAcces} sur PostgreSQL réel. La remise par courriel est rendue
 * disponible par un relais d'essai qui garde les courriels : l'acceptation envoie le lien de la demande.
 */
@SpringBootTest(properties = {"telesoin.notifications.canal=courriel",
        "telesoin.notifications.expediteur=telesoin@essai.invalid",
        "telesoin.invitations.adresse-publique=https://telesoin.essai.invalid"})
@Import(BoiteDesCourrielsDEssai.class)
@AutoConfigureMockMvc
@DisplayName("Demandes d'accès au portail par HTTP, sur PostgreSQL (US-650)")
class DemandesDAccesSurPostgresTest extends SurPostgresReel implements ContratDesDemandesDAcces {

    @Autowired private MockMvc mvc;
    @Autowired private JavaMailSender relais;
    @Autowired private TraiterLesDemandesDAcces traiter;
    @Autowired private JdbcTemplate jdbc;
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
    public BoiteDesCourrielsDEssai.Boite boite() {
        return (BoiteDesCourrielsDEssai.Boite) relais;
    }

    @Override
    public void traiter() {
        cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR,
                () -> traiter.traiter(new IdentifiantEtablissement(ici)));
    }

    @Override
    public void faireEchoir(String demande) {
        Instant passe = Instant.now().minus(Duration.ofHours(1));
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> jdbc.update(
                "update demande_d_acces_au_portail set recue_a = ?, echeance = ? where identifiant = ?",
                Timestamp.from(passe.minus(Duration.ofDays(30))), Timestamp.from(passe), UUID.fromString(demande)));
    }

    @Override
    public boolean enBase(String demande) {
        return cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> jdbc.queryForObject(
                "select count(*) from demande_d_acces_au_portail where identifiant = ?", Integer.class,
                UUID.fromString(demande))) > 0;
    }
}
