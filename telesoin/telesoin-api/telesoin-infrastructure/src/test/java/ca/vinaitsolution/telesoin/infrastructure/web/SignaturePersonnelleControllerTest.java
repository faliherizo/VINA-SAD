package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.signature.SignerEnPersonne;
import ca.vinaitsolution.telesoin.application.signature.SignerLesDocuments;
import ca.vinaitsolution.telesoin.application.signature.VuesDesSignatures.VueDeLaSession;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

@DisplayName("Devis 4.8 — points d'entrée de la signature personnelle (ADR-0126)")
class SignaturePersonnelleControllerTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-26T15:00:00Z");
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    private final SignerEnPersonne enPersonne = mock(SignerEnPersonne.class);
    private final FournisseurContexte contextes = mock(FournisseurContexte.class);
    private final SignaturePersonnelleController controleur = new SignaturePersonnelleController(enPersonne, contextes,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private final UUID usager = UUID.randomUUID();

    private PreuveDAuthentification ouvrirAvec(MockHttpServletRequest requete) {
        when(contextes.depuis(requete)).thenReturn(CONTEXTE);
        when(enPersonne.ouvrir(any(), any(), any(), any(), any(), any())).thenReturn(new VueDeLaSession("e", Etape.SIGNATURE,
                "https://s/integre/x", "https://s", MAINTENANT));
        assertThat(controleur.ouvrir(requete, usager, "version-de-plan", "p-v1",
                new SignaturePersonnelleController.Ouverture(Etape.SIGNATURE)).enveloppe()).isEqualTo("e");
        ArgumentCaptor<PreuveDAuthentification> preuve = ArgumentCaptor.forClass(PreuveDAuthentification.class);
        verify(enPersonne).ouvrir(eq(CONTEXTE), eq(new IdentifiantUsager(usager)),
                eq(new SignerLesDocuments.Designation("version-de-plan", "p-v1")), eq(Etape.SIGNATURE), preuve.capture(),
                any(Locale.class));
        return preuve.getValue();
    }

    @Test
    @DisplayName("l'ouverture atteste la preuve de la session : son instant et ses méthodes")
    void preuveDeLaSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        EtablirLaSessionHttp.constaterUneReauthentification(requete.getSession(true), MAINTENANT.minusSeconds(40));
        EtablirLaSessionHttp.constaterLesMethodes(requete.getSession(), Set.of("pwd", "otp"));

        assertThat(ouvrirAvec(requete)).isEqualTo(new PreuveDAuthentification(MAINTENANT.minusSeconds(40),
                Set.of("pwd", "otp")));
    }

    @Test
    @DisplayName("identité de développement, sans session : aucune méthode attestée")
    void sansSession() {
        assertThat(ouvrirAvec(new MockHttpServletRequest())).isEqualTo(new PreuveDAuthentification(MAINTENANT, Set.of()));
    }

    @Test
    @DisplayName("conclure et annuler désignent l'enveloppe et le document")
    void conclureEtAnnuler() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        when(contextes.depuis(requete)).thenReturn(CONTEXTE);
        String enveloppe = UUID.randomUUID().toString();

        controleur.conclure(requete, usager, "version-de-plan", "p-v1", enveloppe);
        controleur.annuler(requete, usager, "version-de-plan", "p-v1", enveloppe);

        verify(enPersonne).conclure(CONTEXTE, new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation("version-de-plan", "p-v1"), new EnveloppeDeSignature(enveloppe));
        verify(enPersonne).annuler(CONTEXTE, new IdentifiantUsager(usager),
                new SignerLesDocuments.Designation("version-de-plan", "p-v1"), new EnveloppeDeSignature(enveloppe));
    }

    @Test
    @DisplayName("conflit : 409; fournisseur injoignable : 503, rien n'est consigné")
    void erreurs() {
        assertThat(controleur.enConflit(new ActeDeSignatureEnConflit("Pas signée.")).getStatus())
                .isEqualTo(HttpStatus.CONFLICT.value());
        var indisponible = controleur.indisponible(new SignatureElectroniqueIndisponible("VinaSign ne répond pas."));
        assertThat(indisponible.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(indisponible.getDetail()).endsWith("Aucun acte n'a été consigné.");
    }

    @Test
    @DisplayName("une réauthentification efface les méthodes précédentes tant que les siennes ne sont pas dites")
    void reauthentification() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        EtablirLaSessionHttp.constaterLesMethodes(requete.getSession(true), Set.of("pwd", "otp"));
        EtablirLaSessionHttp.constaterUneReauthentification(requete.getSession(), MAINTENANT);

        assertThat(EtablirLaSessionHttp.preuve(requete.getSession())).contains(new PreuveDAuthentification(MAINTENANT,
                Set.of()));
        assertThat(EtablirLaSessionHttp.preuve(null)).isEmpty();
        assertThat(EtablirLaSessionHttp.preuve(new MockHttpServletRequest().getSession(true))).isEmpty();
    }
}
