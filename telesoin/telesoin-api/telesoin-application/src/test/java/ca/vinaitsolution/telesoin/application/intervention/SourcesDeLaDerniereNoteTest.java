package ca.vinaitsolution.telesoin.application.intervention;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteeHorsEquipeDEssai;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La dernière note d'intervention préremplit les formulaires, pour qui peut la lire (critère 4.4, US-614). */
@DisplayName("Sources de la dernière note d'intervention (US-614)")
class SourcesDeLaDerniereNoteTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation INF = new ContexteAutorisation("inf.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation SANS_LE_DOSSIER = new ContexteAutorisation("inf.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT), Set.of("questionnaires.formulaires.remplir"));
    /** Le 11 décembre à 02 h UTC : la visite a eu lieu le 10 décembre au soir, au calendrier de l'établissement. */
    private static final Instant VISITE = Instant.parse("2026-12-11T02:00:00Z");
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneId.of("America/Toronto"));
    private static final Set<String> LES_DEUX = Set.of(SourcesDeLaDerniereNote.DERNIERE_NOTE,
            SourcesDeLaDerniereNote.JOUR_DE_LA_DERNIERE_NOTE);

    private final IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());
    private final DepotsEnMemoire.Interventions notes = new DepotsEnMemoire.Interventions();
    private final PorteeHorsEquipeDEssai portee = new PorteeHorsEquipeDEssai();
    private final SourcesDeLaDerniereNote sources = new SourcesDeLaDerniereNote(notes, portee, CALENDRIER);

    private NoteIntervention consigner(String resume, Instant realiseeA) {
        NoteIntervention note = NoteIntervention.consigner(rita, ICI, new IdentifiantValeur(UUID.randomUUID()), resume,
                Duration.ofMinutes(30), null, "inf.roy", realiseeA, realiseeA.plusSeconds(600));
        notes.consigner(note);
        return note;
    }

    @Test
    @DisplayName("le résumé et le jour de la dernière intervention, datés de l'intervention")
    void derniere() {
        consigner("Visite de la semaine dernière", VISITE.minus(Duration.ofDays(7)));
        consigner("  Pansement refait, plaie propre.  ", VISITE);

        Map<String, OrigineDuPreremplissage> lues = sources.lire(INF, rita, LES_DEUX, MAINTENANT);

        assertThat(lues.get(SourcesDeLaDerniereNote.DERNIERE_NOTE).valeurLue()).isEqualTo("Pansement refait, plaie propre.");
        assertThat(lues.get(SourcesDeLaDerniereNote.JOUR_DE_LA_DERNIERE_NOTE).valeurLue()).isEqualTo("2026-12-10");
        assertThat(lues.get(SourcesDeLaDerniereNote.DERNIERE_NOTE).dateDeLaDonnee()).isEqualTo(VISITE);
    }

    @Test
    @DisplayName("une note longue se coupe à la longueur d'une réponse, avec une ellipse")
    void longue() {
        consigner("Observation. ".repeat(300), VISITE);

        String lue = sources.lire(INF, rita, Set.of(SourcesDeLaDerniereNote.DERNIERE_NOTE), MAINTENANT)
                .get(SourcesDeLaDerniereNote.DERNIERE_NOTE).valeurLue();

        assertThat(lue).hasSizeLessThanOrEqualTo(OrigineDuPreremplissage.LONGUEUR_LUE_MAXIMALE).endsWith("…");
    }

    @Test
    @DisplayName("sans la permission de consulter le dossier, ou hors de sa portée d'équipe, la source reste muette")
    void refusParDefaut() {
        consigner("Pansement refait.", VISITE);

        assertThat(sources.lire(SANS_LE_DOSSIER, rita, LES_DEUX, MAINTENANT)).isEmpty();
        portee.horsDeLaPortee.add(rita);
        assertThat(sources.lire(INF, rita, LES_DEUX, MAINTENANT)).isEmpty();
        assertThat(portee.permissionsVerifiees).containsExactly("dossier-sante.dossier.consulter");
    }

    @Test
    @DisplayName("sans note, ou sans source de la famille demandée, rien")
    void rien() {
        assertThat(sources.lire(INF, rita, LES_DEUX, MAINTENANT)).isEmpty();
        consigner("Pansement refait.", VISITE);
        assertThat(sources.lire(INF, rita, Set.of("USAGER.NOM"), MAINTENANT)).isEmpty();
        assertThat(sources.declarees()).hasSize(2);
    }
}
