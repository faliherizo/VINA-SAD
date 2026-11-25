package ca.vinaitsolution.telesoin.application.bdd.suivi;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.suivi.ConfierLesSuivis;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Étapes du transfert d'un épisode de suivi entre équipes (US-481, FONC-P10, ADR-0119). */
public class EtapesDuTransfertDUnEpisode {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final ContexteAutorisation COORDONNATRICE = new ContexteAutorisation("coord.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));

    private final DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final Map<String, IdentifiantEquipe> equipes = Map.of("Est", new IdentifiantEquipe(UUID.randomUUID()),
            "Ouest", new IdentifiantEquipe(UUID.randomUUID()), "Nord", new IdentifiantEquipe(UUID.randomUUID()));
    private final IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
    private final ConfierLesSuivis confier = new ConfierLesSuivis(episodes, organisation,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private RuntimeException refus;

    @Etantdonné("un épisode de suivi tenu par l'équipe {string}")
    public void episode(String equipe) {
        equipes.forEach((nom, identifiant) -> {
            Equipe une = Equipe.constituer(identifiant, ICI, "PS-" + nom, nom, Set.of("inf." + nom));
            if ("Nord".equals(nom)) {
                une.desactiver();
            }
            organisation.enregistrerEquipe(une);
        });
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, ICI, "MPOC", 1, equipes.get(equipe)),
                MAINTENANT, "inf.est"));
    }

    @Quand("la coordonnatrice transfère le suivi à l'équipe {string} pour {string}")
    public void transferer(String equipe, String motif) {
        try {
            confier.transferer(COORDONNATRICE, usager, equipes.get(equipe), motif);
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    private EpisodeSuivi episode() {
        return episodes.episodeOuvertDe(COORDONNATRICE, usager).orElseThrow();
    }

    @Alors("le suivi est tenu par l'équipe {string} et son historique dit {string}")
    public void tenu(String equipe, String motif) {
        assertThat(episode().equipeResponsable()).contains(equipes.get(equipe));
        assertThat(episode().transitions().getLast().note()).endsWith(motif);
    }

    @Alors("le transfert est refusé et le suivi est tenu par l'équipe {string}")
    public void refuse(String equipe) {
        assertThat(refus).isNotNull();
        assertThat(episode().equipeResponsable()).contains(equipes.get(equipe));
    }
}
