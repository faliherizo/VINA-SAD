package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

@DisplayName("Fermeture de session journalisée (devis 18.13, ADR-0031)")
class FermetureDeSessionTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();

    private final JournalDesAuthentifications journal = mock(JournalDesAuthentifications.class);
    private final FermetureDeSession fermeture = new FermetureDeSession(journal);

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private static MockHttpSession sessionDe(String identite) {
        UtilisateurTelesoin utilisateur = new UtilisateurTelesoin(identite, SQ_CN, Set.of(Role.ROLE_TS_INTERVENANT),
                "Julie Tremblay");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(new UsernamePasswordAuthenticationToken(utilisateur, null,
                        utilisateur.autorites())));
        return session;
    }

    @Test
    @DisplayName("consigne la fermeture sous le compte de connexion, lu avant l'invalidation")
    void compteDeConnexion() {
        MockHttpSession session = sessionDe("identite-metier");
        session.setAttribute(EtablirLaSessionHttp.COMPTE_DE_CONNEXION, "inf.tremblay");

        fermeture.fermer(session, FermetureDeSession.DECONNEXION);

        assertThat(session.isInvalid()).isTrue();
        verify(journal).fermeture(SQ_CN, "inf.tremblay", "déconnexion");
    }

    @Test
    @DisplayName("à défaut de compte de connexion, l'identité déposée tient lieu d'auteur")
    void identiteDeposee() {
        MockHttpSession session = sessionDe("inf.gagnon");

        fermeture.fermer(session, FermetureDeSession.INACTIVITE);

        verify(journal).fermeture(SQ_CN, "inf.gagnon", "inactivité");
    }

    @Test
    @DisplayName("sans session ni identité, rien n'est imputé à personne, et le contexte est vidé")
    void sansIdentite() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("quelqu'un", null, Set.of()));
        MockHttpSession anonyme = new MockHttpSession();

        fermeture.fermer(null, FermetureDeSession.DECONNEXION);
        fermeture.fermer(anonyme, FermetureDeSession.REVALIDATION);

        assertThat(anonyme.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(journal, never()).fermeture(any(), any(), any());
    }
}
