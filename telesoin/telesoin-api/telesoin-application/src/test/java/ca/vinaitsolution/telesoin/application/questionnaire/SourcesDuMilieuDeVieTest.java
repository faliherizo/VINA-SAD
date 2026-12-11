package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur.LieuDeVie;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le milieu de vie en vigueur préremplit les formulaires (addenda 1, Q15; critère 4.4; US-614, ADR-0217). */
@DisplayName("Sources du milieu de vie (US-614)")
class SourcesDuMilieuDeVieTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation INF = new ContexteAutorisation("inf.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ZoneId GASPE = ZoneId.of("America/Toronto");
    /** Le 11 décembre à 03 h 30 UTC : encore le 10 décembre au calendrier de l'établissement. */
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T03:30:00Z");
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT, GASPE);
    private static final LocalDate DEPUIS = LocalDate.of(2026, 1, 5);

    private final IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());
    private final List<LocalDate> joursLus = new ArrayList<>();
    private final MilieuxDeVieEnVigueur milieux = (contexte, usager, jour) -> {
        joursLus.add(jour);
        return usager.equals(rita) ? Optional.of(new LieuDeVie("Résidence privée pour aînés (RPA) — Résidence des Pins",
                "300, boulevard de Gaspé, Gaspé", DEPUIS)) : Optional.empty();
    };
    private final SourcesDuMilieuDeVie sources = new SourcesDuMilieuDeVie(milieux, CALENDRIER);

    @Test
    @DisplayName("le milieu et son adresse au jour de la lecture dans l'établissement, datés de leur premier jour")
    void enVigueur() {
        Map<String, OrigineDuPreremplissage> lues = sources.lire(INF, rita,
                Set.of(SourcesDuMilieuDeVie.MILIEU_DE_VIE, SourcesDuMilieuDeVie.ADRESSE_DU_MILIEU), MAINTENANT);

        assertThat(lues.get(SourcesDuMilieuDeVie.MILIEU_DE_VIE).valeurLue())
                .isEqualTo("Résidence privée pour aînés (RPA) — Résidence des Pins");
        assertThat(lues.get(SourcesDuMilieuDeVie.ADRESSE_DU_MILIEU).valeurLue())
                .isEqualTo("300, boulevard de Gaspé, Gaspé");
        assertThat(lues.get(SourcesDuMilieuDeVie.MILIEU_DE_VIE).dateDeLaDonnee())
                .isEqualTo(DEPUIS.atStartOfDay(GASPE).toInstant());
        assertThat(joursLus).containsExactly(LocalDate.of(2026, 12, 10));
    }

    @Test
    @DisplayName("sans milieu déclaré, rien; sans source de la famille demandée, le port n'est pas lu")
    void rien() {
        assertThat(sources.lire(INF, new IdentifiantUsager(UUID.randomUUID()),
                Set.of(SourcesDuMilieuDeVie.MILIEU_DE_VIE), MAINTENANT)).isEmpty();
        joursLus.clear();
        assertThat(sources.lire(INF, rita, Set.of("USAGER.NOM"), MAINTENANT)).isEmpty();
        assertThat(joursLus).isEmpty();
        assertThat(sources.declarees()).hasSize(2);
    }
}
