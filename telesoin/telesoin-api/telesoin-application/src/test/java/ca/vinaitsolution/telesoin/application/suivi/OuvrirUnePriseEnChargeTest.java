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
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerHorsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Ouvrir une prise en charge sans télésurveillance (ADR-0166, addenda no 1 réponse 14)")
class OuvrirUnePriseEnChargeTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GA");
    private static final IdentifiantEtablissement VOISIN = new IdentifiantEtablissement("SQ-BSL");
    private static final Instant MAINTENANT = Instant.parse("2026-11-30T15:00:00Z");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe INACTIVE = new IdentifiantEquipe(UUID.randomUUID());
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Usagers usagers;
    private OuvrirUnePriseEnCharge cas;
    private IdentifiantUsager louise;

    @BeforeEach
    void preparer() {
        episodes = new DepotsEnMemoire.Episodes();
        usagers = new DepotsEnMemoire.Usagers();
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EQUIPE, ICI, "CLSC-NORD", "Soutien à domicile",
                Set.of("inf.tremblay")));
        Equipe inactive = Equipe.constituer(INACTIVE, ICI, "CLSC-NORD", "Ancienne équipe", Set.of("inf.roy"));
        inactive.desactiver();
        organisation.enregistrerEquipe(inactive);
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                "Tremblay", "Louise", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "admin");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        cas = new OuvrirUnePriseEnCharge(episodes, usagers, organisation, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("ouvre un épisode sans protocole, tenu par l'équipe, au nom de qui l'ouvre")
    void ouvre() {
        UUID identifiant = cas.executer(INTERVENANTE, louise, EQUIPE);

        EpisodeSuivi episode = episodes.episodeOuvert(louise).orElseThrow();
        assertThat(episode.identifiant()).isEqualTo(identifiant);
        assertThat(episode.protocole()).isEmpty();
        assertThat(episode.equipeResponsable()).contains(EQUIPE);
        assertThat(episode.etablissement()).isEqualTo(ICI);
        assertThat(episode.etat()).isEqualTo(EtatSuivi.ACTIF);
        assertThat(episode.activeA()).isEqualTo(MAINTENANT);
        assertThat(episode.transitions()).singleElement()
                .satisfies(transition -> assertThat(transition.auteur()).isEqualTo("inf.tremblay"));
    }

    @Test
    @DisplayName("refuse une seconde prise en charge : le suivi se réattribue")
    void refuseUneSeconde() {
        cas.executer(INTERVENANTE, louise, EQUIPE);

        assertThatThrownBy(() -> cas.executer(INTERVENANTE, louise, EQUIPE))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Cet usager est déjà pris en charge : réattribuez son suivi plutôt que d'en ouvrir un "
                        + "second.");
    }

    @Test
    @DisplayName("refuse une équipe inactive ou inconnue de l'établissement")
    void refuseUneEquipeInactive() {
        assertThatThrownBy(() -> cas.executer(INTERVENANTE, louise, INACTIVE))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("L'équipe de la prise en charge n'existe pas dans l'établissement, ou n'est plus active.");
        assertThatThrownBy(() -> cas.executer(INTERVENANTE, louise, new IdentifiantEquipe(UUID.randomUUID())))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(episodes.episodeOuvert(louise)).isEmpty();
    }

    @Test
    @DisplayName("refuse un usager d'un autre établissement, et qui n'a pas la permission")
    void refuseHorsPortee() {
        ContexteAutorisation voisine = new ContexteAutorisation("inf.roy", VOISIN, Set.of(),
                Set.of(Role.ROLE_TS_INTERVENANT));
        assertThatThrownBy(() -> cas.executer(voisine, louise, EQUIPE)).isInstanceOf(UsagerHorsDeLEtablissement.class);
        ContexteAutorisation usagere = new ContexteAutorisation("louise", ICI, Set.of(), Set.of(Role.ROLE_TS_USAGER));
        assertThatThrownBy(() -> cas.executer(usagere, louise, EQUIPE)).isInstanceOf(AccesRefuse.class);
        assertThat(episodes.episodeOuvert(louise)).isEmpty();
    }
}
