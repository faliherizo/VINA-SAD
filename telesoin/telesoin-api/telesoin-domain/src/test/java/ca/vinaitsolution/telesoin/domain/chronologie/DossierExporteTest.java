package ca.vinaitsolution.telesoin.domain.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 3.8 (ADR-0054) — le dossier exporté : ce qu'il contient, ce qu'il exclut et pourquoi, et l'ordre
 * d'archive. Les scénarios BDD décrivent le comportement; ces essais en éprouvent chaque garde.
 */
@DisplayName("Dossier exporté (critère 3.8)")
class DossierExporteTest {

    private static final Instant JOUR = Instant.parse("2026-11-05T12:00:00Z");
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(4, 1));
    private static final DossierExporte.UsagerExporte USAGERE =
            new DossierExporte.UsagerExporte(RITA, "Tremblay", "Rita", LocalDate.of(1941, 3, 2));
    private static final DossierExporte.EnTete ENTETE = new DossierExporte.EnTete(USAGERE,
            new IdentifiantEtablissement("SQ-CN"), "pilote.essai",
            ZonedDateTime.of(2026, 11, 20, 9, 30, 0, 0, ZoneId.of("America/Toronto")));

    private static ElementDeChronologie element(RubriqueDuDossier rubrique, String identifiant, Instant effet) {
        return ElementDeChronologie.de(new ElementDeChronologie.Reference(identifiant, rubrique),
                new ElementDeChronologie.Contenu("Titre " + identifiant, null),
                new ElementDeChronologie.Imputation("inf.essai", Optional.empty(), effet, effet));
    }

    private static ModificationDuDossier modification(RubriqueDuDossier rubrique, String identifiant, Instant le) {
        return new ModificationDuDossier(new ElementDeChronologie.Reference(identifiant, rubrique),
                new ModificationDuDossier.Description("Objet " + identifiant, List.of()), "inf.essai", le);
    }

    @Nested
    @DisplayName("En-tête")
    class EnTete {

        @Test
        @DisplayName("l'usager est nommé : identifiant, nom, prénom et date de naissance exigés")
        void usager() {
            LocalDate naissance = LocalDate.of(1941, 3, 2);
            assertThatThrownBy(() -> new DossierExporte.UsagerExporte(null, "T", "R", naissance))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.UsagerExporte(RITA, null, "R", naissance))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.UsagerExporte(RITA, " ", "R", naissance))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.UsagerExporte(RITA, "T", null, naissance))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.UsagerExporte(RITA, "T", " ", naissance))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.UsagerExporte(RITA, "T", "R", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("l'export porte l'usager, l'établissement, son auteur et sa date")
        void entete() {
            IdentifiantEtablissement ici = new IdentifiantEtablissement("SQ-CN");
            ZonedDateTime maintenant = ENTETE.produitLe();
            assertThatThrownBy(() -> new DossierExporte.EnTete(null, ici, "a", maintenant))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.EnTete(USAGERE, null, "a", maintenant))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.EnTete(USAGERE, ici, null, maintenant))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.EnTete(USAGERE, ici, " ", maintenant))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierExporte.EnTete(USAGERE, ici, "a", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DossierExporte.assembler(null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Assemblage")
    class Assemblage {

        @Test
        @DisplayName("un dossier sans source lue ne contient rien, et dit toujours l'absence des pièces jointes")
        void vide() {
            DossierExporte dossier = DossierExporte.assembler(ENTETE).dossier();
            assertThat(dossier.entete()).isEqualTo(ENTETE);
            assertThat(dossier.incluses()).isEmpty();
            assertThat(dossier.exclues()).containsExactly(RubriqueExclue.PIECES_JOINTES);
        }

        @Test
        @DisplayName("les éléments se rangent par rubrique, dans l'ordre des rubriques, du plus ancien au plus récent")
        void rangement() {
            DossierExporte dossier = DossierExporte.assembler(ENTETE)
                    .chronologieLue(Set.of(RubriqueDuDossier.PROBLEME_DE_SANTE, RubriqueDuDossier.ALLERGIE), List.of(
                            element(RubriqueDuDossier.PROBLEME_DE_SANTE, "p-2", JOUR.plusSeconds(60)),
                            element(RubriqueDuDossier.PROBLEME_DE_SANTE, "p-1", JOUR),
                            element(RubriqueDuDossier.PROBLEME_DE_SANTE, "p-1", JOUR)))
                    .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION),
                            List.of(element(RubriqueDuDossier.NOTE_D_INTERVENTION, "n-1", JOUR)))
                    .dossier();
            assertThat(dossier.incluses()).extracting(DossierExporte.RubriqueExportee::rubrique).containsExactly(
                    RubriqueDuDossier.NOTE_D_INTERVENTION, RubriqueDuDossier.PROBLEME_DE_SANTE,
                    RubriqueDuDossier.ALLERGIE);
            assertThat(dossier.incluses().get(1).elements()).extracting(element -> element.reference().identifiant())
                    .as("ancien d'abord, sans doublon").containsExactly("p-1", "p-2");
            assertThat(dossier.incluses().get(2).elements()).as("rubrique lue, vide").isEmpty();
            assertThat(dossier.incluses().get(2).modifications()).isEmpty();
        }

        @Test
        @DisplayName("l'historique d'une rubrique se joint à ses éléments, du plus ancien au plus récent")
        void historique() {
            DossierExporte dossier = DossierExporte.assembler(ENTETE)
                    .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION),
                            List.of(element(RubriqueDuDossier.NOTE_D_INTERVENTION, "n-1", JOUR)))
                    .historiqueLu(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION, RubriqueDuDossier.FICHE_USAGER),
                            List.of(modification(RubriqueDuDossier.FICHE_USAGER, "2", JOUR.plusSeconds(5)),
                                    modification(RubriqueDuDossier.FICHE_USAGER, "1", JOUR)))
                    .dossier();
            assertThat(dossier.incluses()).extracting(DossierExporte.RubriqueExportee::rubrique)
                    .containsExactly(RubriqueDuDossier.NOTE_D_INTERVENTION, RubriqueDuDossier.FICHE_USAGER);
            assertThat(dossier.incluses().get(0).elements()).hasSize(1);
            assertThat(dossier.incluses().get(0).modifications()).isEmpty();
            assertThat(dossier.incluses().get(1).elements()).isEmpty();
            assertThat(dossier.incluses().get(1).modifications()).extracting(m -> m.reference().identifiant())
                    .containsExactly("1", "2");
        }

        @Test
        @DisplayName("une rubrique exclue l'est entière, même lue par ailleurs; la première raison l'emporte")
        void exclusion() {
            DossierExporte dossier = DossierExporte.assembler(ENTETE)
                    .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION),
                            List.of(element(RubriqueDuDossier.NOTE_D_INTERVENTION, "n-1", JOUR)))
                    .exclure(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), RaisonDExclusion.DROIT_MANQUANT)
                    .exclure(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), RaisonDExclusion.MODULE_INACTIF)
                    .exclure(Set.of(RubriqueDuDossier.DEMANDE_DE_SERVICES), RaisonDExclusion.MODULE_INACTIF)
                    .dossier();
            assertThat(dossier.incluses()).isEmpty();
            assertThat(dossier.exclues()).containsExactly(
                    new RubriqueExclue("NOTE_D_INTERVENTION", "Note d'intervention", RaisonDExclusion.DROIT_MANQUANT),
                    new RubriqueExclue("DEMANDE_DE_SERVICES", "Demande de services", RaisonDExclusion.MODULE_INACTIF),
                    RubriqueExclue.PIECES_JOINTES);
            DossierExporte.Assemblage assemblage = DossierExporte.assembler(ENTETE);
            Set<RubriqueDuDossier> alertes = Set.of(RubriqueDuDossier.ALERTE);
            assertThatThrownBy(() -> assemblage.exclure(alertes, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les listes rendues ne se modifient pas après coup")
        void immuable() {
            DossierExporte dossier = DossierExporte.assembler(ENTETE)
                    .chronologieLue(Set.of(RubriqueDuDossier.ALERTE), List.of()).dossier();
            List<DossierExporte.RubriqueExportee> incluses = dossier.incluses();
            assertThatThrownBy(incluses::clear).isInstanceOf(UnsupportedOperationException.class);
            List<ElementDeChronologie> elements = incluses.getFirst().elements();
            assertThatThrownBy(elements::clear).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("Rubrique exclue et raison")
    class Exclue {

        @Test
        @DisplayName("code, libellé et raison exigés; chaque raison se dit en clair")
        void gardes() {
            assertThatThrownBy(() -> new RubriqueExclue(null, "L", RaisonDExclusion.NON_TENUE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RubriqueExclue(" ", "L", RaisonDExclusion.NON_TENUE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RubriqueExclue("C", null, RaisonDExclusion.NON_TENUE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RubriqueExclue("C", " ", RaisonDExclusion.NON_TENUE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RubriqueExclue("C", "L", null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(RubriqueExclue.PIECES_JOINTES.raison()).isEqualTo(RaisonDExclusion.NON_TENUE);
            assertThat(RaisonDExclusion.DROIT_MANQUANT.libelle()).contains("pas le droit de lire");
            assertThat(RaisonDExclusion.MODULE_INACTIF.libelle()).contains("n'est pas offert");
            assertThat(RaisonDExclusion.NON_TENUE.libelle()).contains("ne tient pas");
        }
    }

    @Nested
    @DisplayName("Archive")
    class Archive {

        private static final String EMPREINTE = "ab".repeat(32);

        @Test
        @DisplayName("nom, contenu et empreinte SHA-256 exigés; les octets se copient à l'entrée et à la sortie")
        void paquet() {
            byte[] octets = {1, 2, 3};
            PaquetDuDossier paquet = new PaquetDuDossier("dossier.zip", octets, EMPREINTE);
            octets[0] = 9;
            assertThat(paquet.octets()).containsExactly(1, 2, 3);
            paquet.octets()[1] = 9;
            assertThat(paquet.octets()).containsExactly(1, 2, 3);
            assertThat(paquet.nomDeFichier()).isEqualTo("dossier.zip");
            assertThat(paquet.empreinte()).isEqualTo(EMPREINTE);
        }

        @Test
        @DisplayName("un paquet sans nom, vide ou à l'empreinte mal formée est refusé")
        void gardes() {
            byte[] octets = {1};
            byte[] vide = {};
            assertThatThrownBy(() -> new PaquetDuDossier(null, octets, EMPREINTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetDuDossier(" ", octets, EMPREINTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetDuDossier("d", null, EMPREINTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetDuDossier("d", vide, EMPREINTE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetDuDossier("d", octets, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetDuDossier("d", octets, "AB".repeat(32)))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
