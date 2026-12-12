package ca.vinaitsolution.telesoin.application.protocole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Rédaction, publication et calibrage d'un protocole.
 *
 * <p>Le banc d'essai existe pour une raison précise : la fatigue d'alerte est le premier facteur
 * d'échec d'un projet de télésurveillance. Un seuil trop sensible ne se voit pas à la lecture — il
 * se voit quand une intervenante qui attendait cinq alertes par jour en reçoit quarante, c'est-à-dire
 * trop tard, sur de vrais usagers.
 *
 * <p>Il ne suffit donc pas de rendre un chiffre : une simulation sur un historique trop maigre donne
 * une fausse assurance, et c'est exactement le moment où un pilote publie un seuil trop sensible.
 * L'avertissement fait partie du résultat.
 */
@DisplayName("Rédaction et calibrage d'un protocole")
class RedactionEtSimulationTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.RedactionProtocoles redaction;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Mesures mesures;
    private DepotsEnMemoire.Protocoles protocoles;
    private RedigerProtocole rediger;
    private PublierProtocole publier;
    private SimulerProtocole simuler;

    @BeforeEach
    void preparer() {
        redaction = new DepotsEnMemoire.RedactionProtocoles();
        episodes = new DepotsEnMemoire.Episodes();
        mesures = new DepotsEnMemoire.Mesures();
        protocoles = new DepotsEnMemoire.Protocoles();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        rediger = new RedigerProtocole(redaction, horloge);
        publier = new PublierProtocole(redaction, horloge);
        simuler = new SimulerProtocole(redaction, episodes, mesures, protocoles, horloge);
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("pilote.clinique", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation pilote() {
        return contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);
    }

    private static ParametreSuivi suiviSaturation() {
        return new ParametreSuivi(Parametre.SATURATION_OXYGENE, Duration.ofHours(24),
                Duration.ofHours(4), Seuil.auMoins(92));
    }

    private static RegleAlerte regleSaturation() {
        return new RegleAlerte.HorsSeuil("SPO2-BAS", Parametre.SATURATION_OXYGENE,
                NiveauAlerte.URGENTE);
    }

    private void creerEtRediger() {
        rediger.creer(pilote(), new RedigerProtocole.CommandeCreation("MPOC-STD", "Suivi MPOC"));
        rediger.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction("MPOC-STD",
                "Suivi MPOC standard", List.of(suiviSaturation()), List.of(regleSaturation()),
                null));
    }

    private void inscrireUnUsagerAvecMesures(int combien, String valeur) {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(20)), "pilote.clinique"));
        protocoles.enregistrerSeuils(JeuDeSeuils.initial(USAGER,
                MAINTENANT.minus(Duration.ofDays(20)), "pilote.clinique",
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));
        for (int rang = 0; rang < combien; rang++) {
            Instant quand = MAINTENANT.minus(Duration.ofDays(rang + 1L));
            mesures.enregistrer(Mesure.saisie(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal(valeur), quand, quand, ModeCollecte.SAISIE_USAGER));
        }
    }

    @Nested
    @DisplayName("Rédaction")
    class Redaction {

        @Test
        @DisplayName("un protocole se crée, se rédige et se relit")
        void redigerUnBrouillon() {
            creerEtRediger();

            BrouillonProtocole brouillon = rediger.consulter(pilote(), "MPOC-STD");
            assertThat(brouillon.libelle()).isEqualTo("Suivi MPOC standard");
            assertThat(brouillon.parametres()).extracting(ParametreSuivi::parametre)
                    .containsExactly(Parametre.SATURATION_OXYGENE);
            assertThat(brouillon.regles()).extracting(RegleAlerte::code)
                    .containsExactly("SPO2-BAS");
        }

        @Test
        @DisplayName("les questionnaires sont rattachés avant que les règles ne soient validées")
        void ordreDeRattachement() {
            /*
             * Le formulaire envoie tout d'un seul tenant. Valider les règles avant d'avoir rattaché
             * les questionnaires refuserait une rédaction pourtant complète, et le pilote
             * chercherait longtemps ce qu'il a mal fait.
             */
            rediger.creer(pilote(), new RedigerProtocole.CommandeCreation("MPOC-STD", "Suivi"));
            RegleAlerte surReponse = new RegleAlerte.ReponseAuQuestionnaire("EXACERBATION",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE, "MPOC-J", "ESSOUFFLEMENT",
                    Set.of("BEAUCOUP_PLUS"), Duration.ofHours(24), false);

            rediger.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction("MPOC-STD",
                    "Suivi MPOC", List.of(suiviSaturation()), List.of(surReponse),
                    List.of("MPOC-J")));

            assertThat(rediger.consulter(pilote(), "MPOC-STD").questionnaires())
                    .containsExactly("MPOC-J");
        }

        @Test
        @DisplayName("deux brouillons ne partagent pas leur code")
        void codeUnique() {
            rediger.creer(pilote(), new RedigerProtocole.CommandeCreation("MPOC-STD", "Suivi"));

            assertThatThrownBy(() -> rediger.creer(pilote(),
                    new RedigerProtocole.CommandeCreation("MPOC-STD", "Autre")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("porte déjà");
        }

        @Test
        @DisplayName("un brouillon inconnu, ou d'un autre établissement, est introuvable")
        void brouillonIntrouvable() {
            creerEtRediger();

            assertThatThrownBy(() -> rediger.consulter(pilote(), "INEXISTANT"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> rediger.consulter(
                    contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), "MPOC-STD"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("la liste ne rend que les brouillons de son établissement")
        void lister() {
            creerEtRediger();
            rediger.creer(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE),
                    new RedigerProtocole.CommandeCreation("IC-STD", "Abitibi"));

            assertThat(rediger.lister(pilote(), Pagination.premiere()).elements())
                    .extracting(BrouillonProtocole::code).containsExactly("MPOC-STD");
        }
    }

    @Nested
    @DisplayName("Publication")
    class Publication {

        @Test
        @DisplayName("les versions se numérotent et s'accumulent, jamais ne s'écrasent")
        void versionsSuccessives() {
            /*
             * Une mesure retransmise après trois jours de coupure doit être évaluée avec les seuils
             * de son époque. Écraser la version précédente rendrait ce rattrapage impossible, et
             * l'alerte partirait — ou non — selon un paramétrage postérieur au fait.
             */
            creerEtRediger();

            assertThat(publier.executer(pilote(), "MPOC-STD")).isEqualTo(1);
            assertThat(publier.executer(pilote(), "MPOC-STD")).isEqualTo(2);

            List<VersionPubliee> versions = publier.versions(pilote(), "MPOC-STD");
            assertThat(versions).hasSize(2);
            assertThat(versions).extracting(VersionPubliee::publieePar)
                    .containsOnly("pilote.clinique");
        }

        @Test
        @DisplayName("un protocole sans paramètre n'est pas publiable")
        void protocoleSansParametre() {
            // Publié, il n'attendrait aucune mesure : l'usager serait inscrit à un suivi qui ne lui
            // demande jamais rien.
            rediger.creer(pilote(), new RedigerProtocole.CommandeCreation("VIDE", "Sans mesure"));

            assertThatThrownBy(() -> publier.executer(pilote(), "VIDE"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("publier un protocole inconnu, ou d'ailleurs, est introuvable")
        void publicationIntrouvable() {
            creerEtRediger();

            assertThatThrownBy(() -> publier.executer(pilote(), "INEXISTANT"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> publier.executer(
                    contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), "MPOC-STD"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Banc d'essai")
    class BancDEssai {

        @Test
        @DisplayName("il compte ce que produirait une publication, sans rien écrire")
        void simuler() {
            creerEtRediger();
            inscrireUnUsagerAvecMesures(35, "85");

            SimulerProtocole.Apercu apercu = simuler.executer(pilote(), "MPOC-STD", null);

            assertThat(apercu.codeProtocole()).isEqualTo("MPOC-STD");
            assertThat(apercu.joursSimules()).isEqualTo(30);
            assertThat(apercu.usagersExamines()).isEqualTo(1);
            assertThat(apercu.usagersConcernes()).isEqualTo(1);
            assertThat(apercu.declenchements()).isPositive();
            /*
             * Le nombre de déclenchements par niveau et par règle est le chiffre sur lequel le
             * pilote décide de resserrer ou de relâcher un seuil. Rendre les niveaux sans leur
             * compte — ou avec un compte nul — laisserait croire qu'une règle ne déclenche jamais,
             * et ferait publier un paramétrage qu'on croit prudent alors qu'il crie tous les jours.
             */
            assertThat(apercu.parNiveau()).singleElement().satisfies(ligne -> {
                assertThat(ligne.niveau()).isEqualTo(NiveauAlerte.URGENTE);
                assertThat(ligne.declenchements()).isEqualTo(apercu.declenchements());
            });
            assertThat(apercu.parRegle()).singleElement().satisfies(ligne -> {
                assertThat(ligne.codeRegle()).isEqualTo("SPO2-BAS");
                assertThat(ligne.declenchements()).isEqualTo(apercu.declenchements());
            });
            assertThat(apercu.echantillon()).isNotEmpty();
            assertThat(apercu.avertissement()).isNull();
        }

        @Test
        @DisplayName("l'administration calibre sur les décomptes, sans aucune valeur mesurée (US-635)")
        void administrationSansEchantillon() {
            creerEtRediger();
            inscrireUnUsagerAvecMesures(35, "85");

            SimulerProtocole.Apercu apercu = simuler.executer(
                    contexte(CAPITALE, Role.ROLE_TS_ADMINISTRATION), "MPOC-STD", null);
            SimulerProtocole.Apercu resolu = simuler.executer(contexte(CAPITALE, Role.ROLE_TS_PROCHE)
                    .avecPermissions(java.util.Set.of("telesurveillance.protocoles.configurer")), "MPOC-STD", null);

            assertThat(apercu.declenchements()).isPositive();
            assertThat(apercu.usagersConcernes()).isEqualTo(1);
            assertThat(apercu.echantillon()).isEmpty();
            assertThat(resolu.echantillon()).isEmpty();
        }

        @Test
        @DisplayName("les niveaux et les règles se lisent du plus déclenchant au moins")
        void classementParVolume() {
            /*
             * Deux règles à des niveaux différents, et un ordre qui compte : le pilote lit cette
             * liste pour savoir laquelle resserrer. La rendre dans l'ordre du catalogue plutôt que
             * du volume ferait travailler sur la règle qui crie le moins, pendant que l'autre
             * continue d'inonder la file.
             */
            rediger.creer(pilote(), new RedigerProtocole.CommandeCreation("MPOC-STD", "Suivi MPOC"));
            rediger.enregistrer(pilote(), new RedigerProtocole.CommandeRedaction("MPOC-STD",
                    "Suivi MPOC standard", List.of(suiviSaturation()),
                    List.of(regleSaturation(),
                            new RegleAlerte.VariationSurFenetre("SPO2-CHUTE",
                                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE,
                                    new BigDecimal("50"), Duration.ofDays(2))),
                    null));
            inscrireUnUsagerAvecMesures(35, "85");

            SimulerProtocole.Apercu apercu = simuler.executer(pilote(), "MPOC-STD", null);

            assertThat(apercu.parNiveau())
                    .extracting(SimulerProtocole.LigneNiveau::declenchements)
                    .isSortedAccordingTo(java.util.Comparator.reverseOrder());
            assertThat(apercu.parRegle())
                    .extracting(SimulerProtocole.LigneRegle::declenchements)
                    .isSortedAccordingTo(java.util.Comparator.reverseOrder());
            assertThat(apercu.parRegle().getFirst().codeRegle())
                    .as("la règle qui déclenche le plus vient en tête")
                    .isEqualTo("SPO2-BAS");
        }

        @Test
        @DisplayName("sans usager suivi, la simulation le dit plutôt que de rendre zéro")
        void aucunUsager() {
            /*
             * « Zéro déclenchement » se lit comme « le paramétrage est prudent ». C'est le
             * contresens le plus coûteux qu'un banc d'essai puisse produire.
             */
            creerEtRediger();

            SimulerProtocole.Apercu apercu = simuler.executer(pilote(), "MPOC-STD", null);

            assertThat(apercu.usagersExamines()).isZero();
            assertThat(apercu.avertissement()).contains("ne dit rien");
        }

        @Test
        @DisplayName("un historique trop maigre est signalé comme indicatif")
        void historiqueMaigre() {
            creerEtRediger();
            inscrireUnUsagerAvecMesures(5, "85");

            SimulerProtocole.Apercu apercu = simuler.executer(pilote(), "MPOC-STD", null);

            assertThat(apercu.avertissement()).contains("trop maigre").contains("5 mesures");
        }

        @Test
        @DisplayName("la fenêtre demandée l'emporte sur celle par défaut")
        void fenetreDemandee() {
            creerEtRediger();
            inscrireUnUsagerAvecMesures(35, "97");

            SimulerProtocole.Apercu apercu =
                    simuler.executer(pilote(), "MPOC-STD", Duration.ofDays(7));

            assertThat(apercu.joursSimules()).isEqualTo(7);
            assertThat(apercu.mesuresExaminees())
                    .as("seules les mesures de la fenêtre sont examinées")
                    .isLessThan(35);
        }

        @Test
        @DisplayName("un usager sans seuil applicable est écarté de la simulation")
        void usagerSansSeuil() {
            // Sans seuil, aucune règle ne peut être évaluée pour lui : le compter parmi les
            // usagers examinés gonflerait le dénominateur et minimiserait le taux d'alerte.
            creerEtRediger();
            episodes.enregistrer(EpisodeSuivi.activer(
                    new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, null),
                    MAINTENANT.minus(Duration.ofDays(20)), "pilote.clinique"));

            assertThat(simuler.executer(pilote(), "MPOC-STD", null).usagersExamines()).isZero();
        }

        @Test
        @DisplayName("un protocole inconnu, ou d'un autre établissement, est introuvable")
        void protocoleIntrouvable() {
            creerEtRediger();

            assertThatThrownBy(() -> simuler.executer(pilote(), "INEXISTANT", null))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> simuler.executer(
                    contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), "MPOC-STD", null))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Habilitations")
    class Habilitations {

        @Test
        @DisplayName("seul le pilotage rédige, publie et simule")
        void ecriture() {
            ContexteAutorisation intervenante = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> rediger.creer(intervenante,
                    new RedigerProtocole.CommandeCreation("X", "Y")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.enregistrer(intervenante,
                    new RedigerProtocole.CommandeRedaction("X", "Y", List.of(), List.of(), null)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> publier.executer(intervenante, "X"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> simuler.executer(intervenante, "X", null))
                    .as("le banc d'essai lit la cohorte entière : c'est une lecture de pilotage")
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'intervenante lit le protocole qui s'applique à ses usagers")
        void lecture() {
            creerEtRediger();
            publier.executer(pilote(), "MPOC-STD");
            ContexteAutorisation intervenante = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThat(rediger.consulter(intervenante, "MPOC-STD")).isNotNull();
            assertThat(rediger.lister(intervenante, Pagination.premiere()).elements()).hasSize(1);
            assertThat(publier.versions(intervenante, "MPOC-STD")).hasSize(1);
        }

        @Test
        @DisplayName("la liste des brouillons refuse un compte sans rôle")
        void listeRefusee() {
            creerEtRediger();

            assertThatThrownBy(() -> rediger.lister(contexte(CAPITALE), Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sans aucun rôle, rien n'est lisible")
        void sansRole() {
            creerEtRediger();
            ContexteAutorisation sansDroit = contexte(CAPITALE);

            assertThatThrownBy(() -> rediger.consulter(sansDroit, "MPOC-STD"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> publier.versions(sansDroit, "MPOC-STD"))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
