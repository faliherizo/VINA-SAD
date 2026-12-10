package ca.vinaitsolution.telesoin.application.bdd.tache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Documenter la réalisation d'une tâche » (lot E6, CE-01 à CE-06), sur doubles en mémoire.
 * L'heure est fixe et le fuseau de l'établissement est Toronto : une heure saisie se lit à ce fuseau.
 */
public class EtapesDeLaRealisationDesTaches {

    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final String CONSULTER = "prise-en-charge.taches.consulter";

    private final DepotsEnMemoire.Taches taches = new DepotsEnMemoire.Taches();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
    private LocalDate jour;
    private GererLesTaches gerer;
    private String tache;
    private Throwable refus;

    @Etantdonné("un usager suivi par une équipe, à la Capitale-Nationale, le {string} à 7 h, heure de Toronto")
    public void usagerSuivi(String date) {
        jour = LocalDate.parse(date);
        Clock horloge = Clock.fixed(jour.atTime(7, 0).atZone(TORONTO).toInstant(), TORONTO);
        DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
        organisation.enregistrerEquipe(Equipe.reconstituer(equipe, CAPITALE, null, "Équipe de soins à domicile",
                Set.of("inf.tremblay"), true));
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, equipe),
                horloge.instant().minusSeconds(86_400), "pilote.clinique"));
        gerer = new GererLesTaches(taches, episodes, organisation, new DepotsEnMemoire.Usagers(),
                new GererLesTaches.Regles(new CyclesDeVieDEssai(horloge).cycles(), etablissement -> true,
                        etablissement -> horloge, (contexte, porteur) -> true), horloge);
    }

    @Etantdonné("une tâche ponctuelle {string} ouverte par une intervenante de l'équipe, à échéance le {string}")
    public void tachePonctuelle(String libelle, String echeance) {
        tache = gerer.ouvrir(intervenante("inf.tremblay", CAPITALE), new GererLesTaches.CommandeOuverture(USAGER,
                libelle, LocalDate.parse(echeance).atTime(23, 59).atZone(TORONTO).toInstant(), null,
                OrigineTache.MANUELLE, null));
    }

    @Quand("l'intervenante termine la tâche avec le constat {string}, {int} minutes, réalisée à {string}")
    public void terminer(String constat, int minutes, String heure) {
        refus = catchThrowable(() -> gerer.transiter(intervenante("inf.tremblay", CAPITALE), tache,
                new GererLesTaches.Passage("TERMINER", null, new GererLesTaches.Realisation(constat, minutes,
                        LocalDateTime.of(jour, LocalTime.parse(heure))))));
    }

    @Quand("l'intervenante termine la tâche sans note de réalisation")
    public void terminerSansNote() {
        refus = catchThrowable(() -> gerer.transiter(intervenante("inf.tremblay", CAPITALE), tache,
                new GererLesTaches.Passage("TERMINER", null)));
    }

    @Quand("une intervenante d'un autre établissement termine la tâche avec une note")
    public void autreEtablissement() {
        refus = catchThrowable(() -> gerer.transiter(
                intervenante("inf.cote", IdentifiantEtablissement.abitibiTemiscamingue()), tache, achever()));
    }

    @Quand("une intervenante hors de l'équipe termine la tâche avec une note")
    public void horsEquipe() {
        refus = catchThrowable(() -> gerer.transiter(intervenante("inf.cote", CAPITALE), tache, achever()));
    }

    @Alors("la tâche de la file est {string}, à échéance le {string}")
    public void etatEtEcheance(String etat, String echeance) {
        etat(etat);
        assertThat(ligne().echeance().atZone(TORONTO).toLocalDate()).isEqualTo(LocalDate.parse(echeance));
    }

    @Alors("la tâche de la file est {string}")
    public void etat(String etat) {
        assertThat(ligne().libelleEtat()).isEqualTo(etat);
    }

    @Alors("la transition {string} demande une note de réalisation, {string} non")
    public void transitions(String acheve, String demarre) {
        assertThat(ligne().transitions()).anySatisfy(transition -> {
            assertThat(transition.code()).isEqualTo(acheve);
            assertThat(transition.realisationExigee()).isTrue();
        }).anySatisfy(transition -> {
            assertThat(transition.code()).isEqualTo(demarre);
            assertThat(transition.realisationExigee()).isFalse();
        });
    }

    @Alors("l'historique rend le constat {string}, {int} minutes, réalisée le {string} au fuseau {string}")
    public void historique(String constat, int minutes, String realiseeLe, String fuseau) {
        GererLesTaches.VueEtapeDeTache achevement = gerer.historique(intervenante("inf.tremblay", CAPITALE), tache)
                .transitions().getLast();
        assertThat(achevement.auteur()).isEqualTo("inf.tremblay");
        assertThat(achevement.realisation().constat()).isEqualTo(constat);
        assertThat(achevement.realisation().dureeEnMinutes()).isEqualTo(minutes);
        assertThat(achevement.realisation().realiseeLe()).isEqualTo(LocalDateTime.parse(realiseeLe));
        assertThat(achevement.realisation().fuseau()).isEqualTo(fuseau);
    }

    @Alors("la réalisation est refusée : {string}")
    public void refusee(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    @Alors("la tâche est introuvable pour elle")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("l'accès lui est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    private static GererLesTaches.Passage achever() {
        return new GererLesTaches.Passage("TERMINER", null, new GererLesTaches.Realisation("Fait", null, null));
    }

    /** Une intervenante dont le rôle limite les tâches à ses équipes (FONC-T01). */
    private static ContexteAutorisation intervenante(String compte, IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation(compte, etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT))
                .avecPermissions(Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES, CONSULTER))
                .avecPortee(Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES, CONSULTER));
    }

    private GererLesTaches.VueTache ligne() {
        return gerer.file(intervenante("inf.tremblay", CAPITALE), null, Pagination.premiere()).elements().getFirst();
    }
}
