package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.ContratDeLEtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.SimulateurPlateformeVhp.Panne;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@DisplayName("État des modules VHP : l'adaptateur HTTP tient le contrat et refuse tout ce qui ne prouve rien (US-639)")
@ExtendWith(OutputCaptureExtension.class)
class EtatDesModulesVhpHttpTest extends ContratDeLEtatDesModulesVhp {

    private final SimulateurPlateformeVhp plateforme = new SimulateurPlateformeVhp();
    private final AtomicReference<Instant> maintenant = new AtomicReference<>(Instant.parse("2026-12-15T09:00:00Z"));
    private final Clock horloge = new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant.get();
        }
    };
    private final EtatDesModulesVhp etats = etats(plateforme.acces());

    private EtatDesModulesVhp etats(AccesPlateformeVhp acces) {
        return new EtatDesModulesVhpHttp(AppelsDeLaPlateformeVhp.sousPortee(acces, horloge, Duration.ofMillis(700),
                EtatDesModulesVhpHttp.PORTEE));
    }

    @AfterEach
    void arreter() {
        plateforme.close();
    }

    @Override
    protected EtatDesModulesVhp port() {
        return etats;
    }

    @Override
    protected void activer(LocataireVhp locataire) {
        plateforme.activer(locataire);
    }

    @Override
    protected void desactiver(LocataireVhp locataire) {
        plateforme.desactiver(locataire);
    }

    @Override
    protected void mettreEnPanne() {
        plateforme.panne(Panne.SERVEUR_EN_PANNE);
    }

    @ParameterizedTest
    @EnumSource(value = Panne.class, names = {"AUCUNE"}, mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("aucune panne, lenteur ni réponse hors contrat n'ouvre l'accès")
    void refusParDefaut(Panne panne) {
        plateforme.activer(TENANT);
        plateforme.panne(panne);

        assertThat(etats.etat(TENANT)).isEqualTo(EtatDuModuleVhp.INVERIFIABLE);
    }

    @Test
    @DisplayName("une plateforme injoignable ne lève rien")
    void injoignable() {
        plateforme.activer(TENANT);
        plateforme.close();

        assertThat(etats.etat(TENANT)).isEqualTo(EtatDuModuleVhp.INVERIFIABLE);
    }

    @Test
    @DisplayName("un secret refusé se dit invérifiable, et le journal ne le cite pas")
    void secretRefuse(CapturedOutput journal) {
        AccesPlateformeVhp acces = new AccesPlateformeVhp(plateforme.adresse(), plateforme.emetteur(), "SAD",
                new AccesPlateformeVhp.ClientDeService(SimulateurPlateformeVhp.CLIENT, "mauvais-secret-9f2"));

        assertThat(etats(acces).etat(TENANT)).isEqualTo(EtatDuModuleVhp.INVERIFIABLE);
        assertThat(journal.getAll()).contains("invérifiable").doesNotContain("mauvais-secret-9f2");
    }

    @Test
    @DisplayName("le jeton sert tant qu'il lui reste plus de trente secondes, puis se redemande")
    void jetonGarde() {
        etats.etat(TENANT);
        maintenant.updateAndGet(instant -> instant.plusSeconds(269));
        etats.etat(TENANT);
        assertThat(plateforme.jetonsEmis()).isEqualTo(1);

        maintenant.updateAndGet(instant -> instant.plusSeconds(1));
        etats.etat(TENANT);
        assertThat(plateforme.jetonsEmis()).isEqualTo(2);
    }

    @Test
    @DisplayName("un jeton que la plateforme ne reconnaît plus est redemandé une fois, sans refuser personne")
    void jetonRevoque() {
        plateforme.activer(TENANT);
        etats.etat(TENANT);
        plateforme.revoquerLesJetonsEmis();

        assertThat(etats.etat(TENANT)).isEqualTo(EtatDuModuleVhp.ACTIF);
        assertThat(plateforme.jetonsEmis()).isEqualTo(2);
    }

    @Test
    @DisplayName("une adresse de plateforme terminée par une barre mène au même endroit")
    void barreFinale() {
        plateforme.activer(TENANT);
        AccesPlateformeVhp acces = new AccesPlateformeVhp(URI.create(plateforme.adresse() + "/"),
                URI.create(plateforme.emetteur() + "/"), "SAD", plateforme.acces().client());

        assertThat(etats(acces).etat(TENANT)).isEqualTo(EtatDuModuleVhp.ACTIF);
    }
}
