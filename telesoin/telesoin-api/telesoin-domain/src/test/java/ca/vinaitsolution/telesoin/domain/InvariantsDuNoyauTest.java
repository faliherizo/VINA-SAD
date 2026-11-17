package ca.vinaitsolution.telesoin.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.evaluation.JeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.evaluation.PeriodeExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.parc.Appareil;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.protocole.Unite;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes des objets de valeur du noyau.
 *
 * <p>Chacune de ces règles refuse quelque chose. Une règle dont on n'a jamais éprouvé le refus n'est
 * pas une règle : c'est un commentaire qui compile. Ces tests exercent donc systématiquement le
 * chemin d'échec, et non seulement le chemin nominal.
 */
@DisplayName("Invariantes du noyau")
class InvariantsDuNoyauTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");

    @Nested
    @DisplayName("Mesure")
    class Mesures {

        private Mesure mesure(Unite unite, Instant priseA, Instant recueA, ModeCollecte mode,
                              String appareil) {
            return new Mesure(UUID.randomUUID(), USAGER, SQ_CN, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("95"), unite, priseA, recueA, appareil, mode, null);
        }

        @Test
        @DisplayName("refuse une unité incohérente avec son paramètre")
        void uniteCoherente() {
            assertThatThrownBy(() -> mesure(Unite.KILOGRAMME, MAINTENANT, MAINTENANT,
                    ModeCollecte.SAISIE_USAGER, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une réception antérieure à la prise")
        void chronologie() {
            // Au-delà de la dérive d'horloge tolérée : quelques secondes d'avance sont normales
            // entre un appareil et le serveur, une heure ne l'est pas.
            assertThatThrownBy(() -> mesure(Parametre.SATURATION_OXYGENE.uniteCanonique(),
                    MAINTENANT, MAINTENANT.minus(Duration.ofHours(1)),
                    ModeCollecte.SAISIE_USAGER, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("reçue avant d'avoir été prise");
        }

        @Test
        @DisplayName("exige un numéro de série pour une collecte instrumentale")
        void appareilIdentifie() {
            assertThatThrownBy(() -> mesure(Parametre.SATURATION_OXYGENE.uniteCanonique(),
                    MAINTENANT, MAINTENANT, ModeCollecte.AUTOMATIQUE, "  "))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThat(mesure(Parametre.SATURATION_OXYGENE.uniteCanonique(), MAINTENANT, MAINTENANT,
                    ModeCollecte.AUTOMATIQUE, "OXY-1").numeroSerieAppareil()).isEqualTo("OXY-1");
        }

        @Test
        @DisplayName("refuse les champs d'identité et d'horodatage manquants")
        void champsObligatoires() {
            Unite unite = Parametre.SATURATION_OXYGENE.uniteCanonique();

            assertThatThrownBy(() -> new Mesure(UUID.randomUUID(), null, SQ_CN,
                    Parametre.SATURATION_OXYGENE, BigDecimal.ONE, unite, MAINTENANT, MAINTENANT,
                    null, ModeCollecte.SAISIE_USAGER, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Mesure(UUID.randomUUID(), USAGER, SQ_CN, null,
                    BigDecimal.ONE, unite, MAINTENANT, MAINTENANT, null, ModeCollecte.SAISIE_USAGER,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> mesure(unite, null, MAINTENANT, ModeCollecte.SAISIE_USAGER,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> mesure(unite, MAINTENANT, MAINTENANT, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("mode de collecte");
        }
    }

    @Nested
    @DisplayName("Paramètre suivi")
    class ParametresSuivis {

        @Test
        @DisplayName("refuse une tolérance qui ferait se chevaucher deux échéances")
        void toleranceBornee() {
            assertThatThrownBy(() -> new ParametreSuivi(Parametre.POIDS, Duration.ofHours(24),
                    Duration.ofHours(13), null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("se chevaucheraient");

            assertThat(new ParametreSuivi(Parametre.POIDS, Duration.ofHours(24),
                    Duration.ofHours(12), null).tolerance()).isEqualTo(Duration.ofHours(12));
        }

        @Test
        @DisplayName("refuse une fréquence nulle, négative ou absente")
        void frequencePositive() {
            assertThatThrownBy(() -> new ParametreSuivi(Parametre.POIDS, Duration.ZERO,
                    Duration.ZERO, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ParametreSuivi(Parametre.POIDS, Duration.ofHours(-2),
                    Duration.ZERO, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ParametreSuivi(Parametre.POIDS, null, Duration.ZERO, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une tolérance négative ou absente, et un paramètre manquant")
        void toleranceEtParametre() {
            assertThatThrownBy(() -> new ParametreSuivi(Parametre.POIDS, Duration.ofHours(24),
                    Duration.ofHours(-1), null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ParametreSuivi(Parametre.POIDS, Duration.ofHours(24),
                    null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ParametreSuivi(null, Duration.ofHours(24), Duration.ZERO,
                    null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("expose son seuil de référence lorsqu'il existe")
        void seuilFacultatif() {
            ParametreSuivi sansSeuil =
                    new ParametreSuivi(Parametre.POIDS, Duration.ofHours(24), Duration.ZERO, null);
            assertThat(sansSeuil.seuilEventuel()).isEmpty();

            Seuil seuil = new Seuil(new BigDecimal("50"), new BigDecimal("120"));
            assertThat(new ParametreSuivi(Parametre.POIDS, Duration.ofHours(24), Duration.ZERO,
                    seuil).seuilEventuel()).contains(seuil);
        }
    }

    @Nested
    @DisplayName("Pagination")
    class Paginations {

        @Test
        @DisplayName("plafonne la taille de page pour qu'une adresse trafiquée ne vide pas la base")
        void plafond() {
            assertThatThrownBy(() -> new Pagination(0, Pagination.TAILLE_MAXIMALE + 1))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("200");
        }

        @Test
        @DisplayName("refuse un numéro négatif et une taille nulle")
        void bornesBasses() {
            assertThatThrownBy(() -> new Pagination(-1, 25)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Pagination(0, 0)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("tolère des valeurs absentes venues du transport")
        void valeursAbsentes() {
            assertThat(Pagination.de(null, null)).isEqualTo(Pagination.premiere());
            assertThat(Pagination.de(2, 50).decalage()).isEqualTo(100);
        }
    }

    @Nested
    @DisplayName("Journal d'utilisation")
    class Journal {

        @Test
        @DisplayName("ne compte comme activité clinique qu'un acte clinique ayant abouti")
        void activiteClinique() {
            EntreeJournal reussi = EntreeJournal.de(SQ_CN, "inf.tremblay",
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), ActeJournalise.FERMER_ALERTE, USAGER,
                    MAINTENANT, 12, true);
            EntreeJournal echoue = EntreeJournal.de(SQ_CN, "inf.tremblay",
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), ActeJournalise.FERMER_ALERTE, USAGER,
                    MAINTENANT, 12, false);
            EntreeJournal consultation = EntreeJournal.de(SQ_CN, "inf.tremblay",
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), ActeJournalise.CONSULTER_FILE_ALERTES,
                    null, MAINTENANT, 12, true);

            assertThat(reussi.compteCommeActiviteClinique()).isTrue();
            assertThat(echoue.compteCommeActiviteClinique())
                    .as("un acte qui a échoué n'a soigné personne")
                    .isFalse();
            assertThat(consultation.compteCommeActiviteClinique())
                    .as("ouvrir une liste n'est pas un acte clinique")
                    .isFalse();
            assertThat(consultation.usagerEventuel()).isEmpty();
            assertThat(reussi.usagerEventuel()).contains(USAGER);
        }

        @Test
        @DisplayName("refuse une entrée sans identifiant, établissement, auteur, acte ou horodatage")
        void champsObligatoires() {
            assertThatThrownBy(() -> new EntreeJournal(null, SQ_CN, "a", Set.of(),
                    ActeJournalise.CONSULTER_COHORTE, null, MAINTENANT, 1, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeJournal(UUID.randomUUID(), null, "a", Set.of(),
                    ActeJournalise.CONSULTER_COHORTE, null, MAINTENANT, 1, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeJournal(UUID.randomUUID(), SQ_CN, " ", Set.of(),
                    ActeJournalise.CONSULTER_COHORTE, null, MAINTENANT, 1, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeJournal(UUID.randomUUID(), SQ_CN, "a", Set.of(),
                    null, null, MAINTENANT, 1, true)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeJournal(UUID.randomUUID(), SQ_CN, "a", Set.of(),
                    ActeJournalise.CONSULTER_COHORTE, null, null, 1, true))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("accepte une absence de rôles sans se rompre")
        void rolesFacultatifs() {
            assertThat(EntreeJournal.de(SQ_CN, "systeme", null, ActeJournalise.SAISIR_MESURE,
                    USAGER, MAINTENANT, 1, true).rolesDeLAuteur()).isEmpty();
        }

        @Test
        @DisplayName("déclare pour chaque acte s'il est clinique, avec un libellé lisible")
        void catalogueDesActes() {
            for (ActeJournalise acte : ActeJournalise.values()) {
                assertThat(acte.libelle()).as("libellé de %s", acte).isNotBlank();
            }
            assertThat(ActeJournalise.PRODUIRE_RAPPORT.estClinique()).isFalse();
            assertThat(ActeJournalise.CONSIGNER_INTERVENTION.estClinique()).isTrue();
        }
    }

    @Nested
    @DisplayName("Communication")
    class Communications {

        @Test
        @DisplayName("refuse un message vide ou démesuré, et exige son auteur")
        void messageBorne() {
            assertThatThrownBy(() -> Message.envoyer(USAGER, SQ_CN, "a", Message.RoleAuteur.USAGER,
                    "  ", MAINTENANT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("vide");
            assertThatThrownBy(() -> Message.envoyer(USAGER, SQ_CN, "a", Message.RoleAuteur.USAGER,
                    "x".repeat(10_000), MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Message.envoyer(USAGER, SQ_CN, " ", Message.RoleAuteur.USAGER,
                    "Bonjour", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Message.envoyer(USAGER, SQ_CN, "a", null, "Bonjour",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Message.envoyer(null, SQ_CN, "a", Message.RoleAuteur.USAGER,
                    "Bonjour", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Message.envoyer(USAGER, SQ_CN, "a", Message.RoleAuteur.USAGER,
                    "Bonjour", null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("ne se marque lu qu'une fois")
        void accuseDeLecture() {
            Message message = Message.envoyer(USAGER, SQ_CN, "inf.tremblay",
                    Message.RoleAuteur.INTERVENANT, "Bonjour", MAINTENANT);

            assertThat(message.estLu()).isFalse();

            Instant lecture = MAINTENANT.plus(Duration.ofHours(1));
            Message lu = message.marquerLu(lecture);
            assertThat(lu.estLu()).isTrue();

            Message relu = lu.marquerLu(lecture.plus(Duration.ofDays(1)));
            assertThat(relu.luA()).isEqualTo(lu.luA());
        }

        @Test
        @DisplayName("déclare quels canaux peuvent porter du contenu clinique")
        void barriereDeContenu() {
            assertThat(CanalCommunication.APPLICATION.peutPorterDuContenuClinique()).isTrue();
            assertThat(CanalCommunication.SMS.peutPorterDuContenuClinique()).isFalse();
            for (CanalCommunication canal : CanalCommunication.values()) {
                assertThat(canal.libelle()).isNotBlank();
            }
        }

        @Test
        @DisplayName("refuse un envoi mal formé, quel que soit le canal")
        void envoiBienForme() {
            assertThatThrownBy(() -> new EnvoiNotification(UUID.randomUUID(), null, SQ_CN,
                    CanalCommunication.APPLICATION, "d", "m", false, MAINTENANT, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EnvoiNotification(UUID.randomUUID(), USAGER, SQ_CN, null,
                    "d", "m", false, MAINTENANT, true)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("canal");
            assertThatThrownBy(() -> new EnvoiNotification(UUID.randomUUID(), USAGER, SQ_CN,
                    CanalCommunication.APPLICATION, "d", "m", false, null, true))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Parc — machine à états")
    class Parc {

        @Test
        @DisplayName("n'autorise le retour en stock que par la désinfection")
        void desinfectionObligatoire() {
            assertThat(EtatAppareil.ACTIF.peutAllerVers(EtatAppareil.EN_STOCK)).isFalse();
            assertThat(EtatAppareil.EN_RECUPERATION.peutAllerVers(EtatAppareil.EN_DESINFECTION))
                    .isTrue();
            assertThat(EtatAppareil.EN_DESINFECTION.peutAllerVers(EtatAppareil.EN_STOCK)).isTrue();
        }

        @Test
        @DisplayName("fait de l'état RETIRE un état sans issue")
        void retraitDefinitif() {
            for (EtatAppareil cible : EtatAppareil.values()) {
                assertThat(EtatAppareil.RETIRE.peutAllerVers(cible))
                        .as("RETIRE -> %s", cible).isFalse();
            }
        }

        @Test
        @DisplayName("couvre chaque transition déclarée, dans un sens comme dans l'autre")
        void matriceComplete() {
            for (EtatAppareil depart : EtatAppareil.values()) {
                for (EtatAppareil cible : EtatAppareil.values()) {
                    // L'appel seul suffit : ce qui est vérifié est qu'aucune combinaison ne lève
                    // d'exception, autrement dit que la matrice est totale.
                    depart.peutAllerVers(cible);
                }
                assertThat(depart.libelle()).isNotBlank();
            }
            assertThat(EtatAppareil.ATTRIBUE.estChezLUsager()).isTrue();
            assertThat(EtatAppareil.ACTIF.estChezLUsager()).isTrue();
            assertThat(EtatAppareil.EN_STOCK.estChezLUsager()).isFalse();
        }

        @Test
        @DisplayName("refuse un appareil sans numéro de série, et une attribution sans usager")
        void invariantsDeLAppareil() {
            assertThatThrownBy(() -> Appareil.entrerEnParc(" ", SQ_CN, FamilleAppareil.OXYMETRE,
                    "modèle", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);

            Appareil appareil = Appareil.entrerEnParc("OXY-9", SQ_CN, FamilleAppareil.OXYMETRE,
                    "modèle", MAINTENANT);
            assertThatThrownBy(() -> appareil.attribuer(null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("usager identifié");
        }

        @Test
        @DisplayName("nomme chaque famille d'appareil")
        void famillesLisibles() {
            for (FamilleAppareil famille : FamilleAppareil.values()) {
                assertThat(famille.libelle()).isNotBlank();
            }
        }
    }

    @Nested
    @DisplayName("Évaluation")
    class Evaluation {

        @Test
        @DisplayName("refuse un sel trop court, qui rendrait le condensat réversible")
        void selSuffisant() {
            assertThatThrownBy(() -> Pseudonyme.de(USAGER, "trop-court"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("16");
            assertThatThrownBy(() -> Pseudonyme.de(USAGER, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("produit un pseudonyme stable dans le temps et distinct par usager")
        void stabiliteEtUnicite() {
            String sel = "sel-de-demonstration-1234";
            IdentifiantUsager autre = IdentifiantUsager.de("22222222-2222-4222-8222-222222222222");

            assertThat(Pseudonyme.de(USAGER, sel)).isEqualTo(Pseudonyme.de(USAGER, sel));
            assertThat(Pseudonyme.de(USAGER, sel)).isNotEqualTo(Pseudonyme.de(autre, sel));
            assertThat(Pseudonyme.de(USAGER, sel).toString()).hasSize(16).doesNotContain("-");
        }

        @Test
        @DisplayName("refuse un pseudonyme vide")
        void pseudonymeNonVide() {
            assertThatThrownBy(() -> new Pseudonyme("  ")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige des bornes de période et en plafonne l'étendue")
        void periodeBornee() {
            assertThatThrownBy(() -> new PeriodeExtraction(null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PeriodeExtraction(MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PeriodeExtraction(MAINTENANT,
                    MAINTENANT.minus(Duration.ofDays(1))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("précéder");
            assertThatThrownBy(() -> new PeriodeExtraction(MAINTENANT.minus(Duration.ofDays(500)),
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);

            assertThat(new PeriodeExtraction(MAINTENANT.minus(Duration.ofDays(30)), MAINTENANT))
                    .isNotNull();
            // Bornes égales : acceptées ici, refusées par le portefeuille de rapport. L'écart est
            // assumé — une extraction de fenêtre nulle rend un fichier vide, sans conséquence,
            // alors qu'un rapport de fenêtre nulle serait un tableau vide présenté comme un
            // résultat.
            assertThat(new PeriodeExtraction(MAINTENANT, MAINTENANT)).isNotNull();
        }

        @Test
        @DisplayName("décrit chaque colonne de chaque jeu de données")
        void dictionnaireComplet() {
            for (JeuDeDonnees jeu : JeuDeDonnees.values()) {
                assertThat(jeu.colonnes()).isNotEmpty();
                assertThat(jeu.colonnes()).allSatisfy(colonne -> {
                    assertThat(colonne.nom()).isNotBlank();
                    assertThat(colonne.description()).isNotBlank();
                    assertThat(colonne.type()).isNotBlank();
                });
            }
        }
    }

    @Nested
    @DisplayName("Rapports")
    class Rapports {

        @Test
        @DisplayName("refuse une ligne dont le nombre de cellules ne correspond pas aux colonnes")
        void largeurCoherente() {
            PortefeuilleRapport portefeuille = PortefeuilleRapport.derniersJours(30, MAINTENANT);

            assertThatThrownBy(() -> new Rapport(TypeRapport.PARC, portefeuille,
                    List.of(List.of("OXYMETRE", "EN_STOCK")), MAINTENANT))
                    .as("une ligne décalée produit un tableau plausible et faux")
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déclare 4 colonnes");
        }

        @Test
        @DisplayName("accepte un résultat vide et le signale")
        void resultatVide() {
            Rapport rapport = new Rapport(TypeRapport.ALERTES,
                    PortefeuilleRapport.derniersJours(7, MAINTENANT), null, MAINTENANT);

            assertThat(rapport.estVide()).isTrue();
            assertThat(rapport.lignes()).isEmpty();
        }

        @Test
        @DisplayName("exige un type, un portefeuille et un horodatage de production")
        void champsObligatoires() {
            PortefeuilleRapport portefeuille = PortefeuilleRapport.derniersJours(7, MAINTENANT);

            assertThatThrownBy(() -> new Rapport(null, portefeuille, List.of(), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Rapport(TypeRapport.PARC, null, List.of(), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Rapport(TypeRapport.PARC, portefeuille, List.of(), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige des bornes de période, ordonnées et d'étendue raisonnable")
        void portefeuilleBorne() {
            assertThatThrownBy(() -> new PortefeuilleRapport(null, MAINTENANT, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne se compare pas");
            assertThatThrownBy(() -> new PortefeuilleRapport(MAINTENANT, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PortefeuilleRapport(MAINTENANT, MAINTENANT, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("précéder");
            assertThatThrownBy(() -> new PortefeuilleRapport(MAINTENANT.minus(Duration.ofDays(500)),
                    MAINTENANT, null, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("460 jours");
        }

        @Test
        @DisplayName("normalise ses codes d'axe et traite le vide comme une absence de filtre")
        void normalisationDesAxes() {
            PortefeuilleRapport avecAxes = new PortefeuilleRapport(
                    MAINTENANT.minus(Duration.ofDays(10)), MAINTENANT, " qc-nord ", "  ");

            assertThat(avecAxes.codeTerritoire()).isEqualTo("QC-NORD");
            assertThat(avecAxes.codePointDeService()).isNull();
        }

        @Test
        @DisplayName("décrit chaque colonne de chaque rapport du catalogue")
        void catalogueDocumente() {
            for (TypeRapport type : TypeRapport.values()) {
                assertThat(type.code()).isNotBlank();
                assertThat(type.titre()).isNotBlank();
                assertThat(type.description()).isNotBlank();
                assertThat(type.colonnes()).isNotEmpty();
                assertThat(type.colonnes()).allSatisfy(colonne -> {
                    assertThat(colonne.nom()).isNotBlank();
                    assertThat(colonne.description()).isNotBlank();
                    assertThat(colonne.type()).isNotBlank();
                });
            }
        }
    }
}
