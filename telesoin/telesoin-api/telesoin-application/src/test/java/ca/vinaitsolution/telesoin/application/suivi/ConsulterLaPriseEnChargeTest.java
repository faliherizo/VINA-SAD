package ca.vinaitsolution.telesoin.application.suivi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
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

@DisplayName("Consulter la prise en charge d'un usager (ADR-0166)")
class ConsulterLaPriseEnChargeTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GA");
    private static final Instant MAINTENANT = Instant.parse("2026-11-30T15:00:00Z");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private DepotsEnMemoire.Episodes episodes;
    private ConsulterLaPriseEnCharge cas;

    @BeforeEach
    void preparer() {
        episodes = new DepotsEnMemoire.Episodes();
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EQUIPE, ICI, "CLSC-NORD", "Soutien à domicile",
                Set.of("inf.tremblay")));
        cas = new ConsulterLaPriseEnCharge(episodes,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), Clock.fixed(MAINTENANT, ZoneOffset.UTC)),
                organisation);
    }

    @Test
    @DisplayName("rend l'équipe responsable, l'état et la date d'ouverture")
    void rendLaPriseEnCharge() {
        EpisodeSuivi episode = EpisodeSuivi.activer(OuvertureEpisode.priseEnCharge(LOUISE, ICI, EQUIPE), MAINTENANT,
                "inf.tremblay");
        episodes.enregistrer(episode);

        assertThat(cas.executer(INTERVENANTE, LOUISE)).contains(new ConsulterLaPriseEnCharge.VuePriseEnCharge(
                episode.identifiant().toString(), EQUIPE.toString(), "Soutien à domicile",
                episode.etat().libelle(), MAINTENANT));
    }

    @Test
    @DisplayName("sans équipe : l'usager relève de tout l'établissement, et la vue le dit")
    void sansEquipe() {
        episodes.enregistrer(EpisodeSuivi.activer(OuvertureEpisode.priseEnCharge(LOUISE, ICI, null), MAINTENANT,
                "inf.tremblay"));

        assertThat(cas.executer(INTERVENANTE, LOUISE)).hasValueSatisfying(vue -> {
            assertThat(vue.equipe()).isNull();
            assertThat(vue.libelleEquipe()).isNull();
        });
    }

    @Test
    @DisplayName("aucune prise en charge ouverte : rien")
    void aucune() {
        assertThat(cas.executer(INTERVENANTE, LOUISE)).isEmpty();
    }

    @Test
    @DisplayName("refusée à qui ne peut consulter le dossier")
    void refusee() {
        ContexteAutorisation sansDroit = new ContexteAutorisation("x", ICI, Set.of(), Set.of(Role.ROLE_TS_PARC));

        assertThatThrownBy(() -> cas.executer(sansDroit, LOUISE)).isInstanceOf(AccesRefuse.class);
    }
}
