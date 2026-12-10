package ca.vinaitsolution.telesoin.application.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cohorte.ConsulterCohorte;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * FONC-T01 — portée d'équipe sur les listes et les lectures : un rôle limité à l'équipe ne voit, dans
 * la file d'alertes, la cohorte et la file des tâches, que les usagers de ses équipes actives, et
 * l'adresse du dossier d'un autre ne l'ouvre pas. Une donnée sans équipe responsable lui reste
 * fermée. La portée de l'établissement — celle des rôles de départ — n'en est pas affectée.
 */
@DisplayName("Listes et lectures — portée d'équipe (FONC-T01)")
class PorteeDesListesTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-17T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEquipe EST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe OUEST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe NORD = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantUsager DE_L_EST = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager DE_L_OUEST = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager DU_NORD = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager SANS_EQUIPE = new IdentifiantUsager(UUID.randomUUID());

    private static final String ALERTES = "telesurveillance.alertes.consulter";
    private static final String COHORTE = "telesurveillance.cohorte.consulter";
    private static final String TACHES = "prise-en-charge.taches.consulter";
    private static final String COMPTER = "prise-en-charge.taches.compter";
    private static final String DOSSIER = "dossier-sante.dossier.consulter";
    private static final Set<String> LECTURES = Set.of(ALERTES, COHORTE, TACHES, COMPTER, DOSSIER);

    private final CyclesDeVieDEssai cyclesDEssai = new CyclesDeVieDEssai(HORLOGE);
    private DepotsEnMemoire.Alertes alertes;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Taches taches;
    private DepotsEnMemoire.Organisation organisation;
    private PorteeDesEquipes portee;

    @BeforeEach
    void preparer() {
        alertes = new DepotsEnMemoire.Alertes();
        episodes = new DepotsEnMemoire.Episodes();
        taches = new DepotsEnMemoire.Taches();
        organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EST, CAPITALE, "PS-EST", "Équipe Est", Set.of("inf.roy")));
        organisation.enregistrerEquipe(Equipe.constituer(OUEST, CAPITALE, "PS-OUEST", "Équipe Ouest",
                Set.of("inf.ly")));
        Equipe nord = Equipe.constituer(NORD, CAPITALE, "PS-NORD", "Équipe Nord", Set.of("inf.roy"));
        nord.desactiver();
        organisation.enregistrerEquipe(nord);
        portee = new PorteeDesEquipes(organisation);

        suivre(DE_L_EST, EST);
        suivre(DE_L_OUEST, OUEST);
        suivre(DU_NORD, NORD);
        suivre(SANS_EQUIPE, null);
    }

    /** Une personne qui tient les lectures d'un rôle personnalisé, limité ou non à ses équipes. */
    private static ContexteAutorisation personnalise(String compte, boolean limiteALEquipe) {
        ContexteAutorisation resolu = new ContexteAutorisation(compte, CAPITALE, Set.of(), Set.of(Role.ROLE_TS_PARC))
                .avecPermissions(LECTURES);
        return limiteALEquipe ? resolu.avecPortee(LECTURES) : resolu;
    }

    private void suivre(IdentifiantUsager usager, IdentifiantEquipe equipe) {
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, CAPITALE, "MPOC-STD", 1, equipe),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote"));
        alertes.enregistrer(Alerte.generer(new SignalementAlerte(usager, CAPITALE, "SPO2-BAS", "Saturation basse",
                NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE, new BigDecimal("87"), Seuil.auMoins(92), 1,
                UUID.randomUUID(), equipe), MAINTENANT.minus(Duration.ofHours(1))));
    }

    @Test
    @DisplayName("la portée d'une permission : l'établissement, ou les seules équipes actives de la personne")
    void porteeDUnePermission() {
        assertThat(portee.de(personnalise("inf.roy", false), ALERTES)).isEqualTo(PorteeDeLecture.toutLEtablissement());
        assertThat(portee.de(personnalise("inf.roy", true), ALERTES)).isEqualTo(PorteeDeLecture.equipes(Set.of(EST)));
        assertThat(portee.de(personnalise("inf.sans-equipe", true), ALERTES).equipes()).isEmpty();
    }

    @Test
    @DisplayName("hors de ses équipes, ou sans équipe responsable, la lecture est refusée en le disant")
    void exiger() {
        portee.exiger(personnalise("inf.roy", true), DOSSIER, Optional.of(EST));
        portee.exiger(personnalise("inf.roy", false), DOSSIER, Optional.empty());

        assertThatThrownBy(() -> portee.exiger(personnalise("inf.roy", true), DOSSIER, Optional.of(OUEST)))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("vos équipes");
        assertThatThrownBy(() -> portee.exiger(personnalise("inf.roy", true), DOSSIER, Optional.empty()))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("file d'alertes : seules celles de ses équipes actives, et les indicateurs ne comptent qu'elles")
    void fileDAlertes() {
        ConsulterFileAlertes file = new ConsulterFileAlertes(alertes, episodes, portee, HORLOGE);

        ConsulterFileAlertes.FileAlertes deLEquipe = file.executer(personnalise("inf.roy", true), null,
                Pagination.premiere());
        assertThat(deLEquipe.page().elements()).extracting(ConsulterFileAlertes.LigneFile::usager)
                .containsExactly(DE_L_EST.toString());
        assertThat(deLEquipe.page().total()).isEqualTo(1);
        assertThat(deLEquipe.indicateurs().total()).isEqualTo(1);

        ConsulterFileAlertes.FileAlertes etablissement = file.executer(personnalise("inf.roy", false), null,
                Pagination.premiere());
        assertThat(etablissement.page().total()).isEqualTo(4);
        assertThat(etablissement.indicateurs().total()).isEqualTo(4);
    }

    @Test
    @DisplayName("alertes d'un usager : ouvertes par son épisode, refusées hors de ses équipes")
    void alertesDUnUsager() {
        ConsulterFileAlertes file = new ConsulterFileAlertes(alertes, episodes, portee, HORLOGE);

        assertThat(file.parUsager(personnalise("inf.roy", true), DE_L_EST, 10)).hasSize(1);
        assertThat(file.parUsager(personnalise("inf.roy", false), DE_L_OUEST, 10)).hasSize(1);
        assertThatThrownBy(() -> file.parUsager(personnalise("inf.roy", true), DE_L_OUEST, 10))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> file.parUsager(personnalise("inf.roy", true), DU_NORD, 10))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> file.parUsager(personnalise("inf.roy", true), SANS_EQUIPE, 10))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("cohorte : seuls les épisodes de ses équipes actives, total compris")
    void cohorte() {
        ConsulterCohorte cohorte = new ConsulterCohorte(episodes, new DepotsEnMemoire.Usagers(), portee, HORLOGE);
        CritereCohorte tous = new CritereCohorte(null, Set.of(), null);

        assertThat(cohorte.executer(personnalise("inf.ly", true), tous, Pagination.premiere()).elements())
                .extracting(ConsulterCohorte.LigneCohorte::usager).containsExactly(DE_L_OUEST.toString());
        assertThat(cohorte.executer(personnalise("inf.ly", false), tous, Pagination.premiere()).total())
                .isEqualTo(4);
    }

    @Test
    @DisplayName("file des tâches et ses compteurs : seules les tâches portées par ses équipes actives")
    void fileDesTaches() {
        GererLesTaches gerer = new GererLesTaches(taches, episodes, organisation,
                new DepotsEnMemoire.Usagers(),
                new GererLesTaches.Regles(cyclesDEssai.cycles(), etablissement -> true,
                        etablissement -> HORLOGE, (contexte, porteur) -> true), HORLOGE);
        ContexteAutorisation auteur = new ContexteAutorisation("pilote", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_INTERVENANT)).avecPermissions(Set.of("prise-en-charge.taches.gerer"));
        for (IdentifiantUsager usager : Set.of(DE_L_EST, DE_L_OUEST, DU_NORD, SANS_EQUIPE)) {
            gerer.ouvrir(auteur, new GererLesTaches.CommandeOuverture(usager, "Rappeler",
                    MAINTENANT.plus(Duration.ofDays(1)), null, OrigineTache.MANUELLE, null));
        }

        assertThat(gerer.file(personnalise("inf.roy", true), null, Pagination.premiere()).elements())
                .extracting(GererLesTaches.VueTache::usager).containsExactly(DE_L_EST.toString());
        assertThat(gerer.compteurs(personnalise("inf.roy", true)).ouvertes()).isEqualTo(1);
        assertThat(gerer.file(personnalise("inf.roy", false), null, Pagination.premiere()).total())
                .isEqualTo(4);
        assertThat(gerer.compteurs(personnalise("inf.roy", false)).ouvertes()).isEqualTo(4);
    }

    @Test
    @DisplayName("dossier : son adresse n'ouvre pas l'usager d'une autre équipe, ni celui sans équipe")
    void dossier() {
        ConsulterDossierUsager dossier = new ConsulterDossierUsager(episodes,
                new ConsulterDossierUsager.Lectures(new DepotsEnMemoire.Mesures(),
                        new DepotsEnMemoire.MesuresAttendues(), alertes, new DepotsEnMemoire.Protocoles()),
                portee, HORLOGE);

        assertThat(dossier.executer(personnalise("inf.roy", true), DE_L_EST).usager()).isEqualTo(DE_L_EST.toString());
        assertThat(dossier.executer(personnalise("inf.roy", false), DE_L_OUEST).usager())
                .isEqualTo(DE_L_OUEST.toString());
        assertThatThrownBy(() -> dossier.executer(personnalise("inf.roy", true), DE_L_OUEST))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("vos équipes");
        assertThatThrownBy(() -> dossier.executer(personnalise("inf.roy", true), SANS_EQUIPE))
                .isInstanceOf(AccesRefuse.class);
    }
}
