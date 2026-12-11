package ca.vinaitsolution.telesoin.domain.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Notes progressives et gabarits de notes (Devis 4.5, 4.9; ADR-0057)")
class NotesProgressivesEtGabaritsTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ICI");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur TYPE = new IdentifiantValeur(UUID.randomUUID());
    private static final Instant OUVERT = Instant.parse("2026-11-21T14:00:00Z");
    private static final Instant PLUS_TARD = OUVERT.plus(Duration.ofMinutes(20));

    private static BrouillonDeNote brouillon(BrouillonDeNote.Contenu amorce) {
        return BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ICI, USAGER, "inf.a", null,
                OUVERT), amorce);
    }

    private static BrouillonDeNote.Contenu complet() {
        return new BrouillonDeNote.Contenu(TYPE, "Visite faite", 30, null);
    }

    private static NoteIntervention noteDe(BrouillonDeNote brouillon, IdentifiantUsager usager, String auteur) {
        return new NoteIntervention(UUID.randomUUID(), usager, ICI, TYPE, "Visite faite", Duration.ofMinutes(30),
                null, null, null, auteur, brouillon.realisation(), PLUS_TARD);
    }

    @Nested
    @DisplayName("Brouillon")
    class Brouillon {

        @Test
        @DisplayName("s'ouvre vide, en cours, sans gabarit ni note ni clôture")
        void ouverture() {
            BrouillonDeNote ouvert = brouillon(null);

            assertThat(ouvert.estEnCours()).isTrue();
            assertThat(ouvert.statut()).isEqualTo(StatutDeBrouillon.EN_COURS);
            assertThat(ouvert.contenu()).isEqualTo(BrouillonDeNote.Contenu.VIDE);
            assertThat(ouvert.gabarit()).isEmpty();
            assertThat(ouvert.note()).isEmpty();
            assertThat(ouvert.closA()).isEmpty();
            assertThat(ouvert.ouvertA()).isEqualTo(OUVERT).isEqualTo(ouvert.modifieA());
            assertThat(ouvert.etablissement()).isEqualTo(ICI);
            assertThat(ouvert.usager()).isEqualTo(USAGER);
            assertThat(ouvert.auteur()).isEqualTo("inf.a");
            assertThat(ouvert.identifiant()).isNotNull();
        }

        @Test
        @DisplayName("s'enregistre incomplet, au fil de la frappe, par son seul auteur")
        void enregistrement() {
            BrouillonDeNote ouvert = brouillon(BrouillonDeNote.Contenu.VIDE);

            ouvert.enregistrer("inf.a", new BrouillonDeNote.Contenu(null, "Début", null, null), PLUS_TARD);
            assertThat(ouvert.contenu().texte()).isEqualTo("Début");
            assertThat(ouvert.modifieA()).isEqualTo(PLUS_TARD);
            ouvert.enregistrer("inf.a", null, PLUS_TARD);
            assertThat(ouvert.contenu()).isEqualTo(BrouillonDeNote.Contenu.VIDE);

            assertThatThrownBy(() -> ouvert.enregistrer("inf.b", complet(), PLUS_TARD))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refuse l'inscription en nommant tout ce qui manque, sans rien changer")
        void manques() {
            BrouillonDeNote ouvert = brouillon(new BrouillonDeNote.Contenu(null, "  ", null, null));

            assertThatThrownBy(() -> ouvert.aInscrire("inf.a")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("le type de note, le texte, la durée");
            assertThat(ouvert.estEnCours()).isTrue();
            assertThat(complet().manques()).isEmpty();
        }

        @Test
        @DisplayName("borne le texte à 4 000 caractères et la durée de 1 à 480 minutes")
        void bornes() {
            assertThatThrownBy(() -> new BrouillonDeNote.Contenu(null, "x".repeat(4_001), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BrouillonDeNote.Contenu(null, "", 0, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new BrouillonDeNote.Contenu(null, "", 481, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new BrouillonDeNote.Contenu(null, null, 480, null).texte()).isEmpty();
            assertThat(new BrouillonDeNote.Contenu(null, "x".repeat(4_000), 1, null).dureeMinutes()).isOne();
        }

        @Test
        @DisplayName("prend l'ouverture pour instant de réalisation, sauf s'il est précisé")
        void realisation() {
            BrouillonDeNote ouvert = brouillon(complet());
            assertThat(ouvert.realisation()).isEqualTo(OUVERT);

            Instant avant = OUVERT.minus(Duration.ofHours(1));
            ouvert.enregistrer("inf.a", new BrouillonDeNote.Contenu(TYPE, "x", 5, avant), PLUS_TARD);
            assertThat(ouvert.realisation()).isEqualTo(avant);
        }

        @Test
        @DisplayName("s'inscrit en note de son usager et de son auteur; puis se fige, texte effacé")
        void inscription() {
            BrouillonDeNote ouvert = brouillon(complet());
            assertThat(ouvert.aInscrire("inf.a")).isEqualTo(complet());
            NoteIntervention note = noteDe(ouvert, USAGER, "inf.a");

            ouvert.marquerInscrit("inf.a", note, PLUS_TARD);

            assertThat(ouvert.statut()).isEqualTo(StatutDeBrouillon.INSCRIT);
            assertThat(ouvert.note()).contains(note.identifiant());
            assertThat(ouvert.closA()).contains(PLUS_TARD);
            assertThat(ouvert.contenu()).isEqualTo(BrouillonDeNote.Contenu.VIDE);
            assertThatThrownBy(() -> ouvert.enregistrer("inf.a", complet(), PLUS_TARD))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà inscrit");
        }

        @Test
        @DisplayName("ne s'inscrit pas en note d'un autre usager ni sous un autre nom")
        void inscriptionCoherente() {
            BrouillonDeNote ouvert = brouillon(complet());

            assertThatThrownBy(() -> ouvert.marquerInscrit("inf.a",
                    noteDe(ouvert, new IdentifiantUsager(UUID.randomUUID()), "inf.a"), PLUS_TARD))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ouvert.marquerInscrit("inf.a", noteDe(ouvert, USAGER, "inf.b"), PLUS_TARD))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(ouvert.estEnCours()).isTrue();
        }

        @Test
        @DisplayName("se supprime par son seul auteur; supprimé, il ne se reprend plus")
        void suppression() {
            BrouillonDeNote ouvert = brouillon(complet());
            assertThatThrownBy(() -> ouvert.supprimer("inf.b", PLUS_TARD)).isInstanceOf(AccesRefuse.class);

            ouvert.supprimer("inf.a", PLUS_TARD);

            assertThat(ouvert.statut()).isEqualTo(StatutDeBrouillon.SUPPRIME);
            assertThat(ouvert.contenu().texte()).isEmpty();
            assertThat(ouvert.note()).isEmpty();
            assertThatThrownBy(() -> ouvert.aInscrire("inf.a")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("supprimé");
        }

        @Test
        @DisplayName("se reconstitue de la persistance, avec des défauts prudents")
        void reconstitution() {
            BrouillonDeNote relu = BrouillonDeNote.reconstituer(new BrouillonDeNote.Etat(UUID.randomUUID(), ICI,
                    USAGER, "inf.a", new GabaritUtilise("VISITE", 3), OUVERT, null, null, null, null, null));

            assertThat(relu.modifieA()).isEqualTo(OUVERT);
            assertThat(relu.contenu()).isEqualTo(BrouillonDeNote.Contenu.VIDE);
            assertThat(relu.statut()).isEqualTo(StatutDeBrouillon.EN_COURS);
            assertThat(relu.gabarit()).contains(new GabaritUtilise("VISITE", 3));
            assertThat(relu.appartientA("inf.b")).isFalse();
        }

        @Test
        @DisplayName("exige identifiant, établissement, usager et auteur")
        void invariants() {
            assertThatThrownBy(() -> etat(null, ICI, USAGER, "a")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etat(UUID.randomUUID(), null, USAGER, "a")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etat(UUID.randomUUID(), ICI, null, "a")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etat(UUID.randomUUID(), ICI, USAGER, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> etat(UUID.randomUUID(), ICI, USAGER, " ")).isInstanceOf(RegleMetierViolee.class);
        }

        private static BrouillonDeNote etat(UUID id, IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                            String auteur) {
            return BrouillonDeNote.reconstituer(new BrouillonDeNote.Etat(id, etablissement, usager, auteur, null,
                    OUVERT, OUVERT, null, null, null, null));
        }
    }

    @Nested
    @DisplayName("Gabarit")
    class Gabarit {

        private final Applicabilite infirmieres = new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(),
                Set.of(), Set.of(), Set.of("DOMICILE"));

        private GabaritDeNote premier(boolean actif) {
            return GabaritDeNote.definir(UUID.randomUUID(), ICI, "VISITE-SAD",
                    new GabaritDeNote.Definition(" Visite SAD ", TYPE, " Constat :\nSuite : ", infirmieres, actif),
                    Optional.empty(), "pilote", OUVERT);
        }

        private SituationDeSaisie situation(String profession, String contexte) {
            return new SituationDeSaisie(Optional.ofNullable(profession), Set.of(), Set.of(), Set.of(),
                    Optional.empty(), Optional.ofNullable(contexte));
        }

        @Test
        @DisplayName("se définit en version 1, puis en versions suivantes, sans réécrire la précédente")
        void versions() {
            GabaritDeNote v1 = premier(true);
            GabaritDeNote v2 = GabaritDeNote.definir(UUID.randomUUID(), ICI, "VISITE-SAD",
                    new GabaritDeNote.Definition("Visite", null, "Texte", null, false), Optional.of(v1), "pilote",
                    PLUS_TARD);

            assertThat(v1.version()).isOne();
            assertThat(v1.libelle()).isEqualTo("Visite SAD");
            assertThat(v1.texte()).isEqualTo("Constat :\nSuite :");
            assertThat(v2.version()).isEqualTo(2);
            assertThat(v2.applicabilite().estUniverselle()).isTrue();
            assertThat(v2.actif()).isFalse();
        }

        @Test
        @DisplayName("refuse une version précédente d'un autre gabarit ou d'un autre établissement")
        void precedentCoherent() {
            GabaritDeNote v1 = premier(true);
            GabaritDeNote.Definition definition = new GabaritDeNote.Definition("L", null, "T", null, true);

            assertThatThrownBy(() -> GabaritDeNote.definir(UUID.randomUUID(), ICI, "AUTRE", definition,
                    Optional.of(v1), "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> GabaritDeNote.definir(UUID.randomUUID(), new IdentifiantEtablissement("LA"),
                    "VISITE-SAD", definition, Optional.of(v1), "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("est proposé selon la même règle d'applicabilité que les formulaires")
        void ciblage() {
            GabaritDeNote gabarit = premier(true);

            assertThat(gabarit.estProposeA(situation("INFIRMIERE", "DOMICILE"))).isTrue();
            assertThat(gabarit.motifsDeNonProposition(situation("TRAVAIL_SOCIAL", "DOMICILE")))
                    .singleElement().asString().contains("profession");
            assertThat(gabarit.estProposeA(SituationDeSaisie.inconnue())).isFalse();
        }

        @Test
        @DisplayName("retiré, il n'est plus proposé, et l'écran dit pourquoi")
        void retrait() {
            assertThat(premier(false).motifsDeNonProposition(situation("INFIRMIERE", "DOMICILE")))
                    .containsExactly("gabarit retiré");
        }

        @Test
        @DisplayName("amorce un brouillon de son type et de son texte, sans durée")
        void amorce() {
            BrouillonDeNote.Contenu amorce = premier(true).amorce();

            assertThat(amorce.type()).isEqualTo(TYPE);
            assertThat(amorce.texte()).isEqualTo("Constat :\nSuite :");
            assertThat(amorce.dureeMinutes()).isNull();
            assertThat(amorce.realiseeA()).isNull();
        }

        @Test
        @DisplayName("exige un code, un libellé, un texte bornés, une version et une imputation")
        void invariants() {
            assertThatThrownBy(() -> gabarit(null, "C", 1, "L", "T", "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, null, 1, "L", "T", "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "a b", 1, "L", "T", "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 0, "L", "T", "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 1, null, "T", "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 1, " ", "T", "p", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 1, "x".repeat(121), "T", "p", OUVERT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 1, "L", "x".repeat(4_001), "p", OUVERT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 1, "L", "T", null, OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 1, "L", "T", " ", OUVERT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gabarit(ICI, "C", 1, "L", "T", "p", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GabaritDeNote(null, ICI, "C", 1, "L", null, "T", null, true, "p", OUVERT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        private GabaritDeNote gabarit(IdentifiantEtablissement etablissement, String code, int version, String libelle,
                                      String texte, String auteur, Instant le) {
            return new GabaritDeNote(UUID.randomUUID(), etablissement, code, version, libelle, null, texte, null, true,
                    auteur, le);
        }
    }
}
