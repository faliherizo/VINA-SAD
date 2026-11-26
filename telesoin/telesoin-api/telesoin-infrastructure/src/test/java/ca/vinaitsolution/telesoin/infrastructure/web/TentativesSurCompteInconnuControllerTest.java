package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.identite.ConsulterLesTentativesSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * US-508 (ADR-0130) — le point d'entrée du registre des tentatives sur compte inconnu : la période et la page de la
 * requête parviennent au cas d'utilisation, au contexte de la requête. Le refus d'un autre rôle et la trace au journal
 * sont éprouvés sur PostgreSQL ({@code TentativesSurCompteInconnuSurPostgresTest}) et par les scénarios des points
 * d'entrée.
 */
@DisplayName("Point d'entrée du registre des tentatives sur compte inconnu (US-508)")
class TentativesSurCompteInconnuControllerTest {

    @Test
    @DisplayName("période et page transmises; la page rendue dit ses bornes, son total et ses tentatives")
    void periodeEtPage() {
        List<Object[]> recus = new ArrayList<>();
        Clock horloge = Clock.fixed(Instant.parse("2026-11-20T15:00:00Z"), ZoneOffset.UTC);
        FournisseurContexte contexte = new FournisseurContexte(null) {
            @Override
            public ContexteAutorisation depuis(HttpServletRequest requete) {
                return new ContexteAutorisation("exploitation.a", IdentifiantEtablissement.capitaleNationale(),
                        Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
            }
        };
        TentativesSurCompteInconnuController controleur = new TentativesSurCompteInconnuController(
                new ConsulterLesTentativesSurCompteInconnu((FenetreTemporelle periode, Pagination pagination) -> {
                    recus.add(new Object[] {periode, pagination});
                    return Page.de(List.of(new TentativeSurCompteInconnu(new UUID(5, 1),
                            Instant.parse("2026-11-19T15:00:00Z"), "cd".repeat(32), "mot-de-passe", 2)), pagination, 51);
                }, horloge, ZoneId.of("America/Toronto")), contexte);

        ConsulterLesTentativesSurCompteInconnu.VueDesTentatives vue = controleur.pendant(new MockHttpServletRequest(),
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 19), 2, 25);

        assertThat(((Pagination) recus.getFirst()[1])).isEqualTo(new Pagination(2, 25));
        assertThat(((FenetreTemporelle) recus.getFirst()[0]).debut()).isEqualTo(Instant.parse("2026-11-01T04:00:00Z"));
        assertThat(vue.du()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(vue.pages()).isEqualTo(3);
        assertThat(vue.tentatives()).singleElement().satisfies(tentative ->
                assertThat(tentative.repetitions()).isEqualTo(2));
    }
}
