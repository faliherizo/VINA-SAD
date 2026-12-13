package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * FONC-S06, FONC-S07 — la session d'un compte détruit est refusée à sa requête suivante, sans
 * attendre son expiration; celle d'un autre compte, d'un autre établissement, ou sans identité de
 * session, passe sans changement.
 */
@DisplayName("Session en vigueur : le compte est relu à chaque requête (FONC-S06, FONC-S07)")
class FiltreSessionEnVigueurTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final String USAGER = "11111111-1111-4111-8111-111111111111";

    /** Comptes présents, sous la forme « établissement/identité ». */
    private final Set<String> presents = new java.util.HashSet<>(Set.of("SQ-AT/" + USAGER, "SQ-CN/inf.tremblay"));
    private final List<String> questions = new ArrayList<>();
    private final JournalDesAuthentifications journal = org.mockito.Mockito.mock(JournalDesAuthentifications.class);
    private final FiltreSessionEnVigueur filtre = new FiltreSessionEnVigueur((identite, etablissement) -> {
        questions.add(etablissement.code() + "/" + identite);
        return presents.contains(etablissement.code() + "/" + identite);
    }, new FermetureDeSession(journal));

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private static MockHttpSession sessionDe(Authentication authentification) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(authentification));
        return session;
    }

    private static Authentication ouverte(String identite, IdentifiantEtablissement etablissement) {
        UtilisateurTelesoin utilisateur = new UtilisateurTelesoin(identite, etablissement, Set.of(Role.ROLE_TS_USAGER), "Nom");
        return new UsernamePasswordAuthenticationToken(utilisateur, null, utilisateur.autorites());
    }

    private record Passage(MockHttpServletResponse reponse, MockFilterChain chaine) {
        boolean servie() {
            return chaine.getRequest() != null;
        }
    }

    private static MockHttpServletRequest requete(MockHttpSession session) {
        MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/api/session");
        requete.setSession(session);
        return requete;
    }

    private Passage filtrer(MockHttpSession session) throws Exception {
        MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/api/session");
        if (session != null) {
            requete.setSession(session);
        }
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        MockFilterChain chaine = new MockFilterChain();
        filtre.doFilter(requete, reponse, chaine);
        return new Passage(reponse, chaine);
    }

    @Test
    @DisplayName("compte détruit : 401, session invalidée, contexte vidé, aucun contrôleur atteint")
    void compteDetruit() throws Exception {
        MockHttpSession session = sessionDe(ouverte(USAGER, ABITIBI));
        presents.remove("SQ-AT/" + USAGER);
        SecurityContextHolder.getContext().setAuthentication(ouverte(USAGER, ABITIBI));

        Passage passage = filtrer(session);

        assertThat(passage.reponse().getStatus()).isEqualTo(401);
        assertThat(passage.reponse().getHeader(RefusDeSession.ENTETE)).isEqualTo(FiltreSessionEnVigueur.REVOCATION);
        assertThat(passage.servie()).isFalse();
        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(questions).containsExactly("SQ-AT/" + USAGER);
        org.mockito.Mockito.verify(journal).fermeture(ABITIBI, USAGER, FermetureDeSession.COMPTE_RETIRE);
    }

    @Test
    @DisplayName("compte en vigueur : la requête passe et la session demeure")
    void compteEnVigueur() throws Exception {
        MockHttpSession session = sessionDe(ouverte(USAGER, ABITIBI));

        Passage passage = filtrer(session);

        assertThat(passage.servie()).isTrue();
        assertThat(passage.reponse().getStatus()).isEqualTo(200);
        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    @DisplayName("la même identité dans un autre établissement n'est pas le même compte")
    void autreEtablissement() throws Exception {
        MockHttpSession session = sessionDe(ouverte(USAGER, CAPITALE));

        Passage passage = filtrer(session);

        assertThat(passage.reponse().getStatus()).isEqualTo(401);
        assertThat(questions).containsExactly("SQ-CN/" + USAGER);
    }

    @Test
    @DisplayName("sans session, sans contexte de session, ou sans identité de la plateforme : rien n'est relu")
    void horsDeLaSession() throws Exception {
        MockHttpSession sansContexte = new MockHttpSession();
        sansContexte.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, "autre chose");
        MockHttpSession contexteVide = new MockHttpSession();
        contexteVide.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl());
        MockHttpSession autrePrincipal = sessionDe(new TestingAuthenticationToken("quelqu'un", null));

        for (MockHttpSession session : java.util.Arrays.asList(null, new MockHttpSession(), sansContexte, contexteVide,
                autrePrincipal)) {
            Passage passage = filtrer(session);
            assertThat(passage.servie()).isTrue();
            assertThat(passage.reponse().getStatus()).isEqualTo(200);
        }
        assertThat(questions).isEmpty();
    }

    @Test
    @DisplayName("session au dossier conservé : le compte du versé est relu, et la session tombe si la fusion est annulée")
    void sessionAuDossierConserve() throws Exception {
        String verse = USAGER;
        String conserve = "22222222-2222-4222-8222-222222222222";
        java.util.concurrent.atomic.AtomicBoolean fusionEnVigueur = new java.util.concurrent.atomic.AtomicBoolean(true);
        FiltreSessionEnVigueur avecFusions = new FiltreSessionEnVigueur((identite, etablissement) -> {
            questions.add(etablissement.code() + "/" + identite);
            return presents.contains(etablissement.code() + "/" + identite);
        }, (etablissement, dossier) -> fusionEnVigueur.get() && dossier.equals(verse) ? conserve : dossier,
                new FermetureDeSession(journal));
        UtilisateurTelesoin usager = new UtilisateurTelesoin(conserve, ABITIBI, Set.of(Role.ROLE_TS_USAGER), "Rita",
                verse);
        MockHttpSession session = sessionDe(new UsernamePasswordAuthenticationToken(usager, null, usager.autorites()));

        MockHttpServletResponse servie = new MockHttpServletResponse();
        MockFilterChain chaine = new MockFilterChain();
        avecFusions.doFilter(requete(session), servie,
                chaine);
        assertThat(chaine.getRequest()).isNotNull();
        assertThat(questions).containsExactly("SQ-AT/" + verse);

        fusionEnVigueur.set(false);
        MockHttpServletResponse refusee = new MockHttpServletResponse();
        avecFusions.doFilter(requete(session), refusee,
                new MockFilterChain());
        assertThat(refusee.getStatus()).isEqualTo(401);
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("une identité de compte nulle, venue d'une session sérialisée avant US-647, vaut l'identifiant")
    void identiteDuCompteParDefaut() {
        UtilisateurTelesoin ancienne = new UtilisateurTelesoin(USAGER, ABITIBI, Set.of(Role.ROLE_TS_USAGER), "Rita",
                null);

        assertThat(ancienne.identiteDuCompte()).isEqualTo(USAGER);
        assertThat(ancienne.porteLeDossierEnVigueur((etablissement, dossier) -> "autre")).isTrue();
    }
}
