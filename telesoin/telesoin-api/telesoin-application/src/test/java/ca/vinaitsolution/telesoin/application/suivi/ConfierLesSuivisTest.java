package ca.vinaitsolution.telesoin.application.suivi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'épisode de suivi dans le transfert du suivi d'un usager (critère 5.12, ADR-0058) : il suit l'intervenant qui
 * reçoit dans son équipe quand celle-ci est sans ambiguïté, et reste en place, avec la raison, sinon.
 */
@DisplayName("Épisode de suivi dans un transfert de charge (critère 5.12)")
class ConfierLesSuivisTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final IdentifiantEquipe EST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe OUEST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe NORD = new IdentifiantEquipe(UUID.randomUUID());
    private static final ContexteAutorisation COORDONNATRICE = new ContexteAutorisation("coord.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private final DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final ConfierLesSuivis confier = new ConfierLesSuivis(episodes, organisation,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private final IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());

    @BeforeEach
    void preparer() {
        organisation.enregistrerEquipe(Equipe.constituer(EST, ICI, "PS-EST", "Soins infirmiers Est",
                Set.of("inf.tremblay", "inf.lavoie", "inf.multiple")));
        organisation.enregistrerEquipe(Equipe.constituer(OUEST, ICI, "PS-OUEST", "Soins infirmiers Ouest",
                Set.of("inf.gagnon", "inf.multiple")));
        Equipe dissoute = Equipe.constituer(NORD, ICI, "PS-NORD", "Équipe dissoute", Set.of("inf.seule"));
        dissoute.desactiver();
        organisation.enregistrerEquipe(dissoute);
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, ICI, "MPOC", 1, EST), MAINTENANT,
                "inf.tremblay"));
    }

    @Test
    @DisplayName("FONC-P10 : l'épisode passe directement à une autre équipe, motivé; une équipe dissoute, la même, ou "
            + "sans motif, refusé")
    void transfertEntreEquipes() {
        assertThatThrownBy(() -> confier.transferer(COORDONNATRICE, usager, OUEST, " "))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pourquoi");
        assertThatThrownBy(() -> confier.transferer(COORDONNATRICE, usager, NORD, "Déménagement"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("équipe active");
        assertThatThrownBy(() -> confier.transferer(COORDONNATRICE, usager, EST, "Déménagement"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà tenu");
        assertThatThrownBy(() -> confier.transferer(INFIRMIERE, usager, OUEST, "Déménagement"))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.AccesRefuse.class);
        assertThatThrownBy(() -> confier.transferer(COORDONNATRICE, new IdentifiantUsager(UUID.randomUUID()), OUEST,
                "Déménagement")).isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);
        assertThatThrownBy(() -> confier.transferer(COORDONNATRICE, usager,
                new IdentifiantEquipe(UUID.randomUUID()), "Déménagement")).isInstanceOf(RegleMetierViolee.class);

        confier.transferer(COORDONNATRICE, usager, OUEST, "  Déménagement à l'ouest ");

        EpisodeSuivi episode = episodes.episodeOuvertDe(COORDONNATRICE, usager).orElseThrow();
        assertThat(episode.equipeResponsable()).contains(OUEST);
        assertThat(episode.transitions().getLast().note()).endsWith("— Déménagement à l'ouest");
    }

    @Test
    @DisplayName("l'intervenante qui reçoit, d'une autre équipe, emporte le suivi dans la sienne, motif à l'historique")
    void passeALEquipeDeLEntrante() {
        ConfierLesSuivis.SuiviAConfier aConfier = confier.aConfier(COORDONNATRICE, usager, "inf.gagnon").orElseThrow();
        assertThat(aConfier.equipe()).isEqualTo("Soins infirmiers Ouest");
        assertThat(aConfier.empechement()).isEmpty();

        confier.confier(COORDONNATRICE, usager, "inf.gagnon", "Départ à la retraite");

        EpisodeSuivi episode = episodes.episodeOuvertDe(COORDONNATRICE, usager).orElseThrow();
        assertThat(episode.equipeResponsable()).contains(OUEST);
        assertThat(episode.transitions().getLast().note()).endsWith("— Départ à la retraite");
        assertThat(episode.transitions().getLast().auteur()).isEqualTo("coord.roy");
        assertThat(confier.aConfier(COORDONNATRICE, usager, "inf.gagnon")).isEmpty();
    }

    @Test
    @DisplayName("rien à faire si l'intervenante qui reçoit est de la même équipe, ou si l'usager n'a pas de suivi ouvert")
    void rienAConfier() {
        assertThat(confier.aConfier(COORDONNATRICE, usager, "inf.lavoie")).isEmpty();
        assertThat(confier.aConfier(COORDONNATRICE, new IdentifiantUsager(UUID.randomUUID()), "inf.gagnon")).isEmpty();
        assertThatThrownBy(() -> confier.confier(COORDONNATRICE, usager, "inf.lavoie", "Répartition"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'a pas à changer d'équipe");
    }

    @Test
    @DisplayName("sans équipe active, ou avec plusieurs, le suivi reste à son équipe et l'aperçu dit pourquoi")
    void equipeAmbigue() {
        assertThat(confier.aConfier(COORDONNATRICE, usager, "inf.seule").orElseThrow().empechement())
                .hasValueSatisfying(raison -> assertThat(raison).contains("d'aucune équipe active"));
        // Membre de plusieurs équipes, dont la responsable : le suivi lui est déjà visible.
        assertThat(confier.aConfier(COORDONNATRICE, usager, "inf.multiple")).isEmpty();
        assertThatThrownBy(() -> confier.confier(COORDONNATRICE, usager, "inf.seule", "Répartition"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("d'aucune équipe active");
        assertThat(episodes.episodeOuvertDe(COORDONNATRICE, usager).orElseThrow().equipeResponsable()).contains(EST);
    }

    @Test
    @DisplayName("membre de plusieurs équipes dont aucune n'est la responsable : le choix reste à faire")
    void plusieursEquipes() {
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), ICI, "PS-SUD",
                "Soins infirmiers Sud", Set.of("inf.gagnon")));
        assertThat(confier.aConfier(COORDONNATRICE, usager, "inf.gagnon").orElseThrow().empechement())
                .hasValueSatisfying(raison -> assertThat(raison).contains("plusieurs équipes"));
    }

    @Test
    @DisplayName("un épisode sans équipe responsable n'a rien à suivre")
    void sansEquipe() {
        IdentifiantUsager autre = new IdentifiantUsager(UUID.randomUUID());
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(autre, ICI, "MPOC", 1, null), MAINTENANT,
                "inf.tremblay"));
        assertThat(confier.aConfier(COORDONNATRICE, autre, "inf.gagnon")).isEmpty();
    }

    @Test
    @DisplayName("un motif trop long pour l'historique est abrégé")
    void motifAbrege() {
        confier.confier(COORDONNATRICE, usager, "inf.gagnon", "x".repeat(2000));
        String note = episodes.episodeOuvertDe(COORDONNATRICE, usager).orElseThrow().transitions().getLast().note();
        assertThat(note).endsWith("…").hasSizeLessThan(1024);
        confier.confier(COORDONNATRICE, usager, "inf.tremblay", null);
        assertThat(episodes.episodeOuvertDe(COORDONNATRICE, usager).orElseThrow().equipeResponsable()).contains(EST);
    }

    @Test
    @DisplayName("refus par défaut : gérer un suivi ne suffit pas à le réattribuer à une autre équipe")
    void refusParDefaut() {
        assertThat(confier.estPermis(COORDONNATRICE)).isTrue();
        assertThat(confier.estPermis(INFIRMIERE)).isFalse();
        assertThatThrownBy(() -> confier.aConfier(INFIRMIERE, usager, "inf.gagnon")).isInstanceOf(AccesRefuse.class);
    }
}
