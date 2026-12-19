package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Encadrement d'une session ouverte par connexion : inactivité, revalidation institutionnelle,
 * second facteur à enrôler, réauthentification avant une action sensible (devis 18.5, 18.7, 18.9,
 * 18.14; ADR-0025).
 */
@DisplayName("Encadrement des sessions (devis 18.5, 18.7, 18.9, 18.14)")
class EncadrementDeSessionTest {

    private static final Instant T0 = Instant.parse("2026-11-18T14:00:00Z");

    private final HorlogeReglable horloge = new HorlogeReglable(T0);
    private final FiltreDureeDeSession duree = new FiltreDureeDeSession(horloge,
            new FermetureDeSession(org.mockito.Mockito.mock(
                    ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications.class)));
    private final FiltreProtectionDesActions protection = new FiltreProtectionDesActions(horloge);
    private MockHttpSession session;

    private static OuvrirUneSession.SessionOuverte ouverte(Instant valableJusqua, String federation,
                                                         boolean aEnroler) {
        return new OuvrirUneSession.SessionOuverte("inf.tremblay", "Julie Tremblay", "SQ-CN", "Capitale-Nationale",
                List.of("ROLE_TS_ADMINISTRATION"), false, "inf.tremblay",
                new OuvrirUneSession.Cadre(Duration.ofMinutes(30), Duration.ofMinutes(15), T0, valableJusqua,
                        federation, aEnroler));
    }

    private void ouvrir(OuvrirUneSession.SessionOuverte ouverte) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        new EtablirLaSessionHttp().deposer(requete, new MockHttpServletResponse(), ouverte);
        session = (MockHttpSession) requete.getSession(false);
    }

    @BeforeEach
    void preparer() {
        ouvrir(ouverte(null, null, false));
    }

    /** Ouvrir une session pose l'identité sur le fil : la laisser fausserait le cloisonnement des essais suivants. */
    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletResponse passer(org.springframework.web.filter.OncePerRequestFilter filtre,
                                           String methode, String chemin, String... entetes) throws Exception {
        MockHttpServletRequest requete = new MockHttpServletRequest(methode, chemin);
        requete.setSession(session);
        for (int i = 0; i < entetes.length; i += 2) {
            requete.addHeader(entetes[i], entetes[i + 1]);
        }
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        filtre.doFilter(requete, reponse, new MockFilterChain());
        return reponse;
    }

    @Nested
    @DisplayName("durée de session")
    class Duree {

        @Test
        @DisplayName("l'activité repousse l'inactivité; trente minutes sans rien ferment la session")
        void inactivite() throws Exception {
            horloge.avancer(Duration.ofMinutes(29));
            assertThat(passer(duree, "GET", "/api/alertes").getStatus()).isEqualTo(200);
            horloge.avancer(Duration.ofMinutes(29));
            assertThat(passer(duree, "GET", "/api/alertes").getStatus()).isEqualTo(200);
            horloge.avancer(Duration.ofMinutes(30));
            MockHttpServletResponse reponse = passer(duree, "GET", "/api/alertes");
            assertThat(reponse.getStatus()).isEqualTo(401);
            assertThat(reponse.getHeader(RefusDeSession.ENTETE)).isEqualTo("inactivite");
            assertThat(reponse.getContentAsString()).contains("\"code\":\"inactivite\"");
            assertThat(session.isInvalid()).isTrue();
        }

        @Test
        @DisplayName("les requêtes d'arrière-plan ne comptent pas comme activité")
        void arrierePlan() throws Exception {
            horloge.avancer(Duration.ofMinutes(20));
            assertThat(passer(duree, "GET", "/api/communication/resume", "X-Telesoin-Arriere-Plan", "1").getStatus())
                    .isEqualTo(200);
            horloge.avancer(Duration.ofMinutes(10));
            assertThat(passer(duree, "GET", "/api/alertes").getStatus()).isEqualTo(401);
        }

        @Test
        @DisplayName("session institutionnelle : à son échéance, revalidation chez le fournisseur exigée")
        void revalidation() throws Exception {
            ouvrir(ouverte(T0.plus(Duration.ofMinutes(20)), "SQ-CN", false));
            horloge.avancer(Duration.ofMinutes(19));
            assertThat(passer(duree, "GET", "/api/alertes").getStatus()).isEqualTo(200);
            horloge.avancer(Duration.ofMinutes(1));
            MockHttpServletResponse reponse = passer(duree, "GET", "/api/alertes");
            assertThat(reponse.getStatus()).isEqualTo(401);
            assertThat(reponse.getHeader(RefusDeSession.ENTETE)).isEqualTo("revalidation");
            assertThat(reponse.getHeader("X-Telesoin-Etablissement-Federation")).isEqualTo("SQ-CN");
            assertThat(session.isInvalid()).isTrue();
        }

        @Test
        @DisplayName("sans session, ou sans identité de connexion, rien n'est contrôlé")
        void horsConnexion() throws Exception {
            MockHttpServletResponse reponse = new MockHttpServletResponse();
            duree.doFilter(new MockHttpServletRequest("GET", "/api/alertes"), reponse, new MockFilterChain());
            assertThat(reponse.getStatus()).isEqualTo(200);
            session = new MockHttpSession();
            horloge.avancer(Duration.ofDays(1));
            assertThat(passer(duree, "GET", "/api/alertes").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "POST", "/api/administration/comptes").getStatus()).isEqualTo(200);
        }
    }

    @Nested
    @DisplayName("contrôles renforcés")
    class Protection {

        @Test
        @DisplayName("second facteur à enrôler : seule l'inscription du facteur reste atteignable")
        void enrolement() throws Exception {
            ouvrir(ouverte(null, null, true));
            MockHttpServletResponse refusee = passer(protection, "GET", "/api/alertes");
            assertThat(refusee.getStatus()).isEqualTo(403);
            assertThat(refusee.getHeader(RefusDeSession.ENTETE)).isEqualTo("second-facteur-a-enroler");
            assertThat(passer(protection, "POST", "/api/second-facteur/confirmation").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "GET", "/api/session").getStatus()).isEqualTo(200);
            // Critère 1.2 (ADR-0123) : l'enrôlement s'affiche dans la langue du profil.
            assertThat(passer(protection, "GET", "/api/mon-compte/langue").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "PUT", "/api/mon-compte/langue").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "GET", "/api/interface/libelles").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "GET", "/api/interface/libelles/autre").getStatus()).isEqualTo(403);
            EtablirLaSessionHttp.constaterLEnrolement(session);
            assertThat(passer(protection, "GET", "/api/alertes").getStatus()).isEqualTo(200);
            EtablirLaSessionHttp.constaterLEnrolement(null);
        }

        @Test
        @DisplayName("action sensible : preuve d'identité de moins de quinze minutes, sinon réauthentification")
        void reauthentification() throws Exception {
            assertThat(passer(protection, "PUT", "/api/administration/parametres/identite/x").getStatus())
                    .isEqualTo(200);
            horloge.avancer(Duration.ofMinutes(15));
            MockHttpServletResponse refusee = passer(protection, "PUT", "/api/administration/parametres/identite/x");
            assertThat(refusee.getStatus()).isEqualTo(403);
            assertThat(refusee.getHeader(RefusDeSession.ENTETE)).isEqualTo("reauthentification-exigee");
            // TI-HDR-01 (ADR-0145) : le refus écrit hors de la chaîne des en-têtes porte les en-têtes de sécurité.
            assertThat(refusee.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
            assertThat(refusee.getHeader("X-Frame-Options")).isEqualTo("DENY");
            assertThat(refusee.getHeader("Cache-Control")).isEqualTo("no-store");
            assertThat(passer(protection, "GET", "/api/administration/donnees/export").getStatus()).isEqualTo(403);
            assertThat(passer(protection, "GET", "/api/extraction/cohorte.csv").getStatus()).isEqualTo(403);
            assertThat(passer(protection, "POST", "/api/exploitation/destructions/SQ-CN").getStatus()).isEqualTo(403);
            EtablirLaSessionHttp.constaterUneReauthentification(session, horloge.instant());
            assertThat(passer(protection, "PUT", "/api/administration/parametres/identite/x").getStatus())
                    .isEqualTo(200);
        }

        @Test
        @DisplayName("acte de signature (ADR-0041) : chaque acte consomme sa preuve d'identité; la lecture n'en exige aucune")
        void signature() throws Exception {
            String document = "/api/signatures/usagers/u/documents/version-de-plan/p-v1";
            assertThat(passer(protection, "POST", document + "/signature").getStatus()).isEqualTo(200);
            MockHttpServletResponse seconde = passer(protection, "POST", document + "/cosignature");
            assertThat(seconde.getStatus()).isEqualTo(403);
            assertThat(seconde.getHeader(RefusDeSession.ENTETE)).isEqualTo("reauthentification-exigee");
            assertThat(passer(protection, "GET", document).getStatus()).isEqualTo(200);
            horloge.avancer(Duration.ofMinutes(1));
            EtablirLaSessionHttp.constaterUneReauthentification(session, horloge.instant());
            assertThat(passer(protection, "POST", document + "/refus").getStatus()).isEqualTo(200);
            horloge.avancer(Duration.ofMinutes(15));
            assertThat(passer(protection, "POST", "/api/signatures/regles").getStatus()).isEqualTo(403);
            EtablirLaSessionHttp.constaterUneReauthentification(session, horloge.instant());
            assertThat(passer(protection, "POST", "/api/signatures/regles").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "GET", "/api/signatures/regles").getStatus()).isEqualTo(200);
        }

        @Test
        @DisplayName("lectures ordinaires de la console, et actions courantes : pas de réauthentification")
        void lecturesOrdinaires() throws Exception {
            horloge.avancer(Duration.ofHours(2));
            assertThat(passer(protection, "GET", "/api/administration/comptes").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "HEAD", "/api/administration/comptes").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "OPTIONS", "/api/exploitation/etablissements").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "POST", "/api/alertes/1/prise-en-charge").getStatus()).isEqualTo(200);
            assertThat(passer(protection, "GET", "/api/extraction/dictionnaire").getStatus()).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("la session retient le compte et l'établissement du fournisseur, sans rien inventer")
    void lectures() {
        ouvrir(ouverte(T0.plusSeconds(60), "SQ-CN", true));
        assertThat(EtablirLaSessionHttp.compteDeConnexion(session)).contains("inf.tremblay");
        assertThat(EtablirLaSessionHttp.etablissementFederation(session)).contains("SQ-CN");
        assertThat(EtablirLaSessionHttp.nomDeLEtablissement(session)).contains("Capitale-Nationale");
        assertThat(EtablirLaSessionHttp.secondFacteurAEnroler(session)).isTrue();
        HttpSession absente = null;
        assertThat(EtablirLaSessionHttp.nomDeLEtablissement(absente)).isEmpty();
        assertThat(EtablirLaSessionHttp.compteDeConnexion(absente)).isEmpty();
        assertThat(EtablirLaSessionHttp.etablissementFederation(absente)).isEmpty();
        assertThat(EtablirLaSessionHttp.secondFacteurAEnroler(absente)).isFalse();
    }

    @Test
    @DisplayName("limitation de débit : fenêtre glissante, attente annoncée, mémoire nettoyée")
    void compteur() {
        CompteurDeTentativesEnMemoire compteur = new CompteurDeTentativesEnMemoire(horloge);
        Duration fenetre = Duration.ofMinutes(5);
        assertThat(compteur.consommer("a", 2, fenetre)).isEmpty();
        horloge.avancer(Duration.ofMinutes(1));
        assertThat(compteur.consommer("a", 2, fenetre)).isEmpty();
        assertThat(compteur.consommer("a", 2, fenetre)).contains(Duration.ofMinutes(4));
        assertThat(compteur.consommer("b", 2, fenetre)).isEmpty();
        horloge.avancer(Duration.ofMinutes(4));
        assertThat(compteur.consommer("a", 2, fenetre)).isEmpty();
        for (int cle = 0; cle <= 10_001; cle++) {
            compteur.consommer("masse-" + cle, 1, fenetre);
        }
        horloge.avancer(Duration.ofMinutes(10));
        assertThat(compteur.consommer("apres-nettoyage", 1, fenetre)).isEmpty();
        assertThat(compteur.consommer("masse-1", 1, fenetre)).isEmpty();
    }
}
