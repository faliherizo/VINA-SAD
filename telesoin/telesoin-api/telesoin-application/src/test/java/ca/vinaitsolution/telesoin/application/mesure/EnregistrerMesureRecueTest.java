package ca.vinaitsolution.telesoin.application.mesure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tranche verticale « une mesure arrive ». Les ports sont remplacés par des doubles en mémoire :
 * le cas d'utilisation est testé sans base de données, ce qui est précisément l'intérêt de
 * l'architecture hexagonale.
 */
@DisplayName("Enregistrement d'une mesure reçue")
class EnregistrerMesureRecueTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement ETABLISSEMENT = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant ECHEANCE = Instant.parse("2027-11-15T08:00:00Z");

    private DepotMesuresEnMemoire mesures;
    private DepotMesuresAttenduesEnMemoire attendues;
    private DepotAlertesEnMemoire alertes;
    private DepotEpisodesEnMemoire episodes;
    private DepotProtocolesEnMemoire protocoles;
    private DepotsEnMemoire.Questionnaires questionnaires;

    @BeforeEach
    void preparer() {
        mesures = new DepotMesuresEnMemoire();
        attendues = new DepotMesuresAttenduesEnMemoire();
        alertes = new DepotAlertesEnMemoire();
        episodes = new DepotEpisodesEnMemoire();
        protocoles = new DepotProtocolesEnMemoire();
        questionnaires = new DepotsEnMemoire.Questionnaires();

        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, ETABLISSEMENT, "MPOC", 1, null),
                ECHEANCE.minus(Duration.ofDays(10)), "pilote.clinique"));
        protocoles.regles = List.of(new RegleAlerte.HorsSeuil(
                "SPO2-BAS", Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE));
    }

    private EnregistrerMesureRecue casDUtilisation(Instant maintenant) {
        return new EnregistrerMesureRecue(mesures, attendues, alertes, episodes, protocoles,
                Clock.fixed(maintenant, ZoneOffset.UTC), questionnaires);
    }

    private EnregistrerMesureRecue.Commande mesureSpo2(String valeur, Instant priseA) {
        return new EnregistrerMesureRecue.Commande(USAGER, Parametre.SATURATION_OXYGENE,
                new BigDecimal(valeur), priseA, "OXY-0042", ModeCollecte.AUTOMATIQUE);
    }

    @Test
    @DisplayName("enregistre la mesure et satisfait l'occurrence attendue")
    void enregistreEtSatisfait() {
        MesureAttendue occurrence = MesureAttendue.planifier(new PlanificationMesure(
                USAGER, ETABLISSEMENT, Parametre.SATURATION_OXYGENE, ECHEANCE, Duration.ofHours(2), 1));
        attendues.enregistrer(occurrence);
        protocoles.versions.put(ECHEANCE.minus(Duration.ofDays(10)),
                JeuDeSeuils.initial(USAGER, ECHEANCE.minus(Duration.ofDays(10)), "pilote",
                        Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));

        Instant priseA = ECHEANCE.plus(Duration.ofMinutes(5));
        var resultat = casDUtilisation(priseA).executer(mesureSpo2("96", priseA));

        assertThat(mesures.contenu).hasSize(1);
        assertThat(resultat.occurrenceRapprochee()).contains(occurrence.identifiant());
        assertThat(resultat.statutOccurrence()).contains(StatutMesureAttendue.SATISFAITE);
        assertThat(resultat.alertesGenerees()).isEmpty();
        assertThat(resultat.delaiDeTransmission()).isZero();
    }

    @Test
    @DisplayName("génère une alerte portant le seuil recopié lorsque la valeur est hors bornes")
    void genereUneAlerte() {
        protocoles.versions.put(ECHEANCE.minus(Duration.ofDays(10)),
                JeuDeSeuils.initial(USAGER, ECHEANCE.minus(Duration.ofDays(10)), "pilote",
                        Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));

        var resultat = casDUtilisation(ECHEANCE).executer(mesureSpo2("87", ECHEANCE));

        assertThat(resultat.alertesGenerees()).hasSize(1);
        Alerte alerte = alertes.contenu.getFirst();
        assertThat(alerte.niveau()).isEqualTo(NiveauAlerte.URGENTE);
        assertThat(alerte.seuilApplique()).contains(Seuil.auMoins(92));
        assertThat(alerte.mesureDeclenchante()).contains(mesures.contenu.getFirst().identifiant());
        assertThat(alerte.etablissement()).isEqualTo(ETABLISSEMENT);
    }

    @Test
    @DisplayName("une mesure retransmise après coupure bascule l'occurrence en « prise mais non transmise »")
    void retransmissionDifferee() {
        MesureAttendue occurrence = MesureAttendue.planifier(new PlanificationMesure(
                USAGER, ETABLISSEMENT, Parametre.SATURATION_OXYGENE, ECHEANCE, Duration.ofHours(2), 1));
        occurrence.echoir(ECHEANCE.plus(Duration.ofHours(3)));
        attendues.enregistrer(occurrence);
        protocoles.versions.put(ECHEANCE.minus(Duration.ofDays(10)),
                JeuDeSeuils.initial(USAGER, ECHEANCE.minus(Duration.ofDays(10)), "pilote",
                        Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));

        Instant priseA = ECHEANCE.plus(Duration.ofMinutes(30));
        Instant retourEnLigne = ECHEANCE.plus(Duration.ofDays(3));

        var resultat = casDUtilisation(retourEnLigne).executer(mesureSpo2("95", priseA));

        assertThat(resultat.statutOccurrence()).contains(StatutMesureAttendue.PRISE_NON_TRANSMISE);
        assertThat(resultat.delaiDeTransmission()).isEqualTo(
                Duration.between(priseA, retourEnLigne));
    }

    @Test
    @DisplayName("évalue une mesure retransmise avec les seuils de l'époque, non avec les seuils courants")
    void evalueAvecLesSeuilsDeLEpoque() {
        Instant ancien = ECHEANCE.minus(Duration.ofDays(10));
        Instant ajustement = ECHEANCE.plus(Duration.ofDays(1));

        // Seuil strict au moment de la prise, assoupli le lendemain par le pilote clinique.
        protocoles.versions.put(ancien, JeuDeSeuils.initial(USAGER, ancien, "pilote",
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));
        protocoles.versions.put(ajustement, new JeuDeSeuils(USAGER, 2, ajustement, "pilote",
                "Usager MPOC : valeur habituelle autour de 89 %",
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(86))));

        Instant priseA = ECHEANCE;                                  // seuil de l'époque : ≥ 92
        Instant retourEnLigne = ECHEANCE.plus(Duration.ofDays(3));   // seuil courant : ≥ 86

        var resultat = casDUtilisation(retourEnLigne).executer(mesureSpo2("88", priseA));

        // 88 est acceptable au regard du seuil courant, mais pas au regard de celui qui
        // s'appliquait à l'heure de prise. C'est ce dernier qui fait foi.
        assertThat(resultat.alertesGenerees()).hasSize(1);
        assertThat(alertes.contenu.getFirst().seuilApplique()).contains(Seuil.auMoins(92));
        assertThat(alertes.contenu.getFirst().numeroVersionSeuils()).isEqualTo(1);
    }

    @Test
    @DisplayName("refuse une mesure lorsqu'aucun épisode de suivi n'est ouvert")
    void refuseSansEpisodeOuvert() {
        episodes.contenu.clear();

        assertThatThrownBy(() -> casDUtilisation(ECHEANCE).executer(mesureSpo2("95", ECHEANCE)))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Aucun épisode de suivi ouvert");
    }

    @Test
    @DisplayName("refuse une mesure lorsque le suivi est suspendu")
    void refuseSuiviSuspendu() {
        episodes.contenu.getFirst().suspendre("Hospitalisation", "inf.roy", ECHEANCE.minus(Duration.ofDays(1)));

        assertThatThrownBy(() -> casDUtilisation(ECHEANCE).executer(mesureSpo2("95", ECHEANCE)))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("suspendu");
    }

    @Test
    @DisplayName("refuse une heure de prise très en avance : la date de l'appareil est fausse")
    void refuseUneHeureDePriseFuture() {
        assertThatThrownBy(() -> casDUtilisation(ECHEANCE)
                .executer(mesureSpo2("95", ECHEANCE.plus(Duration.ofHours(1)))))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("date de l'appareil");
    }

    @Test
    @DisplayName("tolère la dérive d'horloge d'un appareil, qui n'est jamais à la seconde près")
    void tolereLaDeriveDHorloge() {
        // Sans cette tolérance, la moindre seconde d'avance faisait refuser la mesure — et c'est
        // exactement ce qui se produisait : le simulateur d'objets connectés voyait ses trames
        // rejetées dès que l'horloge du serveur était en retard de deux secondes sur la sienne.
        // En production, cela aurait fait taire des appareils qui fonctionnent.
        var enAvance = casDUtilisation(ECHEANCE)
                .executer(mesureSpo2("95", ECHEANCE.plus(Duration.ofMinutes(2))));

        assertThat(enAvance).isNotNull();

        assertThatThrownBy(() -> casDUtilisation(ECHEANCE)
                .executer(mesureSpo2("95", ECHEANCE.plus(Duration.ofMinutes(6)))))
                .as("au-delà de la tolérance, ce n'est plus une dérive mais une date fausse")
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("enregistre une saisie manuelle sans appareil, en conservant son mode de collecte")
    void enregistreUneSaisieManuelle() {
        var commande = new EnregistrerMesureRecue.Commande(USAGER, Parametre.SATURATION_OXYGENE,
                new BigDecimal("95"), ECHEANCE, null, ModeCollecte.SAISIE_MILIEU_VIE);

        casDUtilisation(ECHEANCE).executer(commande);

        assertThat(mesures.contenu.getFirst().modeCollecte()).isEqualTo(ModeCollecte.SAISIE_MILIEU_VIE);
        assertThat(mesures.contenu.getFirst().appareil()).isEmpty();
    }

    // ----------------------------------------------------------------------------------------
    // Doubles en mémoire des ports
    // ----------------------------------------------------------------------------------------

    private static final class DepotMesuresEnMemoire implements DepotMesures {
        private final List<Mesure> contenu = new ArrayList<>();

        @Override
        public void enregistrer(Mesure mesure) {
            contenu.add(mesure);
        }

        @Override
        public List<Mesure> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       Parametre parametre, Instant depuis, Instant jusqua) {
            return contenu.stream()
                    .filter(mesure -> mesure.usager().equals(usager))
                    .filter(mesure -> mesure.parametre() == parametre)
                    .filter(mesure -> !mesure.priseA().isBefore(depuis) && !mesure.priseA().isAfter(jusqua))
                    .toList();
        }

        @Override
        public List<Mesure> dernieresMesures(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
            return contenu.stream().limit(limite).toList();
        }

        @Override
        public List<Mesure> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             ca.vinaitsolution.telesoin.domain.partage.Pagination pagination) {
            return List.of();
        }
    }

    @Test
    @DisplayName("la mesure se rattache à l'occurrence la plus proche, non à la première venue")
    void rapprochementParProximite() {
        /*
         * Deux occurrences peuvent voir leur fenêtre se recouvrir — un protocole à trois mesures
         * quotidiennes avec deux heures de tolérance en produit tous les jours. Attribuer la mesure
         * à la mauvaise laisse l'autre « non prise » : l'usager reçoit un rappel pour une mesure
         * qu'il vient de faire, et son taux d'adhérence baisse alors qu'il n'a rien manqué.
         */
        MesureAttendue matin = MesureAttendue.planifier(new PlanificationMesure(USAGER,
                ETABLISSEMENT, Parametre.SATURATION_OXYGENE, ECHEANCE, Duration.ofHours(4), 1));
        MesureAttendue midi = MesureAttendue.planifier(new PlanificationMesure(USAGER,
                ETABLISSEMENT, Parametre.SATURATION_OXYGENE, ECHEANCE.plus(Duration.ofHours(4)),
                Duration.ofHours(4), 1));
        attendues.enregistrer(matin);
        attendues.enregistrer(midi);

        // Prise à 11 h : dans les deux fenêtres, mais à une heure de midi et à trois du matin.
        Instant priseA = ECHEANCE.plus(Duration.ofHours(3));
        var resultat = casDUtilisation(priseA).executer(mesureSpo2("96", priseA));

        assertThat(resultat.occurrenceRapprochee()).contains(midi.identifiant());
    }

    @Test
    @DisplayName("le rattachement est écrit, non seulement calculé")
    void rapprochementEcrit() {
        // Sans l'écriture, l'occurrence resterait « planifiée » en base : le rappel partirait quand
        // même, pour une mesure déjà reçue.
        MesureAttendue occurrence = MesureAttendue.planifier(new PlanificationMesure(USAGER,
                ETABLISSEMENT, Parametre.SATURATION_OXYGENE, ECHEANCE, Duration.ofHours(2), 1));
        attendues.enregistrer(occurrence);

        Instant priseA = ECHEANCE.plus(Duration.ofMinutes(5));
        casDUtilisation(priseA).executer(mesureSpo2("96", priseA));

        assertThat(attendues.candidatesPourRapprochement(USAGER, Parametre.SATURATION_OXYGENE, priseA))
                .as("satisfaite, l'occurrence n'est plus candidate à un second rattachement")
                .isEmpty();
    }

    @Test
    @DisplayName("les réponses aux questionnaires ne sont lues que si une règle en dépend")
    void reponsesLuesSeulementSiUtiles() {
        /*
         * Optimisation qui a l'air d'un détail et n'en est pas un : la lecture des réponses
         * s'exécuterait à chaque mesure reçue, sur le chemin le plus fréquenté de la plateforme.
         * Un protocole qui n'a aucune règle sur les réponses ne doit rien payer pour une fonction
         * dont il ne se sert pas.
         */
        DepotQuestionnairesEspion espion = new DepotQuestionnairesEspion();
        questionnaires = espion;
        // Sans seuils en vigueur, l'évaluation sort avant d'atteindre les règles : la première
        // assertion aurait alors été vraie sans rien prouver.
        protocoles.versions.put(ECHEANCE.minus(Duration.ofDays(10)),
                JeuDeSeuils.initial(USAGER, ECHEANCE.minus(Duration.ofDays(10)), "pilote",
                        Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));

        Instant priseA = ECHEANCE.plus(Duration.ofMinutes(5));
        casDUtilisation(priseA).executer(mesureSpo2("96", priseA));

        assertThat(espion.lectures)
                .as("aucune règle du protocole ne porte sur une réponse")
                .isZero();

        protocoles.regles = List.of(new RegleAlerte.HorsSeuil("SPO2-BAS",
                        Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE),
                new RegleAlerte.ReponseAuQuestionnaire("DYSPNEE", Parametre.SATURATION_OXYGENE,
                        NiveauAlerte.VIGILANCE, "MPOC-HEBDO", "q_dyspnee",
                        java.util.Set.of("oui"), Duration.ofDays(7), false));

        casDUtilisation(priseA).executer(mesureSpo2("96", priseA));

        assertThat(espion.lectures).as("une règle en dépend désormais").isEqualTo(1);
    }

    @Test
    @DisplayName("une réponse déclarée dans la fenêtre de la règle, sur mesure hors seuil, alerte")
    void reponseObserveeDeclencheLAlerte() {
        // Les réponses lues doivent réellement parvenir au moteur, question par question : sans
        // cela la règle combinée « essoufflée et désaturée » ne se déclencherait jamais.
        protocoles.versions.put(ECHEANCE.minus(Duration.ofDays(10)),
                JeuDeSeuils.initial(USAGER, ECHEANCE.minus(Duration.ofDays(10)), "pilote",
                        Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));
        protocoles.regles = List.of(new RegleAlerte.ReponseAuQuestionnaire("DYSPNEE-ET-SPO2",
                Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, "MPOC-HEBDO", "q_dyspnee",
                java.util.Set.of("oui"), Duration.ofDays(7), true));
        questionnaires.enregistrerReponse(new ReponseQuestionnaire(UUID.randomUUID(), USAGER,
                ETABLISSEMENT, "MPOC-HEBDO", 1, ECHEANCE.minus(Duration.ofDays(2)),
                USAGER.toString(), ModeCollecte.SAISIE_USAGER,
                Map.of("q_dyspnee", "oui", "q_toux", "non")));

        var resultat = casDUtilisation(ECHEANCE).executer(mesureSpo2("89", ECHEANCE));

        assertThat(resultat.alertesGenerees()).hasSize(1);
        assertThat(alertes.contenu.getFirst().codeRegle()).isEqualTo("DYSPNEE-ET-SPO2");
        assertThat(alertes.contenu.getFirst().niveau()).isEqualTo(NiveauAlerte.VIGILANCE);
    }

    @Test
    @DisplayName("une candidate que le domaine refuse est écartée, la suivante est retenue")
    void candidateRefuseeParLeDomaine() {
        /*
         * Le port promet des candidates rattachables, mais c'est l'occurrence qui décide : une
         * lecture élargie (index, cache, adaptateur futur) qui livrerait une occurrence hors
         * fenêtre ne doit pas recevoir la mesure, ni empêcher la bonne de la recevoir.
         */
        MesureAttendue horsFenetre = MesureAttendue.planifier(new PlanificationMesure(USAGER,
                ETABLISSEMENT, Parametre.SATURATION_OXYGENE, ECHEANCE.minus(Duration.ofMinutes(30)),
                Duration.ofMinutes(10), 1));
        MesureAttendue bonne = MesureAttendue.planifier(new PlanificationMesure(USAGER,
                ETABLISSEMENT, Parametre.SATURATION_OXYGENE, ECHEANCE.plus(Duration.ofHours(1)),
                Duration.ofHours(2), 1));
        attendues = new DepotMesuresAttenduesEnMemoire() {
            @Override
            public List<MesureAttendue> candidatesPourRapprochement(IdentifiantUsager usager,
                                                                    Parametre parametre,
                                                                    Instant prisA) {
                return List.of(horsFenetre, bonne);
            }
        };

        var resultat = casDUtilisation(ECHEANCE).executer(mesureSpo2("96", ECHEANCE));

        assertThat(resultat.occurrenceRapprochee()).contains(bonne.identifiant());
        assertThat(horsFenetre.statut()).isEqualTo(StatutMesureAttendue.PLANIFIEE);
    }

    /** Compte les lectures de réponses, pour prouver qu'elles n'ont pas lieu inutilement. */
    private static final class DepotQuestionnairesEspion extends DepotsEnMemoire.Questionnaires {

        private int lectures;

        @Override
        public List<ReponseQuestionnaire> reponsesDe(ContexteAutorisation contexte,
                                                     IdentifiantUsager usager, int limite) {
            lectures++;
            return super.reponsesDe(contexte, usager, limite);
        }
    }

    private static class DepotMesuresAttenduesEnMemoire implements DepotMesuresAttendues {
        private final List<MesureAttendue> contenu = new ArrayList<>();

        /**
         * Copiée à l'écriture <strong>et</strong> à la lecture.
         *
         * <p>Le rapprochement mute l'occurrence puis l'enregistre. Rendre la référence stockée
         * faisait paraître le rattachement effectué même sans écriture : le test passait sur une
         * occurrence qui, en base, serait restée « planifiée » — et l'usager aurait reçu un rappel
         * pour une mesure qu'il venait de transmettre.
         */
        private static MesureAttendue copie(MesureAttendue attendue) {
            return MesureAttendue.reconstituer(attendue.identifiant(),
                    new PlanificationMesure(attendue.usager(), attendue.etablissement(),
                            attendue.parametre(), attendue.echeance(), attendue.tolerance(),
                            attendue.numeroVersionProtocole()),
                    new EtatPersisteOccurrence(attendue.statut(), attendue.resolueA().orElse(null),
                            attendue.mesureRattachee().orElse(null), null));
        }

        @Override
        public void enregistrer(MesureAttendue attendue) {
            contenu.removeIf(existante -> existante.identifiant().equals(attendue.identifiant()));
            contenu.add(copie(attendue));
        }

        @Override
        public void enregistrerToutes(List<MesureAttendue> lot) {
            lot.forEach(this::enregistrer);
        }

        @Override
        public List<MesureAttendue> candidatesPourRapprochement(IdentifiantUsager usager,
                                                                Parametre parametre, Instant prisA) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.usager().equals(usager))
                    .filter(occurrence -> occurrence.parametre() == parametre)
                    .filter(occurrence -> occurrence.fenetre().contient(prisA))
                    .filter(occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE
                            || occurrence.statut() == StatutMesureAttendue.NON_PRISE)
                    .map(DepotMesuresAttenduesEnMemoire::copie)
                    .toList();
        }

        @Override
        public List<MesureAttendue> echuesNonResolues(Instant maintenant, int limite) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE)
                    .filter(occurrence -> maintenant.isAfter(occurrence.fenetre().fin()))
                    .limit(limite)
                    .toList();
        }

        @Override
        public List<MesureAttendue> recentes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             Parametre parametre, int limite) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.usager().equals(usager))
                    .filter(occurrence -> occurrence.parametre() == parametre)
                    .sorted(Comparator.comparing(MesureAttendue::echeance).reversed())
                    .limit(limite)
                    .toList();
        }

        @Override
        public List<MesureAttendue> recentesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                               int limite) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.usager().equals(usager))
                    .sorted(Comparator.comparing(MesureAttendue::echeance).reversed())
                    .limit(limite)
                    .toList();
        }

        @Override
        public Optional<MesureAttendue> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream()
                    .filter(occurrence -> occurrence.identifiant().equals(identifiant))
                    .findFirst();
        }
    }

    private static final class DepotAlertesEnMemoire implements DepotAlertes {
        private final List<Alerte> contenu = new ArrayList<>();

        @Override
        public void enregistrer(Alerte alerte) {
            contenu.removeIf(existante -> existante.identifiant().equals(alerte.identifiant()));
            contenu.add(alerte);
        }

        @Override
        public Optional<Alerte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream().filter(alerte -> alerte.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public Page<Alerte> fileOuverte(ContexteAutorisation contexte,
                                        java.util.Set<ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte> niveaux,
                                        PorteeDeLecture portee, Pagination pagination) {
            List<Alerte> ouvertes = contenu.stream()
                    .filter(alerte -> alerte.etablissement().equals(contexte.etablissement()))
                    .filter(alerte -> !alerte.etat().estTerminal())
                    .toList();
            return Page.de(ouvertes, pagination, ouvertes.size());
        }

        @Override
        public CompteursAlertes compteurs(ContexteAutorisation contexte, PorteeDeLecture portee) {
            return new CompteursAlertes(contenu.size(), 0, contenu.size(), null);
        }

        @Override
        public List<Alerte> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager, int limite) {
            return contenu.stream()
                    .filter(alerte -> alerte.usager().equals(usager))
                    .limit(limite)
                    .toList();
        }

        @Override
        public List<Alerte> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             ca.vinaitsolution.telesoin.domain.partage.Pagination pagination) {
            return List.of();
        }
    }

    private static final class DepotEpisodesEnMemoire implements DepotEpisodesSuivi {
        private final List<EpisodeSuivi> contenu = new ArrayList<>();

        @Override
        public void enregistrer(EpisodeSuivi episode) {
            contenu.removeIf(existant -> existant.identifiant().equals(episode.identifiant()));
            contenu.add(episode);
        }

        @Override
        public Optional<EpisodeSuivi> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream().filter(episode -> episode.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public Optional<EpisodeSuivi> episodeOuvert(IdentifiantUsager usager) {
            return contenu.stream()
                    .filter(episode -> episode.usager().equals(usager))
                    .filter(episode -> !episode.etat().estTerminal())
                    .findFirst();
        }

        @Override
        public Optional<EpisodeSuivi> episodeOuvertDe(ContexteAutorisation contexte,
                                                      IdentifiantUsager usager) {
            return episodeOuvert(usager)
                    .filter(episode -> episode.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public Page<EpisodeSuivi> cohorte(ContexteAutorisation contexte, CritereCohorte criteres,
                                          PorteeDeLecture portee, Pagination pagination) {
            return Page.de(contenu, pagination, contenu.size());
        }

        @Override
        public long compterUsagersUniques(ContexteAutorisation contexte) {
            return contenu.stream().map(EpisodeSuivi::usager).distinct().count();
        }

        @Override
        public long compterSuivisDansLEtat(ContexteAutorisation contexte, EtatSuivi etat) {
            return contenu.stream().filter(episode -> episode.etat() == etat).count();
        }
    }

    /** Restitue la version de seuils en vigueur à une date donnée — cœur du régime versionné. */
    private static final class DepotProtocolesEnMemoire implements DepotProtocoles {
        private final TreeMap<Instant, JeuDeSeuils> versions = new TreeMap<>();
        private List<RegleAlerte> regles = List.of();

        @Override
        public List<RegleAlerte> reglesApplicables(String codeProtocole, int numeroVersion) {
            return regles;
        }

        @Override
        public Optional<JeuDeSeuils> seuilsEnVigueur(IdentifiantUsager usager, Instant aLaDate) {
            return Optional.ofNullable(versions.floorEntry(aLaDate)).map(Map.Entry::getValue);
        }

        @Override
        public void enregistrerSeuils(JeuDeSeuils seuils) {
            versions.put(seuils.entreeEnVigueur(), seuils);
        }
    }
}
