package ca.vinaitsolution.telesoin.application.tache;

import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cyclevie.GererLesCyclesDeVie;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * La file de travail : ouverture, suite et clôture des tâches.
 *
 * <p>Deux règles y décident de tout. La première : une tâche ouverte sur un fait déjà traité ne se
 * dédouble pas — sans quoi une alerte réémise trois fois produirait trois lignes pour un seul
 * geste, et la file cesserait d'être une liste de travail pour devenir un journal d'événements.
 *
 * <p>La seconde : une tâche a toujours un porteur. Ni intervenant nommé, ni équipe sur l'épisode,
 * et elle revient à son auteur — qui sait au moins pourquoi il l'a créée. Une tâche sans porteur
 * n'apparaît dans la file de personne.
 */
@DisplayName("File des tâches")
class GererLesTachesTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    /** Une réalisation documentée « à l'instant » : la tâche s'achève avec sa note (Devis 5.7). */
    private static final GererLesTaches.Realisation REALISEE =
            new GererLesTaches.Realisation("Usager joint, saturation stable", 15, null);

    private DepotsEnMemoire.Taches taches;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Organisation organisation;
    private DepotsEnMemoire.Usagers usagers;
    private GererLesTaches gerer;
    private final CyclesDeVieDEssai cyclesDEssai = new CyclesDeVieDEssai(Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    /** La règle de l'établissement, réglable par essai : exigé par défaut, comme le paramètre. */
    private boolean motifDeReassignationExige;
    /** Ceux que les comptes de l'établissement refusent comme porteurs : l'usager, son proche, un inconnu. */
    private final Set<String> porteursRefuses = new HashSet<>();

    @BeforeEach
    void preparer() {
        taches = new DepotsEnMemoire.Taches();
        episodes = new DepotsEnMemoire.Episodes();
        organisation = new DepotsEnMemoire.Organisation();
        usagers = new DepotsEnMemoire.Usagers();
        motifDeReassignationExige = true;
        gerer = new GererLesTaches(taches, episodes, organisation, usagers,
                new GererLesTaches.Regles(cyclesDEssai.cycles(), etablissement -> motifDeReassignationExige,
                        etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                        (contexte, porteur) -> !porteursRefuses.contains(porteur)),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("inf.tremblay", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    /**
     * Les permissions résolues décident de tout (DYN-04) : une intervenante porte, comme son modèle de
     * rôle, celle de consulter la file en plus de celle des transitions.
     */
    private static final String CONSULTER_LES_TACHES = "prise-en-charge.taches.consulter";

    /** Résolue comme le fait le serveur : le cycle de vie décide par permission (DYN-08). */
    private ContexteAutorisation intervenante() {
        return contexte(CAPITALE, Role.ROLE_TS_INTERVENANT)
                .avecPermissions(Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES, CONSULTER_LES_TACHES));
    }

    private void ouvrirUnEpisode(IdentifiantEquipe equipe) {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, equipe),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
    }

    private void inscrireAuRegistre() {
        // Reconstitué plutôt qu'inscrit : la fiche doit porter l'identifiant exact auquel les
        // tâches se rattachent, alors que l'inscription en tire un nouveau.
        usagers.enregistrer(Usager.reconstituer(USAGER, CAPITALE,
                new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean",
                        LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "adm.gagnon", MAINTENANT));
    }

    private GererLesTaches.CommandeOuverture commande(String assigneA, UUID fait) {
        return new GererLesTaches.CommandeOuverture(USAGER, "Rappeler pour la saturation",
                MAINTENANT.plus(Duration.ofDays(1)), assigneA, OrigineTache.MANUELLE, fait);
    }

    private GererLesTaches.VueTache seule() {
        return gerer.file(intervenante(), null, Pagination.premiere()).elements().getFirst();
    }

    @Nested
    @DisplayName("Ouverture")
    class Ouverture {

        @Test
        @DisplayName("une tâche s'ouvre sur un usager suivi et rejoint la file")
        void ouvrir() {
            ouvrirUnEpisode(null);
            inscrireAuRegistre();

            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            GererLesTaches.VueTache vue = seule();
            assertThat(vue.identifiant()).isEqualTo(identifiant);
            assertThat(vue.libelle()).isEqualTo("Rappeler pour la saturation");
            assertThat(vue.assigneA()).isEqualTo("inf.gagnon");
            assertThat(vue.etat()).isEqualTo(EtatTache.A_FAIRE.name());
            assertThat(vue.creePar()).isEqualTo("inf.tremblay");
            assertThat(vue.enRetard()).isFalse();
        }

        @Test
        @DisplayName("une tâche ne s'ouvre pas au nom de l'usager ni de son proche : seul un intervenant la porte")
        void porteurNonAdmissible() {
            ouvrirUnEpisode(null);
            porteursRefuses.add("proche.lavoie");

            assertThatThrownBy(() -> gerer.ouvrir(intervenante(), commande("proche.lavoie", null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("« proche.lavoie » ne peut pas recevoir de tâche");
            assertThat(taches.contenu).isEmpty();
        }

        @Test
        @DisplayName("sans usager suivi, la tâche n'aurait pas de porteur : elle est refusée")
        void sansEpisodeOuvert() {
            assertThatThrownBy(() -> gerer.ouvrir(intervenante(), commande("inf.gagnon", null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("pas de porteur");
        }

        @Test
        @DisplayName("sans assignation ni équipe, la tâche revient à son auteur")
        void repliSurLAuteur() {
            /*
             * Une tâche sans porteur n'apparaît dans la file de personne : elle disparaît en
             * silence. La rendre à son auteur est le repli le moins mauvais — il sait au moins
             * pourquoi elle existe.
             */
            ouvrirUnEpisode(null);

            gerer.ouvrir(intervenante(), commande(null, null));

            assertThat(seule().assigneA()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("l'équipe de l'épisode porte la tâche quand personne n'est nommé")
        void repliSurLEquipe() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            ouvrirUnEpisode(equipe);

            gerer.ouvrir(intervenante(), commande(null, null));

            GererLesTaches.VueTache vue = seule();
            assertThat(vue.equipeAssignee()).isEqualTo(equipe.valeur().toString());
            assertThat(vue.assigneA())
                    .as("l'équipe suffit : nommer l'auteur en plus la ferait apparaître deux fois")
                    .isNull();
        }

        @Test
        @DisplayName("un même fait déclencheur ne produit qu'une tâche")
        void pasDeDoublonSurUnMemeFait() {
            /*
             * Une alerte réémise trois fois produirait trois lignes pour un seul geste, et la file
             * cesserait d'être une liste de travail pour devenir un journal d'événements.
             */
            ouvrirUnEpisode(null);
            UUID alerte = UUID.randomUUID();

            String premier = gerer.ouvrir(intervenante(), commande("inf.gagnon", alerte));
            String second = gerer.ouvrir(intervenante(), commande("inf.gagnon", alerte));

            assertThat(second).isEqualTo(premier);
            assertThat(gerer.file(intervenante(), null, Pagination.premiere()).elements())
                    .hasSize(1);
        }

        @Test
        @DisplayName("une tâche close libère son fait : le suivant en rouvre une")
        void unFaitTraiteSeRouvre() {
            ouvrirUnEpisode(null);
            UUID alerte = UUID.randomUUID();
            String premier = gerer.ouvrir(intervenante(), commande("inf.gagnon", alerte));
            gerer.transiter(intervenante(), premier, new GererLesTaches.Passage("TERMINER", null, REALISEE));

            String second = gerer.ouvrir(intervenante(), commande("inf.gagnon", alerte));

            assertThat(second).isNotEqualTo(premier);
        }
    }

    @Nested
    @DisplayName("Suite et clôture")
    class SuiteEtCloture {

        @Test
        @DisplayName("une tâche se démarre, se termine, et sa clôture est imputée")
        void demarrerPuisTerminer() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("DEMARRER", null));
            assertThat(seule().etat()).isEqualTo(EtatTache.EN_COURS.name());

            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("TERMINER", null, REALISEE));
            assertThat(seule().etat()).isEqualTo(EtatTache.FAITE.name());
        }

        @Test
        @DisplayName("une annulation porte son motif : sans lui, on ne saurait pas quoi en compter")
        void annuler() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("ANNULER", "Usager rappelé par un autre canal"));

            GererLesTaches.VueTache vue = seule();
            assertThat(vue.etat()).isEqualTo(EtatTache.ANNULEE.name());
            assertThat(vue.motifDeCloture()).isEqualTo("Usager rappelé par un autre canal");
        }

        @Test
        @DisplayName("une tâche se réassigne sans perdre son équipe")
        void reassigner() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            ouvrirUnEpisode(equipe);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            gerer.reassigner(intervenante(), identifiant, new GererLesTaches.Reassignation("inf.lavoie", "Absence"));

            GererLesTaches.VueTache vue = seule();
            assertThat(vue.assigneA()).isEqualTo("inf.lavoie");
            assertThat(vue.equipeAssignee())
                    .as("réassigner une personne ne sort pas la tâche de son équipe")
                    .isEqualTo(equipe.valeur().toString());
        }

        @Test
        @DisplayName("une tâche ne se réassigne pas à l'usager ni à son proche, et garde son porteur")
        void reassignationNonAdmissible() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            porteursRefuses.add("usager.lavoie");

            assertThatThrownBy(() -> gerer.reassigner(intervenante(), identifiant,
                    new GererLesTaches.Reassignation("usager.lavoie", "Absence")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("« usager.lavoie »");
            assertThat(seule().assigneA()).isEqualTo("inf.gagnon");
        }

        @Test
        @DisplayName("une tâche déjà close ne se démarre plus")
        void tacheDejaClose() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("TERMINER", null, REALISEE));

            assertThatThrownBy(() -> gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("DEMARRER", null)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un identifiant mal formé ou inconnu est introuvable, non une erreur technique")
        void tacheIntrouvable() {
            assertThatThrownBy(() -> gerer.transiter(intervenante(), "pas-un-uuid", new GererLesTaches.Passage("DEMARRER", null)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.transiter(intervenante(), UUID.randomUUID().toString(), new GererLesTaches.Passage("TERMINER", null, REALISEE)))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("la tâche d'un autre établissement est introuvable")
        void tacheDUnAutreEtablissement() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            assertThatThrownBy(() -> gerer.transiter(contexte(ABITIBI, Role.ROLE_TS_INTERVENANT), identifiant,
                    new GererLesTaches.Passage("DEMARRER", null)))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Réassignation tracée (Devis 2.7, 5.5)")
    class ReassignationTracee {

        private String ouverte(IdentifiantEquipe equipe) {
            ouvrirUnEpisode(equipe);
            return gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
        }

        @Test
        @DisplayName("l'historique la relit : nature, état inchangé, porteurs d'avant et d'après, auteur, instant, motif")
        void historisee() {
            String identifiant = ouverte(null);
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("DEMARRER", null));

            gerer.reassigner(intervenante(), identifiant,
                    new GererLesTaches.Reassignation("inf.lavoie", " Congé de maladie de l'infirmière "));

            GererLesTaches.VueHistorique historique = gerer.historique(intervenante(), identifiant);
            assertThat(historique.complet()).as("la réassignation n'interrompt pas la suite").isTrue();
            assertThat(historique.transitions()).extracting(GererLesTaches.VueEtapeDeTache::nature)
                    .containsExactly(GererLesTaches.NatureDEtape.OUVERTURE, GererLesTaches.NatureDEtape.TRANSITION,
                            GererLesTaches.NatureDEtape.REASSIGNATION);
            assertThat(historique.transitions().getLast()).isEqualTo(new GererLesTaches.VueEtapeDeTache(
                    GererLesTaches.NatureDEtape.REASSIGNATION, "EN_COURS", "En cours", "EN_COURS", "En cours", null,
                    null, 1, "inf.tremblay", MAINTENANT, "Congé de maladie de l'infirmière", "inf.gagnon",
                    "inf.lavoie", null));
            assertThat(historique.transitions().get(1).intervenantAvant()).isNull();
            assertThat(historique.transitions().get(1).libelleTransition()).isEqualTo("Démarrer");
        }

        @Test
        @DisplayName("sans motif, refusée quand l'établissement l'exige; la tâche et son historique sont inchangés")
        void motifExige() {
            String identifiant = ouverte(null);

            for (String motif : new String[] {null, "  "}) {
                assertThatThrownBy(() -> gerer.reassigner(intervenante(), identifiant,
                        new GererLesTaches.Reassignation("inf.lavoie", motif)))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("exige un motif");
            }

            assertThat(seule().assigneA()).isEqualTo("inf.gagnon");
            assertThat(gerer.historique(intervenante(), identifiant).transitions()).hasSize(1);
        }

        @Test
        @DisplayName("sans motif, acceptée et tracée quand l'établissement ne l'exige pas; la file le dit")
        void motifFacultatif() {
            String identifiant = ouverte(null);
            assertThat(seule().motifDeReassignationExige()).isTrue();
            motifDeReassignationExige = false;

            gerer.reassigner(intervenante(), identifiant, new GererLesTaches.Reassignation("inf.lavoie", null));

            assertThat(seule().motifDeReassignationExige()).isFalse();
            assertThat(gerer.historique(intervenante(), identifiant).transitions().getLast())
                    .satisfies(etape -> {
                        assertThat(etape.nature()).isEqualTo(GererLesTaches.NatureDEtape.REASSIGNATION);
                        assertThat(etape.motif()).isNull();
                        assertThat(etape.intervenantApres()).isEqualTo("inf.lavoie");
                    });
        }

        @Test
        @DisplayName("rendue à son équipe : le porteur d'après est l'équipe seule")
        void renduALEquipe() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            String identifiant = ouverte(equipe);

            gerer.reassigner(intervenante(), identifiant, new GererLesTaches.Reassignation(null, "Retour à l'équipe"));

            assertThat(seule().assigneA()).isNull();
            assertThat(gerer.historique(intervenante(), identifiant).transitions().getLast().intervenantApres())
                    .isNull();
        }

        @Test
        @DisplayName("cloisonnée : permission, établissement et portée d'équipe, sans rien écrire")
        void cloisonnee() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            String identifiant = ouverte(equipe);
            GererLesTaches.Reassignation demande = new GererLesTaches.Reassignation("inf.lavoie", "Absence");

            assertThatThrownBy(() -> gerer.reassigner(contexte(CAPITALE, Role.ROLE_TS_PILOTAGE), identifiant, demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.reassigner(contexte(ABITIBI, Role.ROLE_TS_INTERVENANT), identifiant,
                    demande)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.reassigner(intervenante().avecPortee(
                    Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES)), identifiant, demande))
                    .as("hors de ses équipes, l'adresse saisie à la main ne déplace rien")
                    .isInstanceOf(AccesRefuse.class);

            assertThat(seule().assigneA()).isEqualTo("inf.gagnon");
            assertThat(gerer.historique(intervenante(), identifiant).transitions()).hasSize(1);
        }

        @Test
        @DisplayName("faire avancer : hors de ses équipes, l'adresse saisie à la main ne fait rien avancer")
        void transitionCloisonneeParLEquipe() {
            String identifiant = ouverte(new IdentifiantEquipe(UUID.randomUUID()));
            String etatAvant = seule().etat();

            assertThatThrownBy(() -> gerer.transiter(intervenante().avecPortee(
                    Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES)), identifiant,
                    new GererLesTaches.Passage("DEMARRER", null)))
                    .isInstanceOf(AccesRefuse.class);

            assertThat(seule().etat()).isEqualTo(etatAvant);
            assertThat(gerer.historique(intervenante(), identifiant).transitions()).hasSize(1);
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("DEMARRER", null));
            assertThat(seule().etat()).isNotEqualTo(etatAvant);
        }

        @Test
        @DisplayName("une tâche close ne change plus de porteur")
        void tacheClose() {
            String identifiant = ouverte(null);
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("TERMINER", null, REALISEE));

            assertThatThrownBy(() -> gerer.reassigner(intervenante(), identifiant,
                    new GererLesTaches.Reassignation("inf.lavoie", "Trop tard")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("close");
        }
    }

    @Nested
    @DisplayName("La file")
    class File {

        @Test
        @DisplayName("elle nomme la personne concernée, en une seule interrogation du registre")
        void nommeLaPersonne() {
            /*
             * Une file qui annonce « Rappeler pour la saturation » sans dire de qui il s'agit
             * oblige à ouvrir chaque tâche pour savoir laquelle presse. Et un nom lu par ligne
             * produirait vingt-cinq allers-retours pour afficher une page.
             */
            ouvrirUnEpisode(null);
            inscrireAuRegistre();
            gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            gerer.ouvrir(intervenante(), commande("inf.lavoie", null));
            int avant = usagers.interrogationsParIdentifiants;

            List<GererLesTaches.VueTache> file =
                    gerer.file(intervenante(), null, Pagination.premiere()).elements();

            assertThat(file).allSatisfy(vue ->
                    assertThat(vue.nomUsager()).isEqualTo("Lavoie, Jean"));
            assertThat(usagers.interrogationsParIdentifiants - avant).isEqualTo(1);
        }

        @Test
        @DisplayName("un usager absent du registre n'affiche jamais un identifiant technique")
        void usagerAbsentDuRegistre() {
            // Un UUID dans une file de travail ne se lit pas ; « Personne suivie » dit au moins
            // qu'il s'agit de quelqu'un.
            ouvrirUnEpisode(null);
            gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            assertThat(seule().nomUsager()).isEqualTo("Personne suivie");
        }

        @Test
        @DisplayName("une file vide n'interroge pas le registre")
        void fileVide() {
            int avant = usagers.interrogationsParIdentifiants;

            assertThat(gerer.file(intervenante(), null, Pagination.premiere()).elements())
                    .isEmpty();
            assertThat(usagers.interrogationsParIdentifiants).isEqualTo(avant);
        }

        @Test
        @DisplayName("une tâche dont l'échéance est passée est signalée en retard")
        void enRetard() {
            ouvrirUnEpisode(null);
            gerer.ouvrir(intervenante(), new GererLesTaches.CommandeOuverture(USAGER, "Rappeler",
                    MAINTENANT.minus(Duration.ofDays(2)), "inf.gagnon", OrigineTache.MANUELLE,
                    null));

            assertThat(seule().enRetard()).isTrue();
        }

        @Test
        @DisplayName("un critère absent vaut « aucun filtre »")
        void critereAbsent() {
            ouvrirUnEpisode(null);
            gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            assertThat(gerer.file(intervenante(), DepotTaches.CritereTaches.aucun(),
                    Pagination.premiere()).elements()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("Tâches à voir : la pastille tombe à l'ouverture, monte à l'arrivée (US-632)")
    class TachesAVoir {

        private static final String COMPTER = "prise-en-charge.taches.compter";

        /** L'auteure des tâches, qui lit aussi la pastille de la barre. */
        private ContexteAutorisation auteure() {
            return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT))
                    .avecPermissions(Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES, CONSULTER_LES_TACHES, COMPTER));
        }

        /** Une collègue de la même équipe : ce que l'intervenante crée arrive chez elle. */
        private ContexteAutorisation collegue() {
            return new ContexteAutorisation("inf.gagnon", CAPITALE, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT))
                    .avecPermissions(Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES, CONSULTER_LES_TACHES, COMPTER));
        }

        private ContexteAutorisation pilote() {
            return new ContexteAutorisation("pilote.clinique", CAPITALE, Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE))
                    .avecPermissions(Set.of(CONSULTER_LES_TACHES, COMPTER));
        }

        private long aVoir(ContexteAutorisation qui) {
            return gerer.compteurs(qui).aVoir();
        }

        private GererLesTaches.VueTache seulePour(ContexteAutorisation qui) {
            return gerer.file(qui, null, Pagination.premiere()).elements().getFirst();
        }

        @Test
        @DisplayName("la tâche créée à la main n'est pas à voir pour son auteure, elle l'est pour la collègue")
        void creeeALaMain() {
            ouvrirUnEpisode(null);
            gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            assertThat(aVoir(auteure())).isZero();
            assertThat(seule().aVoir()).isFalse();
            assertThat(aVoir(collegue())).isEqualTo(1);
            assertThat(seulePour(collegue()).aVoir()).isTrue();
        }

        @Test
        @DisplayName("ouvrir la tâche la retire du compte, une fois pour toutes")
        void ouvrirLaRetire() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            gerer.ouvrir(intervenante(), new GererLesTaches.CommandeOuverture(USAGER, "Peser l'usager",
                    MAINTENANT.plus(Duration.ofDays(2)), "inf.gagnon", OrigineTache.MANUELLE, null));
            assertThat(aVoir(collegue())).isEqualTo(2);

            gerer.consulter(collegue(), identifiant);
            assertThat(aVoir(collegue())).isEqualTo(1);
            gerer.consulter(collegue(), identifiant);
            assertThat(aVoir(collegue())).as("une seconde ouverture ne retire rien de plus").isEqualTo(1);
            assertThat(gerer.compteurs(collegue()).ouvertes()).as("ouvrir n'achève rien").isEqualTo(2);
        }

        @Test
        @DisplayName("une tâche née d'une alerte reste à voir, même pour la personne dont le geste l'a fait naître")
        void neeDUneAlerte() {
            ouvrirUnEpisode(null);
            gerer.ouvrir(intervenante(), new GererLesTaches.CommandeOuverture(USAGER, "Saturation basse",
                    MAINTENANT.plus(Duration.ofDays(1)), "inf.gagnon", OrigineTache.ALERTE, UUID.randomUUID()));

            assertThat(aVoir(auteure())).isEqualTo(1);
        }

        @Test
        @DisplayName("agir sur la tâche — la faire avancer, la confier — vaut l'avoir ouverte")
        void agirVautOuvrir() {
            ouvrirUnEpisode(null);
            String avancee = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            String confiee = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            assertThat(aVoir(collegue())).isEqualTo(2);

            gerer.transiter(collegue(), avancee, new GererLesTaches.Passage("DEMARRER", null));
            assertThat(aVoir(collegue())).isEqualTo(1);
            gerer.reassigner(collegue(), confiee, new GererLesTaches.Reassignation("inf.lavoie", "Congé"));
            assertThat(aVoir(collegue())).isZero();
        }

        @Test
        @DisplayName("une tâche close n'est jamais à voir")
        void closeJamaisAVoir() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("DEMARRER", null));
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("TERMINER", null, REALISEE));

            assertThat(aVoir(collegue())).isZero();
            assertThat(seulePour(collegue()).aVoir()).isFalse();
        }

        @Test
        @DisplayName("le pilote, qui lit sans gérer, tient sa propre pastille")
        void piloteTientSaPastille() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            gerer.consulter(pilote(), identifiant);

            assertThat(aVoir(pilote())).isZero();
            assertThat(aVoir(collegue())).as("la lecture du pilote n'efface rien pour l'équipe").isEqualTo(1);
        }

        @Test
        @DisplayName("ouvrir une tâche inconnue, d'un autre établissement, ou sans habilitation est refusé")
        void refus() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            ContexteAutorisation ailleurs = new ContexteAutorisation("inf.gagnon", ABITIBI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT)).avecPermissions(Set.of(CONSULTER_LES_TACHES));

            assertThatThrownBy(() -> gerer.consulter(collegue(), UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.consulter(ailleurs, identifiant))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.consulter(contexte(CAPITALE, Role.ROLE_TS_EXTRACTION), identifiant))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(aVoir(collegue())).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Habilitations")
    class Habilitations {

        @Test
        @DisplayName("l'ouverture et la clôture sont réservées à qui intervient")
        void ecriture() {
            ouvrirUnEpisode(null);
            ContexteAutorisation pilote = contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);

            assertThatThrownBy(() -> gerer.ouvrir(pilote, commande("inf.gagnon", null)))
                    .as("le pilotage règle les protocoles, il ne fait pas le travail clinique")
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.transiter(pilote, UUID.randomUUID().toString(), new GererLesTaches.Passage("TERMINER", null, REALISEE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("le magasinier ouvre des tâches : une livraison en est une")
        void leMagasinier() {
            ouvrirUnEpisode(null);

            gerer.ouvrir(contexte(CAPITALE, Role.ROLE_TS_PARC), commande("magasinier", null));

            assertThat(gerer.file(contexte(CAPITALE, Role.ROLE_TS_PARC), null,
                    Pagination.premiere()).elements()).hasSize(1);
        }

        @Test
        @DisplayName("la file et ses compteurs s'ouvrent aux mêmes habilitations")
        void fileEtCompteurs() {
            /*
             * Montrer une file sans ses compteurs, ou l'inverse, produit un écran dont la moitié
             * est refusée — et l'utilisateur en conclut une panne plutôt qu'un droit manquant.
             */
            ouvrirUnEpisode(null);
            gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                    Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC)) {
                assertThat(gerer.file(contexte(CAPITALE, role), null, Pagination.premiere())
                        .elements()).as("file pour %s", role).hasSize(1);
                assertThat(gerer.compteurs(contexte(CAPITALE, role)))
                        .as("compteurs pour %s", role).isNotNull();
            }
            assertThatThrownBy(() -> gerer.compteurs(contexte(CAPITALE, Role.ROLE_TS_EXTRACTION)))
                    .as("l'adresse des compteurs n'a jamais été ouverte à l'extraction : DYN-09 aligne la décision")
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sans aucun rôle, ni la file ni les compteurs ne s'ouvrent")
        void sansRole() {
            ContexteAutorisation sansDroit = contexte(CAPITALE);

            assertThatThrownBy(() -> gerer.file(sansDroit, null, Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.compteurs(sansDroit)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Cycle de vie configuré par l'établissement (DYN-08)")
    class CycleConfigure {

        private final GererLesCyclesDeVie administrer = new GererLesCyclesDeVie(cyclesDEssai.cycles(),
                cyclesDEssai.permissions());
        private final ContexteAutorisation administration = contexte(CAPITALE, Role.ROLE_TS_ADMINISTRATION);

        /** Une validation réservée à la permission médicale s'insère avant la fin. */
        private void publierAvecValidation() {
            String taches = CyclesDeVieDEssai.PERMISSION_DES_TACHES;
            administrer.publier(administration, CycleDeVieDesTaches.OBJET, new DefinitionDeCycleDeVie.Contenu("A_FAIRE",
                    List.of(new EtatDuCycle("A_FAIRE", "À faire", "A_FAIRE"),
                            new EtatDuCycle("A_VALIDER", "À valider par le médecin", "EN_COURS"),
                            new EtatDuCycle("FAITE", "Faite", "FAITE"),
                            new EtatDuCycle("ANNULEE", "Annulée", "ANNULEE")),
                    List.of(new TransitionDuCycle("SOUMETTRE", "Soumettre au médecin", "A_FAIRE", "A_VALIDER", taches, false),
                            new TransitionDuCycle("VALIDER", "Valider", "A_VALIDER", "FAITE",
                                    CyclesDeVieDEssai.PERMISSION_MEDICALE, false),
                            new TransitionDuCycle("ANNULER", "Annuler", "A_FAIRE", "ANNULEE", taches, true))));
        }

        @Test
        @DisplayName("la file offre les transitions permises, avec le libellé de l'état configuré")
        void transitionsOffertes() {
            ouvrirUnEpisode(null);
            String ancienne = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            publierAvecValidation();
            String nouvelle = gerer.ouvrir(intervenante(), commande("inf.gagnon", UUID.randomUUID()));

            List<GererLesTaches.VueTache> file = gerer.file(intervenante(), null, Pagination.premiere()).elements();
            GererLesTaches.VueTache vueAncienne = file.stream().filter(v -> v.identifiant().equals(ancienne)).findFirst().orElseThrow();
            GererLesTaches.VueTache vueNouvelle = file.stream().filter(v -> v.identifiant().equals(nouvelle)).findFirst().orElseThrow();
            assertThat(vueAncienne.transitions()).as("l'ancienne garde la version 1")
                    .extracting(GererLesTaches.VueTransition::code).containsExactly("DEMARRER", "TERMINER", "ANNULER");
            assertThat(vueNouvelle.transitions()).extracting(GererLesTaches.VueTransition::code)
                    .containsExactly("SOUMETTRE", "ANNULER");
            assertThat(vueNouvelle.transitions().get(1).motifExige()).isTrue();

            gerer.transiter(intervenante(), nouvelle, new GererLesTaches.Passage("SOUMETTRE", null));
            GererLesTaches.VueTache soumise = gerer.file(intervenante(), null, Pagination.premiere()).elements().stream()
                    .filter(v -> v.identifiant().equals(nouvelle)).findFirst().orElseThrow();
            assertThat(soumise.etatDuCycle()).isEqualTo("A_VALIDER");
            assertThat(soumise.libelleEtat()).isEqualTo("À valider par le médecin");
            assertThat(soumise.etat()).isEqualTo(EtatTache.EN_COURS.name());
            assertThat(soumise.transitions()).as("l'intervenante n'a pas la permission médicale").isEmpty();
        }

        @Test
        @DisplayName("l'historique relit chaque pas dans l'ordre, nommé dans la version de la tâche, motif compris")
        void historique() {
            ouvrirUnEpisode(null);
            publierAvecValidation();
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("SOUMETTRE", " Dose à revoir "));

            GererLesTaches.VueHistorique historique = gerer.historique(intervenante(), identifiant);

            assertThat(historique.complet()).isTrue();
            assertThat(historique.transitions()).hasSize(2);
            GererLesTaches.VueEtapeDeTache ouverture = historique.transitions().getFirst();
            assertThat(ouverture.de()).isNull();
            assertThat(ouverture.libelleDe()).isNull();
            assertThat(ouverture.transition()).isNull();
            assertThat(ouverture.libelleTransition()).isNull();
            assertThat(ouverture.vers()).isEqualTo("A_FAIRE");
            assertThat(ouverture.libelleVers()).isEqualTo("À faire");
            assertThat(ouverture.auteur()).isEqualTo("inf.tremblay");
            assertThat(ouverture.survenueA()).isEqualTo(MAINTENANT);
            GererLesTaches.VueEtapeDeTache soumission = historique.transitions().get(1);
            assertThat(ouverture.nature()).isEqualTo(GererLesTaches.NatureDEtape.OUVERTURE);
            assertThat(soumission).isEqualTo(new GererLesTaches.VueEtapeDeTache(GererLesTaches.NatureDEtape.TRANSITION,
                    "A_FAIRE", "À faire", "A_VALIDER", "À valider par le médecin", "SOUMETTRE", "Soumettre au médecin",
                    2, "inf.tremblay", MAINTENANT, "Dose à revoir", null, null, null));
        }

        @Test
        @DisplayName("l'historique d'une tâche sans ligne d'ouverture se dit incomplet")
        void historiqueIncomplet() {
            ouvrirUnEpisode(null);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            // Une tâche reprise d'avant la conservation de l'historique : rien n'a été consigné.
            taches.historiques.clear();

            GererLesTaches.VueHistorique historique = gerer.historique(intervenante(), identifiant);

            assertThat(historique.transitions()).isEmpty();
            assertThat(historique.complet()).isFalse();
        }

        @Test
        @DisplayName("l'historique suit la file : permission, établissement et portée d'équipe")
        void historiqueCloisonne() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            ouvrirUnEpisode(equipe);
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));

            assertThatThrownBy(() -> gerer.historique(contexte(CAPITALE), identifiant))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.historique(contexte(ABITIBI, Role.ROLE_TS_INTERVENANT), identifiant))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.historique(intervenante(), "pas-un-uuid"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.historique(intervenante().avecPortee(Set.of(CONSULTER_LES_TACHES)), identifiant))
                    .as("hors de ses équipes, l'adresse saisie à la main n'ouvre rien").isInstanceOf(AccesRefuse.class);
            assertThat(gerer.historique(contexte(CAPITALE, Role.ROLE_TS_PILOTAGE), identifiant).transitions()).hasSize(1);
        }

        @Test
        @DisplayName("la permission de la transition décide : refusée sans elle, permise avec")
        void permissionDeLaTransition() {
            ouvrirUnEpisode(null);
            publierAvecValidation();
            String identifiant = gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("SOUMETTRE", null));

            assertThatThrownBy(() -> gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("VALIDER", null, REALISEE)))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining(CyclesDeVieDEssai.PERMISSION_MEDICALE);
            ContexteAutorisation medecin = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT).avecPermissions(
                    Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES, CONSULTER_LES_TACHES,
                            CyclesDeVieDEssai.PERMISSION_MEDICALE));
            gerer.transiter(medecin, identifiant, new GererLesTaches.Passage("VALIDER", null, REALISEE));
            assertThat(seule().etat()).isEqualTo(EtatTache.FAITE.name());
            assertThatThrownBy(() -> gerer.transiter(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), identifiant,
                    new GererLesTaches.Passage("ANNULER", "x")))
                    .as("permissions non résolues : aucun rôle codé ne décide d'une transition configurée")
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Ouverture pour une équipe nommée (ADR-0050)")
    class OuvertureDEquipe {

        private final IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

        private GererLesTaches.CommandeDEquipe commande(IdentifiantEquipe porteuse, UUID fait) {
            return new GererLesTaches.CommandeDEquipe(USAGER, porteuse, "Saisie hors ligne à réconcilier",
                    MAINTENANT.plus(Duration.ofDays(1)), OrigineTache.SYNCHRONISATION, fait);
        }

        @Test
        @DisplayName("s'ouvre sans épisode de suivi, portée par l'équipe, et ne se dédouble pas sur son fait")
        void sansEpisode() {
            UUID fait = UUID.randomUUID();

            String premiere = gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, fait));
            String seconde = gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, fait));

            assertThat(seconde).isEqualTo(premiere);
            var tache = taches.tache(intervenante(), UUID.fromString(premiere)).orElseThrow();
            assertThat(tache.equipeAssignee()).contains(equipe);
            assertThat(tache.origine()).isEqualTo(OrigineTache.SYNCHRONISATION);
            assertThat(OrigineTache.SYNCHRONISATION.libelle()).contains("réconcilier");
        }

        @Test
        @DisplayName("sans fait déclencheur, chaque ouverture est une tâche")
        void sansFait() {
            assertThat(gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, null)))
                    .isNotEqualTo(gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, null)));
        }

        @Test
        @DisplayName("ADR-0084 : le geste qui résout le fait achève la tâche, sans la permission de gérer les tâches")
        void acheveeParLeGeste() {
            UUID fait = UUID.randomUUID();
            UUID tache = UUID.fromString(gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, fait)));
            ContexteAutorisation pilote = contexte(CAPITALE, Role.ROLE_TS_PILOTAGE).avecPermissions(Set.of());
            GererLesTaches.FaitResolu resolu = new GererLesTaches.FaitResolu(OrigineTache.SYNCHRONISATION, fait);

            assertThat(gerer.acheverParLeGeste(pilote, tache, resolu, "Saisie hors ligne appliquée.")).isTrue();
            var achevee = taches.tache(intervenante(), tache).orElseThrow();
            assertThat(achevee.etat()).isEqualTo(EtatTache.FAITE);
            assertThat(achevee.cloturePar()).contains("inf.tremblay");
            assertThat(taches.historique(intervenante(), tache).transitions().getLast().noteDeRealisation())
                    .hasValueSatisfying(note -> assertThat(note.constat()).isEqualTo("Saisie hors ligne appliquée."));
            assertThat(gerer.acheverParLeGeste(pilote, tache, resolu, "Encore"))
                    .as("déjà close : rien à achever").isFalse();
        }

        @Test
        @DisplayName("ADR-0084 : le geste n'achève que la tâche née de son fait, dans son établissement")
        void seulementLaTacheDuFait() {
            UUID fait = UUID.randomUUID();
            UUID tache = UUID.fromString(gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, fait)));
            UUID sansFait = UUID.fromString(gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, null)));
            ContexteAutorisation pilote = contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);

            assertThatThrownBy(() -> gerer.acheverParLeGeste(pilote, tache, new GererLesTaches.FaitResolu(
                    OrigineTache.SYNCHRONISATION, UUID.randomUUID()), "x")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("même fait");
            assertThatThrownBy(() -> gerer.acheverParLeGeste(pilote, tache, new GererLesTaches.FaitResolu(
                    OrigineTache.ALERTE, fait), "x")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.acheverParLeGeste(pilote, sansFait, new GererLesTaches.FaitResolu(
                    OrigineTache.SYNCHRONISATION, fait), "x")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.acheverParLeGeste(pilote, UUID.randomUUID(), new GererLesTaches.FaitResolu(
                    OrigineTache.SYNCHRONISATION, fait), "x")).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.acheverParLeGeste(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), tache,
                    new GererLesTaches.FaitResolu(OrigineTache.SYNCHRONISATION, fait), "x"))
                    .isInstanceOf(RuntimeException.class);
        }

        @Test
        @DisplayName("ADR-0084 : un cycle qui n'achève pas d'un seul pas laisse la tâche ouverte")
        void cycleSansAchevementDirect() {
            new GererLesCyclesDeVie(cyclesDEssai.cycles(), cyclesDEssai.permissions()).publier(
                    contexte(CAPITALE, Role.ROLE_TS_ADMINISTRATION), CycleDeVieDesTaches.OBJET,
                    new DefinitionDeCycleDeVie.Contenu("A_FAIRE",
                            List.of(new EtatDuCycle("A_FAIRE", "À faire", "A_FAIRE"),
                                    new EtatDuCycle("A_VALIDER", "À valider", "EN_COURS"),
                                    new EtatDuCycle("FAITE", "Faite", "FAITE"),
                                    new EtatDuCycle("ANNULEE", "Annulée", "ANNULEE")),
                            List.of(new TransitionDuCycle("SOUMETTRE", "Soumettre", "A_FAIRE", "A_VALIDER",
                                            CyclesDeVieDEssai.PERMISSION_DES_TACHES, false),
                                    new TransitionDuCycle("VALIDER", "Valider", "A_VALIDER", "FAITE",
                                            CyclesDeVieDEssai.PERMISSION_MEDICALE, false),
                                    new TransitionDuCycle("ANNULER", "Annuler", "A_FAIRE", "ANNULEE",
                                            CyclesDeVieDEssai.PERMISSION_DES_TACHES, true))));
            UUID fait = UUID.randomUUID();
            UUID tache = UUID.fromString(gerer.ouvrirPourLEquipe(intervenante(), commande(equipe, fait)));

            assertThat(gerer.acheverParLeGeste(contexte(CAPITALE, Role.ROLE_TS_PILOTAGE), tache,
                    new GererLesTaches.FaitResolu(OrigineTache.SYNCHRONISATION, fait), "x")).isFalse();
            assertThat(taches.tache(intervenante(), tache).orElseThrow().etat()).isEqualTo(EtatTache.A_FAIRE);
        }

        @Test
        @DisplayName("exige l'équipe porteuse et la permission de gérer les tâches")
        void refus() {
            assertThatThrownBy(() -> gerer.ouvrirPourLEquipe(intervenante(), commande(null, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("équipe");
            assertThatThrownBy(() -> gerer.ouvrirPourLEquipe(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT)
                    .avecPermissions(Set.of()), commande(equipe, null))).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Réalisation documentée (Devis 5.7)")
    class RealisationDocumentee {

        private String ouverte(IdentifiantEquipe equipe) {
            ouvrirUnEpisode(equipe);
            return gerer.ouvrir(intervenante(), commande("inf.gagnon", null));
        }

        @Test
        @DisplayName("la file dit quelle transition achève la tâche et demande donc la note")
        void transitionQuiAcheve() {
            ouverte(null);

            assertThat(seule().transitions()).extracting(GererLesTaches.VueTransition::code,
                            GererLesTaches.VueTransition::realisationExigee)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("DEMARRER", false),
                            org.assertj.core.groups.Tuple.tuple("TERMINER", true),
                            org.assertj.core.groups.Tuple.tuple("ANNULER", false));
        }

        @Test
        @DisplayName("l'heure saisie se lit au fuseau de l'établissement, et l'historique la rend telle quelle")
        void auFuseauDeLEtablissement() {
            String identifiant = ouverte(null);
            LocalDateTime ceMatin = LocalDateTime.of(2027, 11, 15, 6, 30);

            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("TERMINER", null,
                    new GererLesTaches.Realisation(" Pansement refait ", 25, ceMatin)));

            GererLesTaches.VueEtapeDeTache achevement = gerer.historique(intervenante(), identifiant)
                    .transitions().getLast();
            assertThat(achevement.auteur()).isEqualTo("inf.tremblay");
            assertThat(achevement.realisation()).isEqualTo(new GererLesTaches.VueRealisation("Pansement refait", 25,
                    ceMatin, "America/Toronto", Instant.parse("2027-11-15T11:30:00Z")));
            assertThat(gerer.historique(intervenante(), identifiant).transitions().getFirst().realisation())
                    .as("l'ouverture ne porte pas de note").isNull();
            assertThat(seule().etat()).isEqualTo(EtatTache.FAITE.name());
        }

        @Test
        @DisplayName("sans date ni heure, la réalisation est datée de l'instant du passage")
        void aLInstant() {
            String identifiant = ouverte(null);

            gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage("TERMINER", null, REALISEE));

            GererLesTaches.VueRealisation realisation = gerer.historique(intervenante(), identifiant)
                    .transitions().getLast().realisation();
            assertThat(realisation.realiseeA()).isEqualTo(MAINTENANT);
            assertThat(realisation.realiseeLe()).isEqualTo(LocalDateTime.of(2027, 11, 15, 7, 0));
        }

        @Test
        @DisplayName("refuse l'achèvement sans note, ou daté plus tard qu'à l'heure de l'établissement")
        void refus() {
            String identifiant = ouverte(null);

            assertThatThrownBy(() -> gerer.transiter(intervenante(), identifiant,
                    new GererLesTaches.Passage("TERMINER", null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("documentez sa réalisation");
            assertThatThrownBy(() -> gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage(
                    "TERMINER", null, new GererLesTaches.Realisation("Fait", null, LocalDateTime.of(2027, 11, 15, 8, 0)))))
                    .as("8 h à Toronto est encore à venir à 7 h").isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("futur");
            assertThatThrownBy(() -> gerer.transiter(intervenante(), identifiant, new GererLesTaches.Passage(
                    "TERMINER", null, new GererLesTaches.Realisation(" ", null, null))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("constat");
            assertThat(seule().etat()).isEqualTo(EtatTache.A_FAIRE.name());
            assertThat(gerer.historique(intervenante(), identifiant).transitions()).hasSize(1);
        }

        @Test
        @DisplayName("se documente dans l'établissement et la portée d'équipe de la tâche seulement")
        void cloisonnee() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            String identifiant = ouverte(equipe);
            GererLesTaches.Passage achever = new GererLesTaches.Passage("TERMINER", null, REALISEE);

            assertThatThrownBy(() -> gerer.transiter(contexte(ABITIBI, Role.ROLE_TS_INTERVENANT), identifiant, achever))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.transiter(intervenante().avecPortee(
                    Set.of(CyclesDeVieDEssai.PERMISSION_DES_TACHES)), identifiant, achever))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.transiter(contexte(CAPITALE, Role.ROLE_TS_PILOTAGE), identifiant, achever))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(seule().etat()).isEqualTo(EtatTache.A_FAIRE.name());
        }
    }
}
