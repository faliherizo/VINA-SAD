package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.plateforme.GererLesJoursFeries;
import ca.vinaitsolution.telesoin.application.plateforme.JoursFeriesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * ADR-0192 — les points d'entrée des jours fériés transmettent la requête au cas d'utilisation, au contexte de la
 * requête. Les refus, la validation, la trace au journal et la base sont éprouvés sur PostgreSQL
 * ({@code JoursFeriesSurPostgresTest}) et par les scénarios des points d'entrée.
 */
@DisplayName("Points d'entrée des jours fériés (ADR-0192)")
class JoursFeriesControllerTest {

    private static final Instant MAINTENANT = Instant.parse("2027-06-01T15:00:00Z");

    private static final FournisseurContexte CONTEXTE = new FournisseurContexte(null) {
        @Override
        public ContexteAutorisation depuis(HttpServletRequest requete) {
            return new ContexteAutorisation("exploitation.a", IdentifiantEtablissement.capitaleNationale(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
        }
    };

    @Test
    @DisplayName("inscrire, lister puis retirer, sous le compte de la requête")
    void parcours() {
        JoursFeriesEnMemoire depot = new JoursFeriesEnMemoire();
        JoursFeriesController controleur = new JoursFeriesController(new GererLesJoursFeries(depot,
                Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"))), CONTEXTE);
        MockHttpServletRequest requete = new MockHttpServletRequest();

        GererLesJoursFeries.VueJourFerie inscrit = controleur.inscrire(requete,
                new JoursFeriesController.DemandeDeJourFerie(LocalDate.of(2027, 12, 25), "Noël", "Christmas Day"));
        assertThat(inscrit.inscritPar()).isEqualTo("exploitation.a");
        assertThat(controleur.lister(requete).jours()).singleElement()
                .extracting(GererLesJoursFeries.VueJourFerie::libelleEnAnglais).isEqualTo("Christmas Day");

        controleur.retirer(requete, LocalDate.of(2027, 12, 25));

        assertThat(controleur.lister(requete).jours()).isEmpty();
    }
}
