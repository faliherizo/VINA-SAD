package ca.vinaitsolution.telesoin.domain.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.education.FicheEducative;
import ca.vinaitsolution.telesoin.domain.education.RemiseFiche;
import ca.vinaitsolution.telesoin.domain.exercice.MotifDeCorrection;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Faits cliniques en écriture seule : notes d'intervention (AD-24) et contenu éducatif (AD-23).
 *
 * <p>Ces deux modèles partagent une même exigence, qui est aussi ce qui les rend vérifiables des
 * mois plus tard : <strong>ce qui a été consigné ne change pas</strong>. Une note se rectifie en
 * ajoutant une note ; une fiche se révise en publiant une version. Dans les deux cas, ce que
 * quelqu'un a lu ou écrit à une date donnée reste reconstituable.
 */
@DisplayName("Faits cliniques en écriture seule")
class DossierCliniqueEcritureSeuleTest {
    /** Valeur du référentiel des types d'intervention : la note n'en retient que l'identifiant. */
    private static final ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur TYPE_D_INTERVENTION =
            new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(
                    java.util.UUID.fromString("0000000a-0000-4000-8000-000000000001"));


    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");

    /** Motif passé par la règle par défaut, qui l'exige (Devis 4.7). */
    private static MotifDeCorrection motif(String saisi) {
        return RegleDeConsignation.parDefaut(SQ_CN, NatureDeConsignation.TYPE_DE_NOTE,
                TYPE_D_INTERVENTION.valeur().toString()).motif(saisi);
    }

    private static NoteIntervention note(String resume, int minutes) {
        return NoteIntervention.consigner(USAGER, SQ_CN, TYPE_D_INTERVENTION,
                resume, Duration.ofMinutes(minutes), null, "inf.tremblay", MAINTENANT, MAINTENANT);
    }

    @Nested
    @DisplayName("Note d'intervention")
    class Notes {

        @Test
        @DisplayName("consigne son type, sa durée, son auteur et ses deux horodatages")
        void consignationNominale() {
            NoteIntervention note = note("Appel de suivi : saturation stable.", 12);

            assertThat(note.type()).isEqualTo(TYPE_D_INTERVENTION);
            assertThat(note.duree()).isEqualTo(Duration.ofMinutes(12));
            assertThat(note.auteur()).isEqualTo("inf.tremblay");
            assertThat(note.estRectification()).isFalse();
            assertThat(note.alerte()).isEmpty();
            assertThat(note.identifiant()).isNotNull();
        }

        @Test
        @DisplayName("prend l'heure de consignation lorsque l'heure de réalisation est absente")
        void realisationImplicite() {
            NoteIntervention note = NoteIntervention.consigner(USAGER, SQ_CN,
                    TYPE_D_INTERVENTION, "Enseignement sur l'oxymètre",
                    Duration.ofMinutes(20), null, "inf.tremblay", null, MAINTENANT);

            assertThat(note.realiseeA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("rattache une alerte lorsqu'elle est à l'origine de l'intervention")
        void rattachementAUneAlerte() {
            UUID alerte = UUID.randomUUID();

            NoteIntervention note = NoteIntervention.consigner(USAGER, SQ_CN,
                    TYPE_D_INTERVENTION, "Orientation", Duration.ofMinutes(5),
                    alerte, "inf.tremblay", MAINTENANT, MAINTENANT);

            assertThat(note.alerte()).contains(alerte);
        }

        @Test
        @DisplayName("se rectifie par une note nouvelle qui désigne l'originale")
        void rectification() {
            NoteIntervention originale = note("Appel portant sur la saturation.", 12);
            Instant plusTard = MAINTENANT.plus(Duration.ofHours(2));

            NoteIntervention rectification =
                    originale.rectifier("Correction : l'appel portait sur la dyspnée.",
                            motif("  Erreur de saisie du sujet de l'appel "), "inf.lavoie", plusTard);

            assertThat(rectification.motifRectification()).isEqualTo("Erreur de saisie du sujet de l'appel");
            assertThat(originale.motifRectification()).isNull();
            assertThat(rectification.identifiant()).isNotEqualTo(originale.identifiant());
            assertThat(rectification.noteRectifiee()).isEqualTo(originale.identifiant());
            assertThat(rectification.estRectification()).isTrue();
            assertThat(rectification.auteur()).isEqualTo("inf.lavoie");
            assertThat(rectification.realiseeA())
                    .as("la rectification porte sur le même acte : son heure de réalisation ne bouge pas")
                    .isEqualTo(originale.realiseeA());
            assertThat(originale.resume())
                    .as("l'originale demeure intacte")
                    .isEqualTo("Appel portant sur la saturation.");
        }

        @Test
        @DisplayName("refuse une rectification sans motif quand la règle l'exige, et ne produit alors aucune note")
        void rectificationSansMotif() {
            NoteIntervention originale = note("Appel portant sur la saturation.", 12);
            for (String motif : new String[] {null, "   "}) {
                assertThatThrownBy(() -> originale.rectifier("Correction", motif(motif), "inf.lavoie", MAINTENANT))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");
            }
            assertThatThrownBy(() -> originale.rectifier("Correction", motif("m".repeat(513)), "inf.lavoie",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("512");
            assertThat(originale.rectifier("Correction", motif("m".repeat(512)), "inf.lavoie", MAINTENANT)
                    .motifRectification()).hasSize(512);
            assertThatThrownBy(() -> originale.rectifier("Correction", null, "inf.lavoie", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("règle de son type");
        }

        @Test
        @DisplayName("se rectifie sans motif quand la règle de son type le rend facultatif (Devis 4.7)")
        void rectificationAMotifFacultatif() {
            NoteIntervention originale = note("Appel portant sur la saturation.", 12);
            RegleDeConsignation facultatif = new RegleDeConsignation(SQ_CN, NatureDeConsignation.TYPE_DE_NOTE,
                    TYPE_D_INTERVENTION.valeur().toString(), Set.of(), false, Optional.empty());

            NoteIntervention rectification = originale.rectifier("Correction", facultatif.motif(" "), "inf.lavoie",
                    MAINTENANT);

            assertThat(rectification.motifRectification()).isNull();
            assertThat(rectification.noteRectifiee()).isEqualTo(originale.identifiant());
        }

        @Test
        @DisplayName("est tardive au-delà du seuil, jamais à son égal; une rectification ne l'est jamais (Devis 4.6)")
        void noteTardive() {
            Instant huitHeures = Instant.parse("2026-08-18T08:00:00Z");
            Duration seuil = Duration.ofHours(24);
            NoteIntervention tot = NoteIntervention.consigner(USAGER, SQ_CN, TYPE_D_INTERVENTION, "Appel",
                    Duration.ofMinutes(5), null, "inf.tremblay", huitHeures, huitHeures.plus(Duration.ofHours(3)));
            NoteIntervention pile = NoteIntervention.consigner(USAGER, SQ_CN, TYPE_D_INTERVENTION, "Appel",
                    Duration.ofMinutes(5), null, "inf.tremblay", huitHeures, huitHeures.plus(seuil));
            NoteIntervention tardive = NoteIntervention.consigner(USAGER, SQ_CN, TYPE_D_INTERVENTION, "Appel",
                    Duration.ofMinutes(5), null, "inf.tremblay", huitHeures, huitHeures.plus(Duration.ofHours(26)));

            assertThat(tot.estTardive(seuil)).isFalse();
            assertThat(pile.estTardive(seuil)).isFalse();
            assertThat(tardive.estTardive(seuil)).isTrue();
            assertThat(tardive.delaiDeConsignation()).isEqualTo(Duration.ofMinutes(1560));
            assertThat(tardive.rectifier("Correction", motif("Erreur"), "inf.lavoie",
                    huitHeures.plus(Duration.ofDays(3))).estTardive(seuil)).isFalse();
        }

        @Test
        @DisplayName("se complète d'un addenda qui s'y rattache sans la rectifier ni la modifier (Devis 4.6)")
        void addenda() {
            NoteIntervention originale = note("Appel portant sur la saturation.", 12);
            Instant plusTard = MAINTENANT.plus(Duration.ofHours(1));

            AddendaDeNote addenda = originale.completer("  Résultat de laboratoire reçu : normal. ", "inf.lavoie",
                    plusTard);

            assertThat(addenda.note()).isEqualTo(originale.identifiant());
            assertThat(addenda.usager()).isEqualTo(USAGER);
            assertThat(addenda.etablissement()).isEqualTo(SQ_CN);
            assertThat(addenda.texte()).isEqualTo("Résultat de laboratoire reçu : normal.");
            assertThat(addenda.auteur()).isEqualTo("inf.lavoie");
            assertThat(addenda.consigneA()).isEqualTo(plusTard);
            assertThat(originale.estRectification()).isFalse();
            assertThat(originale.resume()).isEqualTo("Appel portant sur la saturation.");
        }

        @Test
        @DisplayName("refuse un addenda vide, trop long, sans auteur, ou daté d'avant la note")
        void addendaRefuse() {
            NoteIntervention originale = note("Appel", 12);
            assertThatThrownBy(() -> originale.completer("  ", "inf.lavoie", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
            assertThatThrownBy(() -> originale.completer(null, "inf.lavoie", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> originale.completer("x".repeat(4001), "inf.lavoie", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("4000");
            assertThatThrownBy(() -> originale.completer("Ajout", " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> originale.completer("Ajout", null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> originale.completer("Ajout", "inf.lavoie", MAINTENANT.minusSeconds(1)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("suit la note");
            assertThatThrownBy(() -> originale.completer("Ajout", "inf.lavoie", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("suit la note");
            assertThatThrownBy(() -> new AddendaDeNote(UUID.randomUUID(), originale.identifiant(), USAGER, SQ_CN,
                    "Ajout", "inf.lavoie", null)).isInstanceOf(RegleMetierViolee.class);
            for (int manquant = 0; manquant < 4; manquant++) {
                int indice = manquant;
                assertThatThrownBy(() -> new AddendaDeNote(indice == 0 ? null : UUID.randomUUID(),
                        indice == 1 ? null : UUID.randomUUID(), indice == 2 ? null : USAGER,
                        indice == 3 ? null : SQ_CN, "Ajout", "a", MAINTENANT))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("porte sa note");
            }
        }

        @Test
        @DisplayName("une rectification antérieure au motif se relit sans motif; une note originale n'en porte jamais")
        void motifAbsentOuDeplace() {
            UUID originale = UUID.randomUUID();
            NoteIntervention anterieure = new NoteIntervention(UUID.randomUUID(), USAGER, SQ_CN, TYPE_D_INTERVENTION,
                    "Correction", Duration.ofMinutes(5), null, originale, " ", "inf.lavoie", MAINTENANT, MAINTENANT);
            assertThat(anterieure.estRectification()).isTrue();
            assertThat(anterieure.motifRectification()).as("rien n'est inventé pour le passé").isNull();

            assertThatThrownBy(() -> new NoteIntervention(UUID.randomUUID(), USAGER, SQ_CN, TYPE_D_INTERVENTION,
                    "Appel", Duration.ofMinutes(5), null, null, "Motif égaré", "inf.lavoie", MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seule une rectification");
            // La relecture d'une ligne de la base refuse aussi un motif hors de la borne de la colonne.
            assertThatThrownBy(() -> new NoteIntervention(UUID.randomUUID(), USAGER, SQ_CN, TYPE_D_INTERVENTION,
                    "Correction", Duration.ofMinutes(5), null, originale, "m".repeat(513), "inf.lavoie", MAINTENANT,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("512");
        }

        @Test
        @DisplayName("refuse une note sans résumé — elle ne documenterait rien")
        void resumeObligatoire() {
            assertThatThrownBy(() -> note("   ", 10))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne documente rien");
            assertThatThrownBy(() -> note(null, 10)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> note("x".repeat(4001), 10))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("4000");
        }

        @Test
        @DisplayName("refuse une durée nulle, négative ou supérieure à huit heures")
        void dureeBornee() {
            assertThatThrownBy(() -> note("Appel", 0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("positive");
            assertThatThrownBy(() -> note("Appel", -5))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> note("Appel", 481))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("erreur de saisie");
            assertThatThrownBy(() -> NoteIntervention.consigner(USAGER, SQ_CN,
                    TYPE_D_INTERVENTION, "Appel", null, null, "a", MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une intervention réalisée après avoir été consignée")
        void chronologieCoherente() {
            assertThatThrownBy(() -> NoteIntervention.consigner(USAGER, SQ_CN,
                    TYPE_D_INTERVENTION, "Depuis le futur", Duration.ofMinutes(5), null,
                    "inf.tremblay", MAINTENANT.plus(Duration.ofDays(1)), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("réalisée après avoir été consignée");
            assertThatThrownBy(() -> NoteIntervention.consigner(USAGER, SQ_CN,
                    TYPE_D_INTERVENTION, "Au-delà de la dérive", Duration.ofMinutes(5), null,
                    "inf.tremblay", MAINTENANT.plus(NoteIntervention.DERIVE_D_HORLOGE_TOLEREE).plusSeconds(1), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("admet l'horloge d'un appareil en avance de la dérive tolérée, sans changer l'instant déclaré")
        void deriveDHorlogeToleree() {
            Instant enAvance = MAINTENANT.plus(NoteIntervention.DERIVE_D_HORLOGE_TOLEREE);
            NoteIntervention note = NoteIntervention.consigner(USAGER, SQ_CN, TYPE_D_INTERVENTION,
                    "Téléphone en avance", Duration.ofMinutes(5), null, "inf.tremblay", enAvance, MAINTENANT);
            assertThat(note.realiseeA()).isEqualTo(enAvance);
            assertThat(note.consigneeA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("refuse les champs d'identité manquants")
        void identiteObligatoire() {
            assertThatThrownBy(() -> NoteIntervention.consigner(null, SQ_CN,
                    TYPE_D_INTERVENTION, "X", Duration.ofMinutes(5), null, "a", MAINTENANT,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> NoteIntervention.consigner(USAGER, null,
                    TYPE_D_INTERVENTION, "X", Duration.ofMinutes(5), null, "a", MAINTENANT,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> NoteIntervention.consigner(USAGER, SQ_CN, null, "X",
                    Duration.ofMinutes(5), null, "a", MAINTENANT, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("type");
            assertThatThrownBy(() -> NoteIntervention.consigner(USAGER, SQ_CN,
                    TYPE_D_INTERVENTION, "X", Duration.ofMinutes(5), null, " ", MAINTENANT,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("imputable");
            assertThatThrownBy(() -> NoteIntervention.consigner(USAGER, SQ_CN,
                    TYPE_D_INTERVENTION, "X", Duration.ofMinutes(5), null, "a", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Fiche éducative")
    class Fiches {

        private FicheEducative fiche(String contenu) {
            return new FicheEducative("mpoc-respiration", 1, SQ_CN, "Respiration à lèvres pincées",
                    "Technique simple", contenu, null, MAINTENANT, "dr.gagnon");
        }

        @Test
        @DisplayName("normalise son code et retombe sur le français canadien")
        void valeursParDefaut() {
            FicheEducative fiche = fiche("Inspirez par le nez, soufflez lentement.");

            assertThat(fiche.code()).isEqualTo("MPOC-RESPIRATION");
            assertThat(fiche.langue()).isEqualTo("fr-CA");
        }

        @Test
        @DisplayName("refuse tout contenu actif ou ressource distante")
        void contenuPassifSeulement() {
            for (String balise : new String[] {"<script>alert(1)</script>", "<iframe src=x>",
                    "<OBJECT data=x>", "<embed src=x>", "<link rel=stylesheet>"}) {
                assertThatThrownBy(() -> fiche("Bonjour " + balise))
                        .as("balise « %s »", balise)
                        .isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("script");
            }
        }

        @Test
        @DisplayName("refuse un contenu vide ou démesuré")
        void contenuBorne() {
            assertThatThrownBy(() -> fiche("  "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'apprend rien");
            assertThatThrownBy(() -> fiche(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> fiche("x".repeat(20_001)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("20000");
        }

        @Test
        @DisplayName("refuse les métadonnées manquantes")
        void metadonneesObligatoires() {
            assertThatThrownBy(() -> new FicheEducative(" ", 1, SQ_CN, "T", null, "C", null,
                    MAINTENANT, "a")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FicheEducative("F", 0, SQ_CN, "T", null, "C", null,
                    MAINTENANT, "a")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("commence à 1");
            assertThatThrownBy(() -> new FicheEducative("F", 1, null, "T", null, "C", null,
                    MAINTENANT, "a")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FicheEducative("F", 1, SQ_CN, " ", null, "C", null,
                    MAINTENANT, "a")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("titre");
            assertThatThrownBy(() -> new FicheEducative("F", 1, SQ_CN, "T", null, "C", null,
                    null, "a")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FicheEducative("F", 1, SQ_CN, "T", null, "C", null,
                    MAINTENANT, " ")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("imputable");
        }
    }

    @Nested
    @DisplayName("Remise d'une fiche")
    class Remises {

        private final FicheEducative fiche = new FicheEducative("MPOC-1", 3, SQ_CN, "Titre",
                "Résumé", "Contenu", "fr-CA", MAINTENANT, "dr.gagnon");

        @Test
        @DisplayName("consigne la version effectivement présentée, non la version courante")
        void porteLaVersionPresentee() {
            RemiseFiche remise = RemiseFiche.remettre(USAGER, fiche, "inf.tremblay", MAINTENANT);

            assertThat(remise.numeroVersion())
                    .as("republier la fiche ne doit pas réécrire ce qui a déjà été remis")
                    .isEqualTo(3);
            assertThat(remise.codeFiche()).isEqualTo("MPOC-1");
            assertThat(remise.lecture()).isEmpty();
        }

        @Test
        @DisplayName("se marque lue une fois, et pas deux")
        void accuseDeLecture() {
            RemiseFiche remise = RemiseFiche.remettre(USAGER, fiche, "inf.tremblay", MAINTENANT);
            Instant lecture = MAINTENANT.plus(Duration.ofHours(3));

            RemiseFiche lue = remise.marquerLue(lecture);
            assertThat(lue.lecture()).contains(lecture);

            RemiseFiche relue = lue.marquerLue(lecture.plus(Duration.ofDays(1)));
            assertThat(relue.lecture())
                    .as("la première lecture est celle qui compte")
                    .contains(lecture);
        }

        @Test
        @DisplayName("refuse les champs manquants")
        void champsObligatoires() {
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), null, SQ_CN, "F", 1, "a",
                    MAINTENANT, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, SQ_CN, " ", 1, "a",
                    MAINTENANT, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, SQ_CN, "F", 0, "a",
                    MAINTENANT, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("version effectivement présenté");
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, SQ_CN, "F", 1, " ",
                    MAINTENANT, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RemiseFiche(UUID.randomUUID(), USAGER, SQ_CN, "F", 1, "a",
                    null, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
