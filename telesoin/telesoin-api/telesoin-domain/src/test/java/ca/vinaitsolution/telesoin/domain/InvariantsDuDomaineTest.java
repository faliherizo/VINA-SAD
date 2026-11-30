package ca.vinaitsolution.telesoin.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.MotifsDEssai;
import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.TransitionAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.protocole.Unite;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatPersisteEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.TransitionSuivi;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Gardes d'invariants du domaine.
 *
 * <p>Chaque assertion de refus vaut une garantie : l'état interdit ne peut pas exister en mémoire,
 * donc il ne peut pas non plus atteindre la base, l'API ou l'analyse d'évaluation. C'est le sens
 * concret de « rendre l'invalide inexprimable » — et c'est ce que ce fichier vérifie, plutôt que de
 * courir après un chiffre de couverture.
 */
@DisplayName("Invariants du domaine")
class InvariantsDuDomaineTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    @Nested
    @DisplayName("Identifiants et fenêtres")
    class IdentifiantsEtFenetres {

        @Test
        @DisplayName("un établissement est normalisé en majuscules et jamais vide")
        void etablissementNormalise() {
            assertThat(new IdentifiantEtablissement(" sq-cn ").code()).isEqualTo("SQ-CN");
            assertThat(CAPITALE.toString()).isEqualTo("SQ-CN");
            assertThat(IdentifiantEtablissement.abitibiTemiscamingue().code()).isEqualTo("SQ-AT");

            assertThatThrownBy(() -> new IdentifiantEtablissement("  "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new IdentifiantEtablissement(null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une équipe porte un identifiant non nul")
        void equipeNonNulle() {
            UUID valeur = UUID.randomUUID();
            assertThat(new IdentifiantEquipe(valeur).toString()).isEqualTo(valeur.toString());
            assertThatThrownBy(() -> new IdentifiantEquipe(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une fenêtre temporelle ne peut pas finir avant de commencer")
        void fenetreCoherente() {
            FenetreTemporelle fenetre = new FenetreTemporelle(MAINTENANT, MAINTENANT.plusSeconds(60));

            assertThat(fenetre.contient(MAINTENANT.plusSeconds(30))).isTrue();
            assertThat(fenetre.contient(MAINTENANT.minusSeconds(1))).isFalse();
            assertThat(fenetre.contient(null)).isFalse();

            assertThatThrownBy(() -> new FenetreTemporelle(MAINTENANT, MAINTENANT.minusSeconds(1)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreTemporelle(null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Contexte d'autorisation")
    class Contexte {

        private ContexteAutorisation intervenant() {
            return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT));
        }

        @Test
        @DisplayName("exige une identité et un établissement")
        void exigeLIdentite() {
            assertThatThrownBy(() -> new ContexteAutorisation("  ", CAPITALE, Set.of(), Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ContexteAutorisation("x", null, Set.of(), Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse quand le rôle attendu manque, accepte quand il est présent")
        void exigeUnDes() {
            assertThatCode(() -> intervenant().exigerUnDes(Role.ROLE_TS_INTERVENANT))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> intervenant().exigerUnDes(Role.ROLE_TS_PARC))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(intervenant().possede(Role.ROLE_TS_INTERVENANT)).isTrue();
            assertThat(intervenant().possedeUnDes(Role.ROLE_TS_PARC, Role.ROLE_TS_PILOTAGE)).isFalse();
        }

        @Test
        @DisplayName("une liste de rôles vide n'exige rien")
        void listeVide() {
            assertThat(intervenant().possedeUnDes()).isFalse();
        }

        @Test
        @DisplayName("refuse une donnée d'un autre établissement")
        void exigeLeMemeEtablissement() {
            assertThatCode(() -> intervenant().exigerMemeEtablissement(CAPITALE))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> intervenant()
                    .exigerMemeEtablissement(IdentifiantEtablissement.abitibiTemiscamingue()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("le contexte système porte un établissement mais aucun rôle")
        void contexteSysteme() {
            ContexteAutorisation systeme = ContexteAutorisation.systeme(CAPITALE);

            assertThat(systeme.etablissement()).isEqualTo(CAPITALE);
            assertThat(systeme.roles()).isEmpty();
            assertThatThrownBy(() -> systeme.exigerUnDes(Role.ROLE_TS_INTERVENANT))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'appartenance à une équipe est vérifiable")
        void appartenanceEquipe() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay", CAPITALE,
                    Set.of(equipe), Set.of(Role.ROLE_TS_INTERVENANT));

            assertThat(contexte.estMembreDe(equipe)).isTrue();
            assertThat(contexte.estMembreDe(new IdentifiantEquipe(UUID.randomUUID()))).isFalse();
        }
    }

    @Nested
    @DisplayName("Mesure")
    class MesureInvariants {

        @Test
        @DisplayName("refuse une unité incohérente avec le paramètre")
        void refuseUneUniteIncoherente() {
            assertThatThrownBy(() -> new Mesure(UUID.randomUUID(), USAGER, CAPITALE, Parametre.POIDS,
                    BigDecimal.ONE, Unite.POURCENTAGE, MAINTENANT, MAINTENANT, "A", ModeCollecte.AUTOMATIQUE,
                    null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("unité");
        }

        @Test
        @DisplayName("refuse une réception antérieure à la prise")
        void refuseUneReceptionAnterieure() {
            // Au-delà de la dérive tolérée : une seconde d'avance est une horloge d'appareil, une
            // heure d'avance est une date fausse. Refuser la première faisait taire des appareils
            // qui fonctionnent — le simulateur d'objets connectés l'a constaté.
            assertThatThrownBy(() -> Mesure.automatique(USAGER, CAPITALE, Parametre.POIDS,
                    BigDecimal.ONE, MAINTENANT, MAINTENANT.minus(Duration.ofHours(1)), "A"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("avant d'avoir été prise");

            assertThatCode(() -> Mesure.automatique(USAGER, CAPITALE, Parametre.POIDS,
                    BigDecimal.ONE, MAINTENANT, MAINTENANT.minusSeconds(2), "A"))
                    .as("deux secondes d'avance restent une dérive d'horloge")
                    .doesNotThrowAnyException();

            // Et le délai de transmission ne devient jamais négatif : il alimente une moyenne
            // d'évaluation, qu'une valeur négative fausserait sans qu'on s'en aperçoive.
            assertThat(Mesure.automatique(USAGER, CAPITALE, Parametre.POIDS, BigDecimal.ONE,
                    MAINTENANT, MAINTENANT.minusSeconds(2), "A").delaiDeTransmission())
                    .isEqualTo(Duration.ZERO);
        }

        @Test
        @DisplayName("refuse une mesure instrumentale sans appareil identifié")
        void refuseUneMesureInstrumentaleAnonyme() {
            assertThatThrownBy(() -> new Mesure(UUID.randomUUID(), USAGER, CAPITALE, Parametre.POIDS,
                    BigDecimal.ONE, Unite.KILOGRAMME, MAINTENANT, MAINTENANT, "  ",
                    ModeCollecte.AUTOMATIQUE, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("appareil");
        }

        @Test
        @DisplayName("refuse d'étiqueter une saisie humaine comme automatique")
        void refuseUneSaisieDeguisee() {
            assertThatThrownBy(() -> Mesure.saisie(USAGER, CAPITALE, Parametre.POIDS, BigDecimal.ONE,
                    MAINTENANT, MAINTENANT, ModeCollecte.AUTOMATIQUE))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("transmission automatique");
        }

        @Test
        @DisplayName("calcule le délai de transmission et repère le différé au-delà d'une heure")
        void calculeLeDelai() {
            Mesure immediate = Mesure.automatique(USAGER, CAPITALE, Parametre.POIDS, BigDecimal.ONE,
                    MAINTENANT, MAINTENANT.plus(Duration.ofMinutes(5)), "A");
            Mesure differee = Mesure.automatique(USAGER, CAPITALE, Parametre.POIDS, BigDecimal.ONE,
                    MAINTENANT, MAINTENANT.plus(Duration.ofDays(2)), "A");

            assertThat(immediate.delaiDeTransmission()).isEqualTo(Duration.ofMinutes(5));
            assertThat(immediate.estTransmiseEnDiffere()).isFalse();
            assertThat(differee.estTransmiseEnDiffere()).isTrue();
            assertThat(differee.appareil()).contains("A");
        }

        @Test
        @DisplayName("les modes de collecte distinguent l'instrumental de l'humain")
        void modesDeCollecte() {
            assertThat(ModeCollecte.AUTOMATIQUE.estInstrumentale()).isTrue();
            assertThat(ModeCollecte.CARNET.estInstrumentale()).isFalse();
            assertThat(ModeCollecte.RELAIS_TELEPHONIQUE.libelle()).contains("téléphonique");
        }

        @Test
        @DisplayName("une planification refuse une tolérance négative")
        void planificationCoherente() {
            assertThatThrownBy(() -> new PlanificationMesure(USAGER, CAPITALE, Parametre.POIDS,
                    MAINTENANT, Duration.ofHours(-1), 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanificationMesure(null, CAPITALE, Parametre.POIDS,
                    MAINTENANT, Duration.ZERO, 1))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Épisode de suivi")
    class Episode {

        private EpisodeSuivi episode() {
            return EpisodeSuivi.activer(new OuvertureEpisode(USAGER, CAPITALE, "MPOC", 1, null),
                    MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique");
        }

        @Test
        @DisplayName("naît actif et enregistre sa transition d'activation")
        void naitActif() {
            EpisodeSuivi episode = episode();

            assertThat(episode.etat()).isEqualTo(EtatSuivi.ACTIF);
            assertThat(episode.transitions()).hasSize(1);
            assertThat(episode.protocole()).contains(new ProtocoleDuSuivi("MPOC", 1));
            assertThat(episode.clotureA()).isEmpty();
            assertThat(episode.equipeResponsable()).isEmpty();
            assertThat(episode.dureeEffective(MAINTENANT)).isEqualTo(Duration.ofDays(10));
        }

        @Test
        @DisplayName("se suspend puis se réactive, sans clore l'épisode")
        void seSuspendEtSeReactive() {
            EpisodeSuivi episode = episode();

            episode.suspendre("Hospitalisation", "inf.tremblay", MAINTENANT.minus(Duration.ofDays(2)));
            assertThat(episode.etat()).isEqualTo(EtatSuivi.SUSPENDU);
            assertThat(episode.etat().estEnCours()).isFalse();

            episode.reactiver("inf.tremblay", MAINTENANT.minus(Duration.ofDays(1)));
            assertThat(episode.etat()).isEqualTo(EtatSuivi.ACTIF);
            assertThat(episode.transitions()).hasSize(3);
        }

        @Test
        @DisplayName("refuse une suspension hors de l'état actif et une réactivation hors suspension")
        void refuseLesTransitionsIncoherentes() {
            EpisodeSuivi episode = episode();

            assertThatThrownBy(() -> episode.reactiver("inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);

            episode.suspendre("Hospitalisation", "inf.tremblay", MAINTENANT);
            assertThatThrownBy(() -> episode.suspendre("Encore", "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se clôt avec un motif terminal codifié, et une seule fois")
        void seClotUneFois() {
            EpisodeSuivi episode = episode();
            episode.clore(EtatSuivi.RETRAIT_VOLONTAIRE, "Demande de l'usager", "inf.tremblay", MAINTENANT);

            assertThat(episode.etat()).isEqualTo(EtatSuivi.RETRAIT_VOLONTAIRE);
            assertThat(episode.estInterrompu()).isTrue();
            assertThat(episode.clotureA()).contains(MAINTENANT);
            assertThat(episode.dureeEffective(MAINTENANT.plus(Duration.ofDays(30))))
                    .isEqualTo(Duration.ofDays(10));

            assertThatThrownBy(() -> episode.clore(EtatSuivi.DECES, null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà clos");
        }

        @Test
        @DisplayName("refuse une clôture sur un motif non terminal")
        void refuseUnMotifNonTerminal() {
            assertThatThrownBy(() -> episode().clore(EtatSuivi.ACTIF, null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> episode().clore(null, null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se réattribue tant qu'il n'est pas clos")
        void seReattribue() {
            EpisodeSuivi episode = episode();
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

            episode.reattribuer(equipe, "chef.equipe", MAINTENANT);
            assertThat(episode.equipeResponsable()).contains(equipe);

            episode.clore(EtatSuivi.TERMINE_COMME_PREVU, null, "inf.tremblay", MAINTENANT);
            assertThatThrownBy(() -> episode.reattribuer(equipe, "chef.equipe", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se réattribue avec le motif d'un transfert de charge, à une équipe nommée (critère 5.12)")
        void seReattribueAvecUnMotif() {
            EpisodeSuivi episode = episode();
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

            episode.reattribuer(equipe, "  Départ à la retraite ", "coord.roy", MAINTENANT);
            assertThat(episode.equipeResponsable()).contains(equipe);
            assertThat(episode.transitions().getLast().note())
                    .isEqualTo("Réattribution à l'équipe " + equipe + " — Départ à la retraite");
            assertThat(episode.transitions().getLast().auteur()).isEqualTo("coord.roy");

            episode.reattribuer(equipe, "  ", "coord.roy", MAINTENANT);
            assertThat(episode.transitions().getLast().note()).isEqualTo("Réattribution à l'équipe " + equipe);
            assertThatThrownBy(() -> episode.reattribuer(null, "Départ", "coord.roy", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("à une équipe");
        }

        @Test
        @DisplayName("se reconstitue depuis la persistance sans rejouer son histoire")
        void seReconstitue() {
            List<TransitionSuivi> transitions = List.of(
                    new TransitionSuivi(EtatSuivi.ACTIF, MAINTENANT.minus(Duration.ofDays(5)),
                            "pilote.clinique", "Activation"),
                    new TransitionSuivi(EtatSuivi.DECES, MAINTENANT, "inf.tremblay", "Constaté"));

            EpisodeSuivi episode = EpisodeSuivi.reconstituer(UUID.randomUUID(),
                    new OuvertureEpisode(USAGER, CAPITALE, "MPOC", 1, null),
                    new EtatPersisteEpisode(EtatSuivi.DECES, MAINTENANT.minus(Duration.ofDays(5)),
                            MAINTENANT, transitions));

            assertThat(episode.etat()).isEqualTo(EtatSuivi.DECES);
            assertThat(episode.transitions()).hasSize(2);
            assertThat(episode.clotureA()).contains(MAINTENANT);
        }

        @Test
        @DisplayName("refuse un protocole sans code ou sans version, et une ouverture sans usager")
        void refuseUneOuvertureIncomplete() {
            assertThatThrownBy(() -> new OuvertureEpisode(USAGER, CAPITALE, "  ", 1, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Un protocole de suivi porte son code.");
            assertThatThrownBy(() -> new OuvertureEpisode(USAGER, CAPITALE, null, 1, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Un protocole de suivi porte son code.");
            assertThatThrownBy(() -> new OuvertureEpisode(USAGER, CAPITALE, "MPOC", 0, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("La version du protocole rattaché à l'épisode est obligatoire.");
            assertThatThrownBy(() -> OuvertureEpisode.priseEnCharge(USAGER, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OuvertureEpisode(null, CAPITALE, "MPOC", 1, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("ADR-0166 : une prise en charge s'ouvre sans protocole, avec son équipe responsable")
        void priseEnChargeSansProtocole() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            EpisodeSuivi episode = EpisodeSuivi.activer(OuvertureEpisode.priseEnCharge(USAGER, CAPITALE, equipe),
                    MAINTENANT, "pilote.clinique");

            assertThat(episode.protocole()).isEmpty();
            assertThat(episode.ouverture().protocole()).isNull();
            assertThat(episode.equipeResponsable()).contains(equipe);
            assertThat(episode.etat()).isEqualTo(EtatSuivi.ACTIF);
        }

        @Test
        @DisplayName("les onze états de la section 17.4 se répartissent en cours, terminaux et interruptions")
        void lesEtatsSeQualifient() {
            assertThat(EtatSuivi.ACTIF.estEnCours()).isTrue();
            assertThat(EtatSuivi.SUSPENDU.estTerminal()).isFalse();
            assertThat(EtatSuivi.TERMINE_COMME_PREVU.estInterruption()).isFalse();
            assertThat(EtatSuivi.DECES.estInterruption()).isTrue();
            assertThat(EtatSuivi.PROBLEME_CONNECTIVITE.libelle()).isEqualTo("Problème de connectivité");

            long interruptions = java.util.Arrays.stream(EtatSuivi.values())
                    .filter(EtatSuivi::estInterruption).count();
            assertThat(interruptions).isEqualTo(9);
        }

        @Test
        @DisplayName("une transition exige un auteur")
        void transitionAvecAuteur() {
            assertThatThrownBy(() -> new TransitionSuivi(EtatSuivi.ACTIF, MAINTENANT, "  ", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new TransitionSuivi(EtatSuivi.ACTIF, MAINTENANT, "x", "  ").noteEventuelle())
                    .isEmpty();
            assertThat(new TransitionSuivi(EtatSuivi.ACTIF, MAINTENANT, "x", "note").noteEventuelle())
                    .contains("note");
        }
    }

    @Nested
    @DisplayName("Paramétrage")
    class Parametrage {

        @Test
        @DisplayName("un seuil sans borne n'a pas de sens")
        void seuilSansBorne() {
            assertThatThrownBy(() -> new Seuil(null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Seuil.entre(90, 80)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un seuil détecte le dépassement de chaque borne et se décrit lisiblement")
        void seuilDepasse() {
            assertThat(Seuil.auMoins(92).estDepasse(new BigDecimal("88"))).isTrue();
            assertThat(Seuil.auPlus(150).estDepasse(new BigDecimal("160"))).isTrue();
            assertThat(Seuil.entre(60, 82).estDepasse(new BigDecimal("70"))).isFalse();
            assertThat(Seuil.entre(60, 82).estDepasse(null)).isFalse();
            assertThat(Seuil.auPlus(150).description()).isEqualTo("≤ 150");
            assertThat(Seuil.entre(60, 82).description()).isEqualTo("60 – 82");
        }

        @Test
        @DisplayName("un jeu de seuils se décline en versions successives sans altérer la précédente")
        void versionsSuccessives() {
            JeuDeSeuils version1 = JeuDeSeuils.initial(USAGER, MAINTENANT.minus(Duration.ofDays(10)),
                    "pilote", Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)));

            JeuDeSeuils version2 = version1.avecSeuil(Parametre.SATURATION_OXYGENE, Seuil.auMoins(86),
                    MAINTENANT, "pilote", "Usager MPOC");

            assertThat(version1.numeroVersion()).isEqualTo(1);
            assertThat(version1.pour(Parametre.SATURATION_OXYGENE)).contains(Seuil.auMoins(92));
            assertThat(version2.numeroVersion()).isEqualTo(2);
            assertThat(version2.pour(Parametre.SATURATION_OXYGENE)).contains(Seuil.auMoins(86));
            assertThat(version2.pour(Parametre.POIDS)).isEmpty();
        }

        @Test
        @DisplayName("un jeu de seuils exige un usager, une version et un auteur")
        void jeuDeSeuilsComplet() {
            assertThatThrownBy(() -> new JeuDeSeuils(null, 1, MAINTENANT, "x", null, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JeuDeSeuils(USAGER, 0, MAINTENANT, "x", null, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JeuDeSeuils(USAGER, 1, null, "x", null, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JeuDeSeuils(USAGER, 1, MAINTENANT, " ", null, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les règles déclaratives refusent une configuration incohérente")
        void reglesCoherentes() {
            assertThatThrownBy(() -> new RegleAlerte.HorsSeuil("  ", Parametre.POIDS, NiveauAlerte.URGENTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.HorsSeuil("C", null, NiveauAlerte.URGENTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.HorsSeuil("C", Parametre.POIDS, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.VariationSurFenetre("C", Parametre.POIDS,
                    NiveauAlerte.URGENTE, BigDecimal.ZERO, Duration.ofDays(3)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.VariationSurFenetre("C", Parametre.POIDS,
                    NiveauAlerte.URGENTE, BigDecimal.ONE, Duration.ZERO))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.AbsenceDeMesure("C", Parametre.POIDS,
                    NiveauAlerte.URGENTE, 0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.Conjonction("C", Parametre.POIDS,
                    NiveauAlerte.URGENTE, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("chaque règle se décrit dans le langage de l'intervenant")
        void reglesLisibles() {
            assertThat(new RegleAlerte.HorsSeuil("C", Parametre.POIDS, NiveauAlerte.URGENTE)
                    .description()).contains("Poids");
            assertThat(new RegleAlerte.VariationSurFenetre("C", Parametre.POIDS, NiveauAlerte.URGENTE,
                    new BigDecimal("2"), Duration.ofDays(3)).description()).contains("3 jour");
            assertThat(new RegleAlerte.AbsenceDeMesure("C", Parametre.POIDS, NiveauAlerte.URGENTE, 3)
                    .description()).contains("3 mesure");
            assertThat(new RegleAlerte.Conjonction("C", Parametre.POIDS, NiveauAlerte.CRITIQUE,
                    List.of(new RegleAlerte.HorsSeuil("A", Parametre.POIDS, NiveauAlerte.URGENTE),
                            new RegleAlerte.AbsenceDeMesure("B", Parametre.POIDS, NiveauAlerte.URGENTE, 2)))
                    .description()).contains(" ET ");
        }

        @Test
        @DisplayName("les paramètres portent leur code LOINC et leur unité canonique")
        void parametresCodifies() {
            assertThat(Parametre.SATURATION_OXYGENE.codeLoinc()).isEqualTo("59408-5");
            assertThat(Parametre.POIDS.uniteCanonique()).isEqualTo(Unite.KILOGRAMME);
            assertThat(Parametre.TENSION_SYSTOLIQUE.libelle()).contains("systolique");
            assertThat(Unite.MILLIMETRE_MERCURE.symbole()).isEqualTo("mmHg");
            assertThat(Unite.SANS_UNITE.symbole()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Alerte — états et dispositions")
    class AlerteEtats {

        @Test
        @DisplayName("la machine à états n'autorise que les transitions prévues")
        void transitionsPrevues() {
            assertThat(EtatAlerte.GENEREE.peutAllerVers(EtatAlerte.FERMEE)).isTrue();
            assertThat(EtatAlerte.CONSULTEE.peutAllerVers(EtatAlerte.GENEREE)).isFalse();
            assertThat(EtatAlerte.PRISE_EN_CHARGE.peutAllerVers(EtatAlerte.CONSULTEE)).isFalse();
            assertThat(EtatAlerte.ESCALADEE.peutAllerVers(EtatAlerte.PRISE_EN_CHARGE)).isTrue();
            assertThat(EtatAlerte.FERMEE.peutAllerVers(EtatAlerte.GENEREE)).isFalse();
            assertThat(EtatAlerte.FERMEE.estTerminal()).isTrue();
        }

        @Test
        @DisplayName("les niveaux s'ordonnent et portent un délai de prise en charge")
        void niveauxOrdonnes() {
            assertThat(NiveauAlerte.CRITIQUE.estPlusPrioritaireQue(NiveauAlerte.URGENTE)).isTrue();
            assertThat(NiveauAlerte.INFORMATION.estPlusPrioritaireQue(NiveauAlerte.VIGILANCE)).isFalse();
            assertThat(NiveauAlerte.CRITIQUE.delaiPriseEnChargeMinutes()).isEqualTo(60);
            assertThat(NiveauAlerte.INFORMATION.priorite()).isEqualTo(1);
        }

        @Test
        @DisplayName("le faux positif est une disposition à part entière")
        void fauxPositif() {
            assertThat(MotifsDEssai.FAUX_POSITIF.attributVrai(Alerte.EST_UN_FAUX_POSITIF)).isTrue();
            assertThat(MotifsDEssai.INTERVENTION_A_DOMICILE.attributVrai(Alerte.EST_UN_FAUX_POSITIF)).isFalse();
        }

        @Test
        @DisplayName("une transition d'alerte exige un état, un horodatage et un auteur")
        void transitionComplete() {
            assertThatThrownBy(() -> new TransitionAlerte(null, MAINTENANT, "x", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TransitionAlerte(EtatAlerte.GENEREE, MAINTENANT, "", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new TransitionAlerte(EtatAlerte.GENEREE, MAINTENANT, "x", "note")
                    .noteEventuelle()).contains("note");
        }

        @Test
        @DisplayName("les statuts d'occurrence se qualifient pour le calcul du taux de transmission")
        void statutsQualifies() {
            assertThat(StatutMesureAttendue.SATISFAITE.estResolue()).isTrue();
            assertThat(StatutMesureAttendue.PLANIFIEE.compteCommeTransmise()).isFalse();
            assertThat(StatutMesureAttendue.ANNULEE.estResolue()).isTrue();
            assertThat(StatutMesureAttendue.ANNULEE.compteCommeTransmise()).isFalse();
            assertThat(StatutMesureAttendue.NON_PRISE.libelle()).isEqualTo("Non prise");
        }
    }
}
