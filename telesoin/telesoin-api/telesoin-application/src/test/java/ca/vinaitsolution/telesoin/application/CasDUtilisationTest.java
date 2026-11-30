package ca.vinaitsolution.telesoin.application;

import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.alerte.TraiterAlerte;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.espaceusager.ConsulterEspaceUsager;
import ca.vinaitsolution.telesoin.application.espaceusager.RepondreAuQuestionnaire;
import ca.vinaitsolution.telesoin.application.espaceusager.SaisirMesureParUsager;
import ca.vinaitsolution.telesoin.application.mesure.EchoirOccurrencesAttendues;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.protocole.InscrireUsagerAuSuivi;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Cas d'utilisation de la couche application, éprouvés contre des doubles en mémoire.
 *
 * <p>Aucune base de données, aucun conteneur Spring : c'est précisément ce que l'architecture
 * hexagonale doit rendre possible. Ce qui est vérifié ici n'est pas la mécanique technique mais les
 * décisions — qui a le droit de faire quoi, ce qui est refusé, et ce qui est enregistré.
 */
@DisplayName("Cas d'utilisation")
class CasDUtilisationTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Mesures mesures;
    private DepotsEnMemoire.MesuresAttendues attendues;
    private DepotsEnMemoire.Alertes alertes;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Protocoles protocoles;
    private DepotsEnMemoire.Consentements consentements;
    private DepotsEnMemoire.Questionnaires questionnaires;

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    @BeforeEach
    void preparer() {
        mesures = new DepotsEnMemoire.Mesures();
        attendues = new DepotsEnMemoire.MesuresAttendues();
        alertes = new DepotsEnMemoire.Alertes();
        episodes = new DepotsEnMemoire.Episodes();
        protocoles = new DepotsEnMemoire.Protocoles();
        consentements = new DepotsEnMemoire.Consentements();
        questionnaires = new DepotsEnMemoire.Questionnaires();
    }

    private ContexteAutorisation contexte(String utilisateur, IdentifiantEtablissement etablissement,
                                          Role... roles) {
        Set<Role> ensemble = roles.length == 0
                ? EnumSet.noneOf(Role.class)
                : EnumSet.copyOf(List.of(roles));
        return new ContexteAutorisation(utilisateur, etablissement, Set.of(), ensemble);
    }

    private void ouvrirUnEpisode(IdentifiantEtablissement etablissement, String protocole) {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, etablissement, protocole, 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
        protocoles.enregistrerSeuils(JeuDeSeuils.initial(USAGER, MAINTENANT.minus(Duration.ofDays(10)),
                "pilote.clinique", Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));
    }

    private Alerte alerteOuverte(IdentifiantEtablissement etablissement, NiveauAlerte niveau,
                                 Instant generation) {
        Alerte alerte = Alerte.generer(new SignalementAlerte(USAGER, etablissement, "SPO2-BAS",
                "Saturation basse", niveau, Parametre.SATURATION_OXYGENE, new BigDecimal("87"),
                Seuil.auMoins(92), 1, UUID.randomUUID(), null), generation);
        alertes.enregistrer(alerte);
        return alerte;
    }

    // ------------------------------------------------------------------ Inscription

    @Nested
    @DisplayName("Inscription au suivi")
    class Inscription {

        private InscrireUsagerAuSuivi casDUtilisation() {
            return new InscrireUsagerAuSuivi(episodes, attendues, protocoles, horloge);
        }

        private InscrireUsagerAuSuivi.Commande commande() {
            return new InscrireUsagerAuSuivi.Commande(USAGER, "MPOC", 1, null,
                    Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)),
                    Map.of(Parametre.SATURATION_OXYGENE, Duration.ofDays(1)),
                    Duration.ofHours(4));
        }

        @Test
        @DisplayName("ouvre l'épisode, fixe les seuils et matérialise les occurrences attendues")
        void ouvreEtPlanifie() {
            UUID identifiant = casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INSCRIPTION), commande());

            assertThat(identifiant).isNotNull();
            assertThat(episodes.contenu).hasSize(1);
            assertThat(protocoles.seuilsEnVigueur(USAGER, MAINTENANT)).isPresent();
            // Horizon de 14 jours, une occurrence par jour.
            assertThat(attendues.contenu).hasSize(14);
            assertThat(attendues.contenu).allMatch(
                    occurrence -> occurrence.statut() == StatutMesureAttendue.PLANIFIEE);
        }

        @Test
        @DisplayName("exige le rôle d'inscription")
        void exigeLeRole() {
            assertThatThrownBy(() -> casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), commande()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refuse un second épisode ouvert pour le même usager")
        void refuseUnSecondEpisode() {
            ouvrirUnEpisode(CAPITALE, "MPOC");

            assertThatThrownBy(() -> casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INSCRIPTION), commande()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà un épisode de suivi ouvert");
        }

        @Test
        @DisplayName("refuse une fréquence de mesure nulle ou négative")
        void refuseUneFrequenceInvalide() {
            InscrireUsagerAuSuivi.Commande invalide = new InscrireUsagerAuSuivi.Commande(USAGER,
                    "MPOC", 1, null, Map.of(), Map.of(Parametre.POIDS, Duration.ZERO),
                    Duration.ofHours(2));

            assertThatThrownBy(() -> casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INSCRIPTION), invalide))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("positive");
        }
    }

    // ------------------------------------------------------------------ Ordonnanceur

    @Nested
    @DisplayName("Échéance des occurrences")
    class Echeances {

        @Test
        @DisplayName("fait basculer en « non prise » les occurrences échues sans donnée")
        void faitEchoir() {
            attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.minus(Duration.ofDays(1)),
                    Duration.ofHours(2), 1)));
            attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.plus(Duration.ofDays(1)),
                    Duration.ofHours(2), 1)));

            int basculees = new EchoirOccurrencesAttendues(attendues, horloge).executer();

            assertThat(basculees).isEqualTo(1);
            assertThat(attendues.contenu).filteredOn(
                    occurrence -> occurrence.statut() == StatutMesureAttendue.NON_PRISE).hasSize(1);
        }

        @Test
        @DisplayName("ne fait rien lorsqu'aucune occurrence n'est échue")
        void neFaitRienSansEcheance() {
            assertThat(new EchoirOccurrencesAttendues(attendues, horloge).executer()).isZero();
        }

        @Test
        @DisplayName("la bascule est écrite : un second passage ne la refait pas")
        void basculeEcrite() {
            /*
             * Cet ordonnanceur repasse à intervalle régulier. Si la bascule n'était pas persistée,
             * chaque passage rebasculerait les mêmes occurrences : le compte rendu d'exploitation
             * annoncerait une activité constante, et un rappel de mesure manquée partirait à
             * chaque tour vers un usager qui n'a rien à se reprocher.
             */
            attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.minus(Duration.ofDays(1)),
                    Duration.ofHours(2), 1)));

            assertThat(new EchoirOccurrencesAttendues(attendues, horloge).executer()).isEqualTo(1);
            assertThat(new EchoirOccurrencesAttendues(attendues, horloge).executer())
                    .as("le second passage ne trouve plus rien à faire basculer")
                    .isZero();
        }
    }

    // ------------------------------------------------------------------ Alertes

    @Nested
    @DisplayName("Traitement d'une alerte")
    class Traitement {

        private final ReferentielsDEssai referentiels = new ReferentielsDEssai();

        private TraiterAlerte casDUtilisation() {
            return new TraiterAlerte(alertes, new DepotsEnMemoire.Organisation(), referentiels.consultation(),
                    horloge);
        }

        private UUID motif(String code) {
            return referentiels.motifDeFermeture(CAPITALE, code);
        }

        @Test
        @DisplayName("enchaîne consultation, prise en charge et fermeture documentée")
        void enchaineLeCycle() {
            Alerte alerte = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            casDUtilisation().prendreEnCharge(contexte, alerte.identifiant());
            casDUtilisation().fermer(contexte, alerte.identifiant(), motif("SUIVI_TELEPHONIQUE"),
                    "Usager rejoint");

            Alerte relue = alertes.parIdentifiant(contexte, alerte.identifiant()).orElseThrow();
            assertThat(relue.etat()).isEqualTo(EtatAlerte.FERMEE);
            assertThat(relue.disposition()).contains(new IdentifiantValeur(motif("SUIVI_TELEPHONIQUE")));
            assertThat(relue.estFauxPositif()).isFalse();
            assertThat(relue.intervenantResponsable()).contains("inf.tremblay");
        }

        @Test
        @DisplayName("le faux positif se lit sur l'attribut du motif, y compris d'un motif créé par l'établissement")
        void fauxPositifSurLAttribut() {
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);
            UUID capteurMalPlace = referentiels.ajouter(CAPITALE, Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE,
                    "CAPTEUR_MAL_PLACE", Map.of(Alerte.EST_UN_FAUX_POSITIF, "true"));
            Alerte semee = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);
            Alerte creee = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);

            casDUtilisation().fermer(contexte, semee.identifiant(), motif("FAUX_POSITIF"), null);
            casDUtilisation().fermer(contexte, creee.identifiant(), capteurMalPlace, null);

            assertThat(alertes.parIdentifiant(contexte, semee.identifiant()).orElseThrow().estFauxPositif()).isTrue();
            assertThat(alertes.parIdentifiant(contexte, creee.identifiant()).orElseThrow().estFauxPositif()).isTrue();
        }

        @Test
        @DisplayName("un motif désactivé ne se choisit plus; l'alerte déjà fermée sur lui le garde")
        void motifDesactive() {
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);
            UUID aucuneAction = motif("AUCUNE_ACTION_REQUISE");
            Alerte fermeeAvant = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);
            casDUtilisation().fermer(contexte, fermeeAvant.identifiant(), aucuneAction, null);
            referentiels.desactiver(CAPITALE, Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE, aucuneAction);
            Alerte ouverte = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);

            assertThatThrownBy(() -> casDUtilisation().fermer(contexte, ouverte.identifiant(), aucuneAction, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("désactivée");
            assertThat(alertes.parIdentifiant(contexte, ouverte.identifiant()).orElseThrow().etat())
                    .isNotEqualTo(EtatAlerte.FERMEE);
            assertThat(alertes.parIdentifiant(contexte, fermeeAvant.identifiant()).orElseThrow().disposition())
                    .contains(new IdentifiantValeur(aucuneAction));
        }

        @Test
        @DisplayName("fermer sans motif est refusé")
        void sansMotif() {
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);
            Alerte alerte = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);

            assertThatThrownBy(() -> casDUtilisation().fermer(contexte, alerte.identifiant(), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("prendre en charge consigne aussi la consultation, et donc son délai")
        void priseEnChargeConsigneLaConsultation() {
            /*
             * Prendre en charge sans consigner la consultation laisserait le délai de première
             * consultation vide sur toutes les alertes prises en charge directement — c'est-à-dire
             * la plupart. La section 17.1 demande précisément ce délai : il mesure le temps entre
             * le signal et le premier regard humain, et sans lui la traçabilité annonce des trous
             * là où le travail a bien eu lieu.
             */
            Alerte alerte = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            casDUtilisation().prendreEnCharge(contexte, alerte.identifiant());

            Alerte relue = alertes.parIdentifiant(contexte, alerte.identifiant()).orElseThrow();
            assertThat(relue.delaiAvantConsultation())
                    .as("la consultation est consignée, non sautée")
                    .isPresent();
            assertThat(relue.delaiAvantPriseEnCharge()).isPresent();
        }

        @Test
        @DisplayName("consulte sans prendre en charge")
        void consulteSeulement() {
            Alerte alerte = alerteOuverte(CAPITALE, NiveauAlerte.VIGILANCE, MAINTENANT);
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            casDUtilisation().consulter(contexte, alerte.identifiant());

            assertThat(alertes.parIdentifiant(contexte, alerte.identifiant()).orElseThrow().etat())
                    .isEqualTo(EtatAlerte.CONSULTEE);
        }

        @Test
        @DisplayName("escalade en conservant la justification")
        void escalade() {
            Alerte alerte = alerteOuverte(CAPITALE, NiveauAlerte.CRITIQUE, MAINTENANT);
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            casDUtilisation().escalader(contexte, alerte.identifiant(), "Usager injoignable");

            Alerte relue = alertes.parIdentifiant(contexte, alerte.identifiant()).orElseThrow();
            assertThat(relue.etat()).isEqualTo(EtatAlerte.ESCALADEE);
            assertThat(relue.transitions()).last()
                    .satisfies(transition -> assertThat(transition.note()).isEqualTo("Usager injoignable"));
        }

        @Test
        @DisplayName("refuse un intervenant d'un autre établissement")
        void refuseUnAutreEtablissement() {
            Alerte alerte = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);
            ContexteAutorisation abitibi = contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> casDUtilisation().consulter(abitibi, alerte.identifiant()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("exige le rôle d'intervenant")
        void exigeLeRole() {
            Alerte alerte = alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);
            ContexteAutorisation pilote = contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE);

            assertThatThrownBy(() -> casDUtilisation().consulter(pilote, alerte.identifiant()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("signale une alerte inexistante")
        void signaleUneAlerteInexistante() {
            ContexteAutorisation contexte = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> casDUtilisation().consulter(contexte, UUID.randomUUID()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    // ------------------------------------------------------------------ Tableau de bord

    @Nested
    @DisplayName("File du tableau de bord")
    class File {

        private ConsulterFileAlertes casDUtilisation() {
            return new ConsulterFileAlertes(alertes, episodes,
                    new PorteeDesEquipes(new DepotsEnMemoire.Organisation()), horloge);
        }

        @Test
        @DisplayName("trie par priorité décroissante, puis par ancienneté")
        void trieParPriorite() {
            alerteOuverte(CAPITALE, NiveauAlerte.VIGILANCE, MAINTENANT.minus(Duration.ofHours(5)));
            alerteOuverte(CAPITALE, NiveauAlerte.CRITIQUE, MAINTENANT.minus(Duration.ofMinutes(2)));
            alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT.minus(Duration.ofHours(1)));

            List<ConsulterFileAlertes.LigneFile> file = casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), java.util.Set.of(), Pagination.premiere())
                    .page().elements();

            assertThat(file).extracting(ConsulterFileAlertes.LigneFile::niveau)
                    .containsExactly(NiveauAlerte.CRITIQUE, NiveauAlerte.URGENTE, NiveauAlerte.VIGILANCE);
        }

        @Test
        @DisplayName("signale les alertes dont le délai de prise en charge est dépassé")
        void signaleLesDelaisDepasses() {
            alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT.minus(Duration.ofHours(9)));

            List<ConsulterFileAlertes.LigneFile> file = casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), java.util.Set.of(), Pagination.premiere())
                    .page().elements();

            assertThat(file.getFirst().escaladeRequise()).isTrue();
            assertThat(file.getFirst().minutesEcoulees()).isEqualTo(540);
            assertThat(file.getFirst().seuilApplique()).isEqualTo("≥ 92");
        }

        @Test
        @DisplayName("signale l'escalade selon le délai que l'établissement fixe à chaque niveau (ADR-0108)")
        void delaisDeLEtablissement() {
            alerteOuverte(CAPITALE, NiveauAlerte.VIGILANCE, MAINTENANT.minus(Duration.ofHours(1)));
            ConsulterFileAlertes avecDelais = new ConsulterFileAlertes(alertes, episodes,
                    new PorteeDesEquipes(new DepotsEnMemoire.Organisation()),
                    (etablissement, niveau) -> Duration.ofMinutes(niveau == NiveauAlerte.VIGILANCE ? 30 : 600), horloge);
            ContexteAutorisation intervenante = contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThat(avecDelais.executer(intervenante, java.util.Set.of(), Pagination.premiere()).page().elements()
                    .getFirst().escaladeRequise()).as("une heure passée, 30 minutes fixées").isTrue();
            assertThat(avecDelais.parUsager(intervenante, USAGER, 10).getFirst().escaladeRequise()).isTrue();
            assertThat(casDUtilisation().executer(intervenante, java.util.Set.of(), Pagination.premiere()).page()
                    .elements().getFirst().escaladeRequise()).as("délai livré : 24 heures").isFalse();
        }

        @Test
        @DisplayName("cloisonne par établissement")
        void cloisonne() {
            alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);

            assertThat(casDUtilisation()
                    .executer(contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT), java.util.Set.of(), Pagination.premiere())
                    .page().elements()).isEmpty();
        }

        @Test
        @DisplayName("liste les alertes d'un usager, les plus récentes d'abord")
        void listeParUsager() {
            alerteOuverte(CAPITALE, NiveauAlerte.VIGILANCE, MAINTENANT.minus(Duration.ofDays(2)));
            alerteOuverte(CAPITALE, NiveauAlerte.URGENTE, MAINTENANT);

            List<ConsulterFileAlertes.LigneFile> file = casDUtilisation()
                    .parUsager(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER, 10);

            assertThat(file).hasSize(2);
            assertThat(file.getFirst().niveau()).isEqualTo(NiveauAlerte.URGENTE);
        }

        @Test
        @DisplayName("exige un rôle habilité")
        void exigeUnRole() {
            assertThatThrownBy(() -> casDUtilisation()
                    .executer(contexte("magasin.parc", CAPITALE, Role.ROLE_TS_PARC), java.util.Set.of(), Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    // ------------------------------------------------------------------ Dossier

    @Nested
    @DisplayName("Dossier de télésuivi")
    class Dossier {

        private ConsulterDossierUsager casDUtilisation() {
            return new ConsulterDossierUsager(episodes,
                    new ConsulterDossierUsager.Lectures(mesures, attendues, alertes, protocoles),
                    new PorteeDesEquipes(new DepotsEnMemoire.Organisation()), horloge);
        }

        @Test
        @DisplayName("décompose l'adhésion et exclut les occurrences encore planifiées du dénominateur")
        void decomposeLAdherence() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            ajouterOccurrence(StatutMesureAttendue.SATISFAITE, 5);
            ajouterOccurrence(StatutMesureAttendue.SATISFAITE, 4);
            ajouterOccurrence(StatutMesureAttendue.PRISE_NON_TRANSMISE, 3);
            ajouterOccurrence(StatutMesureAttendue.NON_PRISE, 2);
            attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.plus(Duration.ofDays(1)),
                    Duration.ofHours(2), 1)));

            ConsulterDossierUsager.Dossier dossier = casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER);

            assertThat(dossier.adherence().attendues()).isEqualTo(4);
            assertThat(dossier.adherence().satisfaites()).isEqualTo(2);
            assertThat(dossier.adherence().prisesNonTransmises()).isEqualTo(1);
            assertThat(dossier.adherence().nonPrises()).isEqualTo(1);
            assertThat(dossier.adherence().tauxTransmissionPourcent()).isEqualTo(75);
        }

        @Test
        @DisplayName("construit les séries avec le seuil applicable et repère la transmission différée")
        void construitLesSeries() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("95"), MAINTENANT.minus(Duration.ofDays(2)),
                    MAINTENANT.minus(Duration.ofDays(2)), "OXY-1"));
            mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("94"), MAINTENANT.minus(Duration.ofDays(1)),
                    MAINTENANT, "OXY-1"));

            ConsulterDossierUsager.Dossier dossier = casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER);

            assertThat(dossier.series()).hasSize(1);
            assertThat(dossier.series().getFirst().seuilApplicable()).isEqualTo("≥ 92");
            assertThat(dossier.series().getFirst().points()).hasSize(2);
            assertThat(dossier.series().getFirst().points().getLast().transmiseEnDiffere()).isTrue();
            assertThat(dossier.joursDeSuivi()).isEqualTo(10);
        }

        @Test
        @DisplayName("les séries suivent l'ordre des paramètres, et leurs points la chronologie")
        void ordreDesSeriesEtDesPoints() {
            /*
             * Deux tris pour deux lectures. Les séries suivent l'ordre du catalogue de paramètres :
             * l'intervenante ouvre toujours le même dossier au même endroit, et un ordre qui varie
             * d'un rafraîchissement à l'autre — ce que produit un regroupement non trié — l'oblige
             * à chercher la courbe qu'elle regardait. Les points, eux, vont du plus ancien au plus
             * récent : c'est ce qui fait une courbe plutôt qu'un nuage.
             */
            ouvrirUnEpisode(CAPITALE, "MPOC");
            for (Parametre parametre : List.of(Parametre.POIDS, Parametre.SATURATION_OXYGENE)) {
                mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE, parametre,
                        new BigDecimal("80"), MAINTENANT.minus(Duration.ofDays(1)),
                        MAINTENANT.minus(Duration.ofDays(1)), "APP-1"));
                mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE, parametre,
                        new BigDecimal("81"), MAINTENANT.minus(Duration.ofDays(3)),
                        MAINTENANT.minus(Duration.ofDays(3)), "APP-1"));
            }

            ConsulterDossierUsager.Dossier dossier = casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER);

            assertThat(dossier.series())
                    .extracting(serie -> serie.parametre().ordinal())
                    .as("les séries suivent l'ordre du catalogue, non celui du regroupement")
                    .isSorted();
            assertThat(dossier.series()).allSatisfy(serie ->
                    assertThat(serie.points())
                            .extracting(ConsulterDossierUsager.Point::priseA)
                            .as("les points vont du plus ancien au plus récent")
                            .isSorted());
        }

        @Test
        @DisplayName("les alertes résumées vont de la plus récente à la plus ancienne, avec leur motif")
        void alertesResumees() {
            // Le dossier montre les dernières alertes de la personne. Les rendre vides, ou dans un
            // ordre quelconque, ferait ouvrir le dossier sans voir ce qui vient de s'y passer.
            ouvrirUnEpisode(CAPITALE, "MPOC");
            alertes.enregistrer(Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-BAS",
                    "Saturation sous le plancher", NiveauAlerte.URGENTE,
                    Parametre.SATURATION_OXYGENE, new BigDecimal("88"), null, 1,
                    UUID.randomUUID(), null), MAINTENANT.minus(Duration.ofDays(3))));
            alertes.enregistrer(Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-BAS",
                    "Nouvelle désaturation", NiveauAlerte.VIGILANCE,
                    Parametre.SATURATION_OXYGENE, new BigDecimal("90"), null, 1,
                    UUID.randomUUID(), null), MAINTENANT.minus(Duration.ofHours(2))));

            ConsulterDossierUsager.Dossier dossier = casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER);

            assertThat(dossier.alertes()).hasSize(2);
            assertThat(dossier.alertes())
                    .extracting(ConsulterDossierUsager.AlerteResumee::motif)
                    .containsExactly("Nouvelle désaturation", "Saturation sous le plancher");
            assertThat(dossier.alertes()).allSatisfy(resume -> {
                assertThat(resume.identifiant()).isNotBlank();
                assertThat(resume.niveau()).isNotBlank();
                assertThat(resume.etat()).isNotBlank();
            });
        }

        @Test
        @DisplayName("un taux de 100 % lorsqu'aucune occurrence n'est encore échue")
        void tauxParDefaut() {
            ouvrirUnEpisode(CAPITALE, "MPOC");

            assertThat(casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER)
                    .adherence().tauxTransmissionPourcent()).isEqualTo(100);
        }

        @Test
        @DisplayName("signale l'absence d'épisode ouvert")
        void signaleLAbsenceDEpisode() {
            assertThatThrownBy(() -> casDUtilisation()
                    .executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT), USAGER))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        private void ajouterOccurrence(StatutMesureAttendue statut, int joursAvant) {
            MesureAttendue occurrence = MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.minus(Duration.ofDays(joursAvant)),
                    Duration.ofHours(2), 1));

            if (statut == StatutMesureAttendue.SATISFAITE) {
                occurrence.rapprocher(mesureDans(occurrence), occurrence.echeance());
            } else if (statut == StatutMesureAttendue.NON_PRISE) {
                occurrence.echoir(occurrence.echeance().plus(Duration.ofHours(3)));
            } else if (statut == StatutMesureAttendue.PRISE_NON_TRANSMISE) {
                occurrence.echoir(occurrence.echeance().plus(Duration.ofHours(3)));
                occurrence.rapprocher(mesureDans(occurrence), MAINTENANT);
            }
            attendues.enregistrer(occurrence);
        }

        private Mesure mesureDans(MesureAttendue occurrence) {
            return Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("95"), occurrence.echeance(), MAINTENANT, "OXY-1");
        }
    }

    // ------------------------------------------------------------------ Espace usager

    @Nested
    @DisplayName("Espace de l'usager")
    class Espace {

        private ConsulterEspaceUsager consultation() {
            return new ConsulterEspaceUsager(episodes, mesures, attendues, questionnaires,
                    consentements, horloge);
        }

        private SaisirMesureParUsager saisie() {
            return new SaisirMesureParUsager(new EnregistrerMesureRecue(mesures, attendues, alertes,
                    episodes, protocoles, horloge, questionnaires),
                    PorteesDEssai.duDossier(consentements, horloge), horloge);
        }

        private final DepotsEnMemoire.Taches taches = new DepotsEnMemoire.Taches();

        private RepondreAuQuestionnaire reponse() {
            return new RepondreAuQuestionnaire(questionnaires, episodes, consentements, taches,
                    new CyclesDeVieDEssai(horloge).cycles(), horloge);
        }

        private ContexteAutorisation lUsager() {
            return contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);
        }

        private void preparerLeQuestionnaire() {
            questionnaires.versions.add(new VersionQuestionnaire("MPOC-SYMPTOMES", 1,
                    "Comment allez-vous ?",
                    List.of(Question.ouiNon("essoufflement", "Plus essoufflé ?", true),
                            new Question("note", "Autre chose ?", null, TypeQuestion.TEXTE, List.of(), false)),
                    MAINTENANT.minus(Duration.ofDays(30))));
            questionnaires.rattachements.put("MPOC", List.of("MPOC-SYMPTOMES"));
        }

        /** Questionnaire avec relance conditionnelle et règle de suite — section 10.3. */
        private void preparerUnParcoursAdaptatif() {
            Question essoufflement = new Question("ESSOUFFLEMENT", "Votre essoufflement", null,
                    TypeQuestion.ECHELLE,
                    List.of(new ca.vinaitsolution.telesoin.domain.questionnaire.Choix("HABITUEL", "Comme d'habitude"),
                            new ca.vinaitsolution.telesoin.domain.questionnaire.Choix("BEAUCOUP_PLUS", "Beaucoup plus")),
                    true);
            Question relance = new Question("DEPUIS_QUAND", "Depuis combien de jours ?", null,
                    TypeQuestion.TEXTE, List.of(), true)
                    .conditionnee(ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage
                            .siLaReponseEst("ESSOUFFLEMENT", "BEAUCOUP_PLUS"));

            questionnaires.versions.add(new VersionQuestionnaire("MPOC-ADAPTATIF", 1,
                    "Suivi quotidien", List.of(essoufflement, relance),
                    List.of(new ca.vinaitsolution.telesoin.domain.questionnaire.RegleReponse(
                            "RAPPEL-MPOC", "ESSOUFFLEMENT", java.util.Set.of("BEAUCOUP_PLUS"),
                            "Rappeler l'usager : essoufflement nettement accru",
                            Duration.ofHours(4))),
                    MAINTENANT.minus(Duration.ofDays(30))));
            questionnaires.rattachements.put("MPOC", List.of("MPOC-ADAPTATIF"));
        }

        @Test
        @DisplayName("une réponse alarmante ouvre une tâche pour l'équipe")
        void laReponseOuvreUneTache() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerUnParcoursAdaptatif();

            reponse().executer(lUsager(), new RepondreAuQuestionnaire.Commande(USAGER,
                    "MPOC-ADAPTATIF",
                    Map.of("ESSOUFFLEMENT", "BEAUCOUP_PLUS", "DEPUIS_QUAND", "trois jours")));

            // Sans cela, la réponse attendait qu'un intervenant ouvre le dossier et la lise : le
            // questionnaire n'était qu'un formulaire d'archive.
            assertThat(taches.contenu).singleElement().satisfies(tache -> {
                assertThat(tache.libelle()).contains("Rappeler l'usager");
                assertThat(tache.origine()).isEqualTo(OrigineTache.QUESTIONNAIRE);
                assertThat(tache.echeance()).isEqualTo(MAINTENANT.plus(Duration.ofHours(4)));
            });
        }

        @Test
        @DisplayName("une réponse rassurante n'ouvre rien")
        void laReponseRassuranteNOuvreRien() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerUnParcoursAdaptatif();

            reponse().executer(lUsager(), new RepondreAuQuestionnaire.Commande(USAGER,
                    "MPOC-ADAPTATIF", Map.of("ESSOUFFLEMENT", "HABITUEL")));

            // La relance n'a pas été posée, et rien n'est exigé d'elle : c'est tout l'objet du
            // parcours adaptatif.
            assertThat(taches.contenu).isEmpty();
        }

        @Test
        @DisplayName("le mode de collecte se déduit du rôle : qui a répondu change la lecture")
        void modeDeCollecteSelonLeRoleQuiRepond() {
            /*
             * « Pas essoufflé » rapporté par un proche ne se lit pas comme la même phrase dite par
             * la personne elle-même. Le mode n'est donc jamais reçu du client : il se déduit du
             * contexte, sans quoi n'importe quel appelant pourrait faire passer son propre
             * jugement pour une déclaration de l'usager.
             */
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerLeQuestionnaire();
            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            new PorteeConsentement(true, true, false)),
                    MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));
            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("rpa.1", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE,
                            new PorteeConsentement(true, true, false)),
                    MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));

            reponse().executer(lUsager(), new RepondreAuQuestionnaire.Commande(USAGER,
                    "MPOC-SYMPTOMES", Map.of("essoufflement", "NON")));
            reponse().executer(contexte("proche.1", CAPITALE, Role.ROLE_TS_PROCHE),
                    new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-SYMPTOMES",
                            Map.of("essoufflement", "NON")));
            reponse().executer(contexte("rpa.1", CAPITALE, Role.ROLE_TS_MILIEU_VIE),
                    new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-SYMPTOMES",
                            Map.of("essoufflement", "NON")));
            reponse().executer(contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT),
                    new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-SYMPTOMES",
                            Map.of("essoufflement", "NON")));

            assertThat(questionnaires.reponses)
                    .extracting(ca.vinaitsolution.telesoin.domain.questionnaire
                            .ReponseQuestionnaire::modeCollecte)
                    .containsExactly(ModeCollecte.SAISIE_USAGER, ModeCollecte.SAISIE_PROCHE,
                            ModeCollecte.SAISIE_MILIEU_VIE, ModeCollecte.SAISIE_INTERVENANT);
        }

        @Test
        @DisplayName("sans suivi ouvert, ou sans questionnaire en vigueur, rien n'est enregistré")
        void refusDeSoumission() {
            preparerLeQuestionnaire();

            assertThatThrownBy(() -> reponse().executer(lUsager(),
                    new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-SYMPTOMES",
                            Map.of("essoufflement", "NON"))))
                    .isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("Aucun suivi en cours");

            ouvrirUnEpisode(CAPITALE, "MPOC");
            assertThatThrownBy(() -> reponse().executer(lUsager(),
                    new RepondreAuQuestionnaire.Commande(USAGER, "INEXISTANT",
                            Map.of("essoufflement", "NON"))))
                    .isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("Questionnaire introuvable");
        }

        @Test
        @DisplayName("répondre au questionnaire de quelqu'un d'autre est refusé")
        void reponsePourAutrui() {
            // Saisir une réponse est un acte de saisie, non de consultation : un lecteur consenti
            // ne parle pas à la place de la personne.
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerLeQuestionnaire();

            assertThatThrownBy(() -> reponse().executer(
                    contexte("curieux", CAPITALE, Role.ROLE_TS_PILOTAGE),
                    new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-SYMPTOMES",
                            Map.of("essoufflement", "NON"))))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("deux réponses identiques n'empilent pas deux fois la même consigne")
        void pasDeDoublonDeTache() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerUnParcoursAdaptatif();
            RepondreAuQuestionnaire cas = reponse();

            cas.executer(lUsager(), new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-ADAPTATIF",
                    Map.of("ESSOUFFLEMENT", "BEAUCOUP_PLUS", "DEPUIS_QUAND", "trois jours")));
            cas.executer(lUsager(), new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-ADAPTATIF",
                    Map.of("ESSOUFFLEMENT", "BEAUCOUP_PLUS", "DEPUIS_QUAND", "trois jours")));

            // Deux soumissions distinctes produisent bien deux tâches — ce sont deux jours de
            // suivi différents. Ce qui doit être écarté, c'est la tâche en double pour une même
            // réponse ; c'est le dédoublonnage par fait déclencheur qui s'en charge.
            assertThat(taches.contenu).hasSize(2);
            assertThat(taches.contenu).extracting(tache -> tache.faitDeclencheur())
                    .doesNotHaveDuplicates();
        }

        @Test
        @DisplayName("présente les tâches du moment, les questionnaires et l'historique récent")
        void presenteLesTaches() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerLeQuestionnaire();
            attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.plus(Duration.ofHours(6)),
                    Duration.ofHours(2), 1)));
            mesures.enregistrer(Mesure.saisie(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("95"), MAINTENANT.minus(Duration.ofDays(1)),
                    MAINTENANT.minus(Duration.ofDays(1)), ModeCollecte.SAISIE_USAGER));

            ConsulterEspaceUsager.Espace espace = consultation().executer(lUsager(), USAGER);

            assertThat(espace.taches()).hasSize(1);
            assertThat(espace.taches().getFirst().enRetard()).isFalse();
            assertThat(espace.questionnaires()).hasSize(1);
            assertThat(espace.dernieresMesures()).hasSize(1);
            assertThat(espace.toutEstFait()).isFalse();
        }

        @Test
        @DisplayName("marque en retard une occurrence dont la fenêtre est close")
        void marqueLeRetard() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            MesureAttendue echue = MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.minus(Duration.ofHours(6)),
                    Duration.ofHours(2), 1));
            echue.echoir(MAINTENANT.minus(Duration.ofHours(3)));
            attendues.enregistrer(echue);

            ConsulterEspaceUsager.Espace espace = consultation().executer(lUsager(), USAGER);

            assertThat(espace.taches()).hasSize(1);
            assertThat(espace.taches().getFirst().enRetard()).isTrue();
        }

        @Test
        @DisplayName("annonce que tout est fait lorsqu'aucune échéance n'est en cours")
        void annonceQueToutEstFait() {
            ouvrirUnEpisode(CAPITALE, "MPOC");

            assertThat(consultation().executer(lUsager(), USAGER).toutEstFait()).isTrue();
        }

        @Test
        @DisplayName("refuse l'espace d'un autre usager")
        void refuseLEspaceDUnAutre() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            ContexteAutorisation autre = contexte(UUID.randomUUID().toString(), CAPITALE,
                    Role.ROLE_TS_USAGER);

            assertThatThrownBy(() -> consultation().executer(autre, USAGER))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("ouvre l'espace à un proche aidant consenti")
        void ouvreAuProcheConsenti() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.roy", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(5)), "inf.tremblay"));

            assertThatCode(() -> consultation()
                    .executer(contexte("proche.roy", CAPITALE, Role.ROLE_TS_PROCHE), USAGER))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("enregistre une saisie de l'usager avec le mode de collecte déduit de son rôle")
        void enregistreLaSaisie() {
            ouvrirUnEpisode(CAPITALE, "MPOC");

            saisie().executer(lUsager(), new SaisirMesureParUsager.Commande(USAGER,
                    Parametre.SATURATION_OXYGENE, new BigDecimal("95"), null));

            assertThat(mesures.contenu).hasSize(1);
            assertThat(mesures.contenu.getFirst().modeCollecte()).isEqualTo(ModeCollecte.SAISIE_USAGER);
            assertThat(mesures.contenu.getFirst().appareil()).isEmpty();
        }

        @Test
        @DisplayName("attribue le mode « saisie par un proche » lorsque c'est un proche qui saisit")
        void modeSelonLeRole() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.roy", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.soutienComplet()),
                    MAINTENANT.minus(Duration.ofDays(5)), "inf.tremblay"));

            saisie().executer(contexte("proche.roy", CAPITALE, Role.ROLE_TS_PROCHE),
                    new SaisirMesureParUsager.Commande(USAGER, Parametre.SATURATION_OXYGENE,
                            new BigDecimal("95"), null));

            assertThat(mesures.contenu.getFirst().modeCollecte()).isEqualTo(ModeCollecte.SAISIE_PROCHE);
        }

        @Test
        @DisplayName("refuse une saisie datée dans le futur")
        void refuseUneSaisieFuture() {
            ouvrirUnEpisode(CAPITALE, "MPOC");

            assertThatThrownBy(() -> saisie().executer(lUsager(),
                    new SaisirMesureParUsager.Commande(USAGER, Parametre.SATURATION_OXYGENE,
                            new BigDecimal("95"), MAINTENANT.plus(Duration.ofHours(1)))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("futur");
        }

        @Test
        @DisplayName("enregistre une réponse au questionnaire dans sa version en vigueur")
        void enregistreLaReponse() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerLeQuestionnaire();

            UUID identifiant = reponse().executer(lUsager(), new RepondreAuQuestionnaire.Commande(
                    USAGER, "MPOC-SYMPTOMES", Map.of("essoufflement", "oui")));

            assertThat(identifiant).isNotNull();
            assertThat(questionnaires.reponses).hasSize(1);
            assertThat(questionnaires.reponses.getFirst().numeroVersion()).isEqualTo(1);
            assertThat(questionnaires.reponses.getFirst().modeCollecte())
                    .isEqualTo(ModeCollecte.SAISIE_USAGER);
        }

        @Test
        @DisplayName("signale un questionnaire inconnu")
        void signaleUnQuestionnaireInconnu() {
            ouvrirUnEpisode(CAPITALE, "MPOC");

            assertThatThrownBy(() -> reponse().executer(lUsager(),
                    new RepondreAuQuestionnaire.Commande(USAGER, "INEXISTANT", Map.of())))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refuse une réponse incomplète, avec le nom de la question manquante")
        void refuseUneReponseIncomplete() {
            ouvrirUnEpisode(CAPITALE, "MPOC");
            preparerLeQuestionnaire();

            assertThatThrownBy(() -> reponse().executer(lUsager(),
                    new RepondreAuQuestionnaire.Commande(USAGER, "MPOC-SYMPTOMES", Map.of())))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("essoufflement");
        }

        @Test
        @DisplayName("signale l'absence de suivi ouvert")
        void signaleLAbsenceDeSuivi() {
            assertThatThrownBy(() -> consultation().executer(lUsager(), USAGER))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refuse la consultation lorsque le suivi appartient à un autre établissement")
        void refuseUnAutreEtablissement() {
            ouvrirUnEpisode(ABITIBI, "MPOC");

            assertThatThrownBy(() -> consultation().executer(lUsager(), USAGER))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    // ------------------------------------------------------------------ Suspension

    @Test
    @DisplayName("un suivi suspendu n'accepte plus de mesure")
    void unSuiviSuspenduNAcceptePlusDeMesure() {
        ouvrirUnEpisode(CAPITALE, "MPOC");
        EpisodeSuivi episode = episodes.contenu.getFirst();
        episode.suspendre("Hospitalisation", "inf.tremblay", MAINTENANT.minus(Duration.ofDays(1)));
        episodes.enregistrer(episode);

        EnregistrerMesureRecue casDUtilisation = new EnregistrerMesureRecue(mesures, attendues, alertes,
                episodes, protocoles, horloge, questionnaires);

        assertThatThrownBy(() -> casDUtilisation.executer(new EnregistrerMesureRecue.Commande(USAGER,
                Parametre.SATURATION_OXYGENE, new BigDecimal("95"), MAINTENANT, "OXY-1",
                ModeCollecte.AUTOMATIQUE)))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("suspendu");

        episode.reactiver("inf.tremblay", MAINTENANT);
        assertThat(episode.etat()).isEqualTo(EtatSuivi.ACTIF);
    }

    @Test
    @DisplayName("une mesure hors de toute occurrence attendue est enregistrée sans être rattachée")
    void uneMesureHorsOccurrence() {
        ouvrirUnEpisode(CAPITALE, "MPOC");
        protocoles.regles = List.of(new RegleAlerte.HorsSeuil("SPO2-BAS",
                Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE));

        EnregistrerMesureRecue.Resultat resultat = new EnregistrerMesureRecue(mesures, attendues, alertes,
                episodes, protocoles, horloge, questionnaires)
                .executer(new EnregistrerMesureRecue.Commande(USAGER, Parametre.SATURATION_OXYGENE,
                        new BigDecimal("88"), MAINTENANT, "OXY-1", ModeCollecte.AUTOMATIQUE));

        assertThat(resultat.occurrenceRapprochee()).isEmpty();
        assertThat(resultat.alertesGenerees()).hasSize(1);
    }
}
