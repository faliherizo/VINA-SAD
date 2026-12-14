package ca.vinaitsolution.telesoin.application.tache;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.usager.AvisALEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** L'avis de la représentation fait tâche : à l'équipe de l'épisode ouvert, sinon au porteur de secours (US-646). */
@DisplayName("Avis à l'équipe par une tâche (US-646)")
class TachesDesAvisDeRepresentationTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ES-AVIS");
    private static final ZoneId MONTREAL = ZoneId.of("America/Montreal");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), MONTREAL);
    private static final ContexteAutorisation SYSTEME = ContexteAutorisation.systeme(ICI);

    private final DepotsEnMemoire.Taches taches = new DepotsEnMemoire.Taches();
    private final DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
    private final TraductionDesLibelles libelles = cle -> Optional.ofNullable(Map.of(
            "tache.representation.revue-a-faire", "Revoir la représentation").get(cle));
    private final TachesDesAvisDeRepresentation avis = new TachesDesAvisDeRepresentation(taches, episodes,
            new TachesDesAvisDeRepresentation.Regles(new CyclesDeVieDEssai(HORLOGE).cycles(), libelles, etablissement -> HORLOGE));

    private static AvisALEquipe.Avis avis(IdentifiantUsager usager, AvisALEquipe.Nature nature, UUID fait) {
        return new AvisALEquipe.Avis(usager, nature, fait, "inf.julie", LocalDate.of(2027, 1, 13));
    }

    @Test
    @DisplayName("l'équipe responsable de l'épisode ouvert porte la tâche, échue au début du jour de l'établissement")
    void equipe() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        episodes.enregistrer(EpisodeSuivi.activer(OuvertureEpisode.priseEnCharge(usager, ICI, equipe),
                HORLOGE.instant(), "pilote"));

        avis.aviser(SYSTEME, avis(usager, AvisALEquipe.Nature.REVUE_A_FAIRE, UUID.randomUUID()));

        Tache tache = taches.contenu.get(0);
        assertThat(tache.equipeAssignee()).contains(equipe);
        assertThat(tache.assigneA()).isEmpty();
        assertThat(tache.libelle()).isEqualTo("Revoir la représentation");
        assertThat(tache.origine()).isEqualTo(OrigineTache.REPRESENTATION);
        assertThat(tache.echeance()).isEqualTo(Instant.parse("2027-01-13T05:00:00Z"));
    }

    @Test
    @DisplayName("sans épisode ouvert, la personne qui a désigné porte la tâche; le même fait ne la double pas")
    void porteurDeSecours() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        UUID fait = UUID.randomUUID();

        avis.aviser(SYSTEME, avis(usager, AvisALEquipe.Nature.SEUIL_D_AGE_ATTEINT, fait));
        avis.aviser(SYSTEME, avis(usager, AvisALEquipe.Nature.SEUIL_D_AGE_ATTEINT, fait));

        assertThat(taches.contenu).singleElement().satisfies(tache -> {
            assertThat(tache.assigneA()).contains("inf.julie");
            assertThat(tache.equipeAssignee()).isEmpty();
            assertThat(tache.faitDeclencheur()).contains(fait);
            assertThat(tache.libelle()).as("sans libellé rédigé, la clé plutôt que rien")
                    .isEqualTo("tache.representation.seuil-d-age-atteint");
        });
    }

    @Test
    @DisplayName("un épisode ouvert sans équipe responsable laisse la tâche au porteur de secours")
    void episodeSansEquipe() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        episodes.enregistrer(EpisodeSuivi.activer(OuvertureEpisode.priseEnCharge(usager, ICI, null),
                HORLOGE.instant(), "pilote"));

        avis.aviser(SYSTEME, avis(usager, AvisALEquipe.Nature.REPRESENTATION_ECHUE, UUID.randomUUID()));

        assertThat(taches.contenu).singleElement().satisfies(tache ->
                assertThat(tache.assigneA()).contains("inf.julie"));
    }
}
