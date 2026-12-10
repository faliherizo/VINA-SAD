package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.PresenceDeLIntervenant;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.VueSessionSurPlace;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

@DisplayName("Devis 7.6 — points d'entrée de la signature de l'usager sur place (ADR-0209)")
class SignatureSurPlaceControllerTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-10T15:00:00Z");
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    private final SignatureSurPlaceDeLUsager surPlace = mock(SignatureSurPlaceDeLUsager.class);
    private final FournisseurContexte contextes = mock(FournisseurContexte.class);
    private final SignatureSurPlaceController controleur = new SignatureSurPlaceController(surPlace, contextes,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private final CommandeConstat commande = mock(CommandeConstat.class);

    private PresenceDeLIntervenant ouvrirAvec(MockHttpServletRequest requete) {
        when(contextes.depuis(requete)).thenReturn(CONTEXTE);
        when(surPlace.ouvrir(any(), any(), any(), any())).thenReturn(new VueSessionSurPlace("env-1",
                "https://s/integre/x", "https://s", MAINTENANT.plusSeconds(900)));
        assertThat(controleur.ouvrir(requete, "o1", commande).enveloppe()).isEqualTo("env-1");
        ArgumentCaptor<PresenceDeLIntervenant> presence = ArgumentCaptor.forClass(PresenceDeLIntervenant.class);
        verify(surPlace).ouvrir(eq(CONTEXTE), eq("o1"), eq(commande), presence.capture());
        return presence.getValue();
    }

    @Test
    @DisplayName("l'ouverture atteste l'intervenant présent par la preuve de sa session, dans la langue de la requête")
    void preuveDeLaSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addPreferredLocale(Locale.ENGLISH);
        EtablirLaSessionHttp.constaterUneReauthentification(requete.getSession(true), MAINTENANT.minusSeconds(40));
        EtablirLaSessionHttp.constaterLesMethodes(requete.getSession(), Set.of("pwd", "otp"));

        assertThat(ouvrirAvec(requete)).isEqualTo(new PresenceDeLIntervenant(MAINTENANT.minusSeconds(40),
                Set.of("pwd", "otp"), "en"));
    }

    @Test
    @DisplayName("identité de développement, sans session : l'instant présent, aucune méthode attestée")
    void sansSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addPreferredLocale(Locale.CANADA_FRENCH);

        assertThat(ouvrirAvec(requete)).isEqualTo(new PresenceDeLIntervenant(MAINTENANT, Set.of(), "fr"));
    }

    @Test
    @DisplayName("l'annulation nomme l'occurrence, l'enveloppe et la confirmation présentée")
    void annuler() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        when(contextes.depuis(requete)).thenReturn(CONTEXTE);

        controleur.annuler(requete, "o1", "env-1", commande);

        verify(surPlace).annuler(CONTEXTE, "o1", "env-1", commande);
    }

    @Test
    @DisplayName("fournisseur injoignable : 503, rien n'est ouvert")
    void indisponible() {
        var probleme = controleur.indisponible(new SignatureElectroniqueIndisponible("VinaSign ne répond pas."));

        assertThat(probleme.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(probleme.getDetail()).isEqualTo("VinaSign ne répond pas.");
    }
}
