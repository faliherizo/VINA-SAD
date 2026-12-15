package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParIdentiteNumerique;
import ca.vinaitsolution.telesoin.application.usager.ActiverParIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.GarantieDIdentiteInsuffisante;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueDejaLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonLiee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonOfferte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.ActivationRefusee;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@DisplayName("Points d'entrée de l'identité numérique citoyenne (US-649, ADR-0264)")
class IdentiteNumeriqueControllerTest {

    private static final Instant LE = Instant.parse("2026-12-14T15:00:00Z");
    private static final DemandeDeFederation DEMANDE = new DemandeDeFederation(new IdentifiantEtablissement("SQ-CN"),
            "e".repeat(43), "n".repeat(43), "v".repeat(43), Invite.CONNEXION, LE, null);
    private static final EmpreinteDeSecret EMPREINTE = EmpreinteDeSecret.de("jeton");

    private final SeConnecterParIdentiteNumerique seConnecter = mock(SeConnecterParIdentiteNumerique.class);
    private final ActiverParIdentiteNumerique activer = mock(ActiverParIdentiteNumerique.class);
    private final EtablirLaSessionHttp etablir = mock(EtablirLaSessionHttp.class);
    private final FreinDesTentatives frein = mock(FreinDesTentatives.class);
    private final IdentiteNumeriqueController controleur = new IdentiteNumeriqueController(seConnecter, activer,
            etablir, frein, "/connexion", "/activation?source=sqin");
    private final MockHttpServletRequest requete = new MockHttpServletRequest();
    private final MockHttpServletResponse reponse = new MockHttpServletResponse();

    private static String destination(ResponseEntity<Void> reponse) {
        assertThat(reponse.getStatusCode().value()).isEqualTo(302);
        return reponse.getHeaders().getLocation().toString();
    }

    @Test
    @DisplayName("les offres ne disent que l'établissement et le libellé de son bouton")
    void offres() {
        when(seConnecter.offres()).thenReturn(List.of(new SeConnecterParIdentiteNumerique.Offre("SQ-CN", "SQIN")));

        assertThat(controleur.offres()).containsExactly(new IdentiteNumeriqueController.VueOffre("SQ-CN", "SQIN"));
    }

    @Nested
    @DisplayName("Connexion")
    class Connexion {

        private void partir() {
            requete.setRemoteAddr("203.0.113.9");
            when(seConnecter.commencer("SQ-CN")).thenReturn(new SeConnecterParIdentiteNumerique.Depart(
                    "https://idp/auth", DEMANDE));
            assertThat(controleur.partir(requete, "SQ-CN")).isEqualTo(
                    new IdentiteNumeriqueController.VueDepart("https://idp/auth"));
        }

        @Test
        @DisplayName("US-639 : l'établissement que VHP n'ouvre pas revient à la page de connexion, sans session")
        void moduleVhpFerme() {
            partir();
            when(seConnecter.achever("code", "etat", DEMANDE)).thenReturn(
                    new SeConnecterParIdentiteNumerique.Achevement(
                            new OuvrirUneSession.PremiereEtape(null, false, "u7kq"), "SQ-CN", LE));
            org.mockito.Mockito.doThrow(AccesVhpRefuse.inactif()).when(etablir).deposer(requete, reponse, null);

            assertThat(destination(controleur.revenir(requete, reponse, "code", "etat")))
                    .isEqualTo("/connexion?identite-numerique=module-vhp-inactif");
        }

        @Test
        @DisplayName("le départ freine par adresse et retient la demande, que le retour consomme")
        void departPuisRetour() {
            partir();
            verify(frein).exiger("203.0.113.9", null);
            OuvrirUneSession.PremiereEtape etape = new OuvrirUneSession.PremiereEtape(null, false, "u7kq");
            when(seConnecter.achever("code", "etat", DEMANDE)).thenReturn(
                    new SeConnecterParIdentiteNumerique.Achevement(etape, "SQ-CN", LE));

            assertThat(destination(controleur.revenir(requete, reponse, "code", "etat")))
                    .isEqualTo("/connexion?identite-numerique=ok");

            verify(etablir).renouveler(requete);
            verify(etablir).deposer(requete, reponse, null);
            assertThat(requete.getSession().getAttribute(IdentiteNumeriqueController.ALLER_RETOUR)).isNull();
        }

        @Test
        @DisplayName("en deçà du minimum avec un second facteur : la connexion attend le code, sans session déposée")
        void secondFacteur() {
            partir();
            when(seConnecter.achever("code", "etat", DEMANDE)).thenReturn(new SeConnecterParIdentiteNumerique
                    .Achevement(new OuvrirUneSession.PremiereEtape(null, true, "u7kq"), "SQ-CN", null));

            assertThat(destination(controleur.revenir(requete, reponse, "code", "etat")))
                    .isEqualTo("/connexion?identite-numerique=second-facteur");

            assertThat(requete.getSession(false).getAttribute(EtablirLaSessionHttp.COMPTE_EN_ATTENTE))
                    .isEqualTo("u7kq");
            verify(etablir, never()).deposer(any(), any(), any());
        }

        @Test
        @DisplayName("chaque refus devient un mot de l'adresse, jamais son motif")
        void refus() {
            when(seConnecter.achever(anyString(), anyString(), any())).thenThrow(new GarantieDIdentiteInsuffisante())
                    .thenThrow(new IdentiteNumeriqueNonLiee())
                    .thenThrow(new ActivationRefusee());

            assertThat(destination(controleur.revenir(requete, reponse, "c", "e")))
                    .endsWith("identite-numerique=garantie-insuffisante");
            assertThat(destination(controleur.revenir(requete, reponse, "c", "e")))
                    .endsWith("identite-numerique=non-liee");
            assertThat(destination(controleur.revenir(requete, reponse, "c", "e")))
                    .isEqualTo("/connexion?identite-numerique=refus");
            verify(seConnecter, org.mockito.Mockito.times(3)).achever(eq("c"), eq("e"), isNull());
        }
    }

    @Nested
    @DisplayName("Activation")
    class Activation {

        private void partir() {
            requete.setRemoteAddr("203.0.113.9");
            when(activer.commencer(any())).thenReturn(new ActiverParIdentiteNumerique.Depart("https://idp/auth",
                    new ActiverParIdentiteNumerique.EnCours(EMPREINTE, DEMANDE)));
            IdentiteNumeriqueController.DemandeDActivation demande = new IdentiteNumeriqueController
                    .DemandeDActivation(" jeton ", "ABCD2345", LocalDate.of(1948, 5, 31));
            assertThat(demande.toString()).doesNotContain("jeton").doesNotContain("ABCD2345");
            assertThat(controleur.activer(requete, demande)).isEqualTo(
                    new IdentiteNumeriqueController.VueDepart("https://idp/auth"));
        }

        @Test
        @DisplayName("le départ freine par adresse et par empreinte du jeton; le retour achève l'activation")
        void departPuisRetour() {
            partir();
            verify(frein).exiger("203.0.113.9", "activation:" + EMPREINTE.hexadecimal());
            verify(activer).commencer(new ActiverParIdentiteNumerique.Preuve(" jeton ", "ABCD2345",
                    LocalDate.of(1948, 5, 31)));
            when(activer.achever("code", "etat", new ActiverParIdentiteNumerique.EnCours(EMPREINTE, DEMANDE)))
                    .thenReturn(new ActiverParIdentiteNumerique.CompteLie("u7kq", new IdentifiantEtablissement(
                            "SQ-CN"), NatureDInvitation.USAGER));

            assertThat(destination(controleur.revenir(requete, reponse, "code", "etat")))
                    .isEqualTo("/activation?source=sqin&identite-numerique=activee");
            verify(seConnecter, never()).achever(any(), any(), any());
            verify(etablir, never()).deposer(any(), any(), any());
        }

        @Test
        @DisplayName("chaque refus de l'activation devient un mot de l'adresse")
        void refus() {
            List<RuntimeException> refus = List.of(new GarantieDIdentiteInsuffisante(),
                    new IdentiteNumeriqueDejaLiee(), new IdentiteNumeriqueNonOfferte(), new ActivationRefusee(),
                    new RegleMetierViolee("refus.domaine.identite.garantie-minimale-hors-echelle", "x"));
            List<String> issues = List.of("garantie-insuffisante", "deja-liee", "non-offerte", "refus", "refus");
            for (int i = 0; i < refus.size(); i++) {
                partir();
                when(activer.achever(any(), any(), any())).thenThrow(refus.get(i));

                assertThat(destination(controleur.revenir(requete, reponse, "c", "e")))
                        .endsWith("identite-numerique=" + issues.get(i));
                org.mockito.Mockito.reset(activer);
            }
        }
    }
}
