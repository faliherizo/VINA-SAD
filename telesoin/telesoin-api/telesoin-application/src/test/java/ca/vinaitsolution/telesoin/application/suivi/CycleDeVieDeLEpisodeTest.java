package ca.vinaitsolution.telesoin.application.suivi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Suspension, réactivation et clôture d'un épisode de suivi.
 *
 * <p>La distinction qui porte tout : <strong>suspendre n'est pas clore</strong>. Une hospitalisation
 * de dix jours pendant lesquels l'usager ne mesure rien dégraderait son taux de transmission si
 * l'épisode restait actif — et l'évaluation conclurait à un défaut d'adhésion là où il y a eu un
 * séjour hospitalier.
 *
 * <p>Symétriquement, une clôture exige un motif <em>codifié</em>, jamais une note libre seule : les
 * questions 10 et 11 de l'avis demandent de compter les interruptions par cause, ce qu'un texte
 * libre ne permet pas.
 */
@DisplayName("Cycle de vie d'un épisode de suivi")
class CycleDeVieDeLEpisodeTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Episodes episodes;
    private GererEpisodeSuivi gerer;

    @BeforeEach
    void preparer() {
        episodes = new DepotsEnMemoire.Episodes();
        gerer = new GererEpisodeSuivi(episodes, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("inf.tremblay", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private void ouvrirUnEpisode(IdentifiantEtablissement etablissement) {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, etablissement, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
    }

    private EtatSuivi etatCourant() {
        return episodes.episodeOuvertDe(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER)
                .map(EpisodeSuivi::etat).orElse(null);
    }

    @Test
    @DisplayName("une suspension laisse l'épisode ouvert et consigne son motif")
    void suspendre() {
        ouvrirUnEpisode(CAPITALE);

        gerer.suspendre(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER,
                "Hospitalisation de dix jours");

        assertThat(etatCourant())
                .as("suspendu, non clos : l'épisode reste celui de l'usager")
                .isEqualTo(EtatSuivi.SUSPENDU);
    }

    @Test
    @DisplayName("une réactivation ramène l'épisode à l'état actif")
    void reactiver() {
        ouvrirUnEpisode(CAPITALE);
        gerer.suspendre(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER, "Hospitalisation");

        gerer.reactiver(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER);

        assertThat(etatCourant()).isEqualTo(EtatSuivi.ACTIF);
    }

    @Test
    @DisplayName("une clôture porte un motif codifié, et l'épisode cesse d'être ouvert")
    void clore() {
        ouvrirUnEpisode(CAPITALE);

        gerer.clore(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER,
                EtatSuivi.TERMINE_COMME_PREVU, "Objectifs atteints");

        assertThat(episodes.episodeOuvertDe(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER))
                .as("un épisode clos ne se retrouve plus parmi les ouverts")
                .isEmpty();
    }

    @Test
    @DisplayName("l'agent d'inscription peut aussi agir : il ouvre et ferme les suivis")
    void lAgentDInscriptionEstHabilite() {
        ouvrirUnEpisode(CAPITALE);

        gerer.suspendre(contexte(CAPITALE, Role.ROLE_TS_INSCRIPTION), USAGER, "En attente");

        assertThat(etatCourant()).isEqualTo(EtatSuivi.SUSPENDU);
    }

    @Test
    @DisplayName("sans habilitation, aucune des trois actions n'est permise")
    void sansHabilitation() {
        /*
         * Le refus vient avant la lecture de l'épisode : sans cela, un compte sans droit
         * apprendrait, par la différence entre « refusé » et « introuvable », si tel usager est
         * suivi dans cet établissement.
         */
        ouvrirUnEpisode(CAPITALE);
        ContexteAutorisation sansDroit = contexte(CAPITALE);

        assertThatThrownBy(() -> gerer.suspendre(sansDroit, USAGER, "Motif"))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.reactiver(sansDroit, USAGER))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.clore(sansDroit, USAGER, EtatSuivi.DECES, null))
                .isInstanceOf(AccesRefuse.class);
        assertThat(etatCourant()).isEqualTo(EtatSuivi.ACTIF);
    }

    @Test
    @DisplayName("un épisode d'un autre établissement est introuvable, non refusé")
    void episodeDUnAutreEtablissement() {
        /*
         * « Introuvable » plutôt qu'« interdit » : un refus confirmerait que cette personne est
         * suivie ailleurs, et l'on apprendrait par balayage qui est inscrit dans quel
         * établissement.
         */
        ouvrirUnEpisode(ABITIBI);

        assertThatThrownBy(() -> gerer.suspendre(
                contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER, "Motif"))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("sans épisode ouvert, il n'y a rien à suspendre")
    void sansEpisodeOuvert() {
        assertThatThrownBy(() -> gerer.suspendre(
                contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER, "Motif"))
                .isInstanceOf(RessourceIntrouvable.class)
                .hasMessageContaining("Aucun épisode");
    }
}
