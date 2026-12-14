package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.ConfigurationRemiseDesInvitations.Reglages;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.RemettreLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.CoordonneesDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParCourriel;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParTextoSimule;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.env.MockEnvironment;

/**
 * Le choix des canaux à distance des invitations (US-644) : aucun repli silencieux, aucun simulateur en production,
 * le fournisseur de textos absent (⛔ Q-638e) dit indisponible plutôt que supposé.
 */
@DisplayName("Canaux à distance des invitations au portail (US-644)")
class ConfigurationRemiseDesInvitationsTest {

    private static final JavaMailSender RELAIS = new JavaMailSenderImpl();
    private static final String EXPEDITEUR = "telesoin@demonstration.invalid";

    private static Reglages reglages(String canal, String texto, boolean production) {
        return new Reglages(canal, EXPEDITEUR, texto, production);
    }

    @Test
    @DisplayName("le courriel suit le canal des notifications et exige un relais; sinon il est indisponible")
    void courriel() {
        assertThat(ConfigurationRemiseDesInvitations.courriel(reglages(" Courriel ", "aucun", true), RELAIS))
                .isInstanceOf(MessagerieDesInvitationsParCourriel.class);
        assertThat(ConfigurationRemiseDesInvitations.courriel(reglages("aucun", "aucun", false), RELAIS))
                .isInstanceOf(MessagerieDesInvitationsIndisponible.class);
        assertThat(ConfigurationRemiseDesInvitations.courriel(reglages("courriel", "aucun", false), null))
                .isInstanceOf(MessagerieDesInvitationsIndisponible.class);
    }

    @Test
    @DisplayName("sans fournisseur de textos (⛔ Q-638e), le texto est indisponible")
    void textoAucun() {
        MessagerieDesInvitations texto = ConfigurationRemiseDesInvitations.texto(reglages("aucun", " AUCUN ", true),
                RELAIS);

        assertThat(texto).isInstanceOf(MessagerieDesInvitationsIndisponible.class);
        assertThat(texto.canal()).isEqualTo(CanalDeRemise.TEXTO);
    }

    @Test
    @DisplayName("le simulateur de textos sert la démonstration, sur la boîte de démonstration")
    void textoSimule() {
        assertThat(ConfigurationRemiseDesInvitations.texto(reglages("courriel", "simule", false), RELAIS))
                .isInstanceOf(MessagerieDesInvitationsParTextoSimule.class);
    }

    @Test
    @DisplayName("le simulateur est refusé en production, sans boîte, et toute valeur inconnue aussi")
    void refus() {
        assertThatThrownBy(() -> ConfigurationRemiseDesInvitations.texto(reglages("courriel", "simule", true), RELAIS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("profil prod");
        assertThatThrownBy(() -> ConfigurationRemiseDesInvitations.texto(reglages("aucun", "simule", false), null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("boîte de démonstration");
        assertThatThrownBy(() -> ConfigurationRemiseDesInvitations.texto(reglages("aucun", "twilio", false), RELAIS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("valeur inconnue");
    }

    @Test
    @DisplayName("une production, c'est le profil prod sans le jeu de démonstration (ADR-0265)")
    void production() {
        assertThat(ConfigurationRemiseDesInvitations.estUneProduction(new MockEnvironment())).isFalse();
        assertThat(ConfigurationRemiseDesInvitations.estUneProduction(prod(null))).isTrue();
        assertThat(ConfigurationRemiseDesInvitations.estUneProduction(prod("production"))).isTrue();
        assertThat(ConfigurationRemiseDesInvitations.estUneProduction(prod("production, DEMO"))).isFalse();
        assertThat(ConfigurationRemiseDesInvitations.estUneProduction(prod("demonstration"))).isTrue();
    }

    @Test
    @DisplayName("la démonstration OVH (prod, contextes production,demo) simule le texto vers la boîte de démonstration")
    void textoSimuleSurLaDemonstrationOvh() {
        RemettreLInvitation remettre = new ConfigurationRemiseDesInvitations().remettreLInvitation("courriel",
                EXPEDITEUR, "simule", "https://telesoin.exemple", fournisseur(RELAIS),
                mock(ParametresDEtablissement.class), prod("production,demo"));

        remettre.exigerPossible(new RemiseDeLInvitation(CanalDeRemise.COURRIEL, CanalDeRemise.TEXTO),
                new CoordonneesDeRemise(NatureDInvitation.USAGER, Optional.of("rita@exemple.invalid"),
                        Optional.of("+15145550123")));
    }

    @Test
    @DisplayName("une vraie production refuse de démarrer avec le simulateur de textos")
    void textoSimuleRefuseEnProduction() {
        ConfigurationRemiseDesInvitations configuration = new ConfigurationRemiseDesInvitations();
        ParametresDEtablissement parametres = mock(ParametresDEtablissement.class);
        ObjectProvider<JavaMailSender> relais = fournisseur(RELAIS);
        MockEnvironment production = prod("production");

        assertThatThrownBy(() -> configuration.remettreLInvitation("courriel", EXPEDITEUR, "simule",
                "https://telesoin.exemple", relais, parametres, production))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("hors démonstration");
    }

    private static MockEnvironment prod(String contextes) {
        MockEnvironment environnement = new MockEnvironment();
        environnement.setActiveProfiles("prod");
        if (contextes != null) {
            environnement.setProperty(ConfigurationRemiseDesInvitations.CONTEXTES, contextes);
        }
        return environnement;
    }

    @Test
    @DisplayName("sans origine publique, le lien ne part pas à distance, même avec un relais")
    void sansOrigine() {
        RemettreLInvitation remettre = new ConfigurationRemiseDesInvitations().remettreLInvitation("courriel",
                EXPEDITEUR, "aucun", "", fournisseur(RELAIS), mock(ParametresDEtablissement.class), environnement());

        assertThatThrownBy(() -> remettre.exigerPossible(new RemiseDeLInvitation(CanalDeRemise.COURRIEL,
                CanalDeRemise.LETTRE), new CoordonneesDeRemise(NatureDInvitation.USAGER,
                Optional.of("rita@exemple.invalid"), Optional.empty())))
                .isInstanceOf(CanalDeRemiseIndisponible.class);
    }

    @Test
    @DisplayName("avec une origine publique et un relais, le lien part par courriel")
    void avecOrigine() {
        RemettreLInvitation remettre = new ConfigurationRemiseDesInvitations().remettreLInvitation("courriel",
                EXPEDITEUR, "aucun", "https://telesoin.exemple", fournisseur(RELAIS),
                mock(ParametresDEtablissement.class), environnement());

        remettre.exigerPossible(new RemiseDeLInvitation(CanalDeRemise.COURRIEL, CanalDeRemise.LETTRE),
                new CoordonneesDeRemise(NatureDInvitation.USAGER, Optional.of("rita@exemple.invalid"),
                        Optional.empty()));
    }

    /** Un environnement sans profil actif : le profil prod n'y est pas. */
    private static Environment environnement() {
        return mock(Environment.class);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<JavaMailSender> fournisseur(JavaMailSender relais) {
        ObjectProvider<JavaMailSender> fournisseur = mock(ObjectProvider.class);
        when(fournisseur.getIfAvailable()).thenReturn(relais);
        return fournisseur;
    }
}
