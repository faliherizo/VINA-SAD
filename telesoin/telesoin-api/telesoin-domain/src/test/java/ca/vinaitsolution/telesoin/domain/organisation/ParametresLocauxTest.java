package ca.vinaitsolution.telesoin.domain.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.ParametresDuModule;
import ca.vinaitsolution.telesoin.domain.plateforme.SchemaDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 1.3 du Devis (ADR-0024) — un paramètre vaut, en un lieu, ce que l'unité en dit, sinon son
 * territoire, sinon l'établissement, sinon le défaut du module; à chaque niveau, la dernière valeur
 * dont la date d'effet précède le jour lu.
 *
 * <p>Les lieux sont ceux de la mise en contexte du Devis (Santé Québec Gaspésie) : la Baie-des-Chaleurs
 * compte deux équipes, le Rocher-Percé une seule.
 */
@DisplayName("Paramètres par territoire et par unité (critère 1.3)")
class ParametresLocauxTest {

    private static final CleDeModule USAGER = new CleDeModule("usager");
    private static final String CIBLE = "chargeDeCasCibleParIntervenant";
    private static final String SEUIL = "seuilEtablissement";
    private static final SchemaDeConfiguration SCHEMA = new SchemaDeConfiguration(List.of(
            ChampDeConfiguration.entier(CIBLE, 0, 500, 0), ChampDeConfiguration.entier(SEUIL, 1, 9, 3)));
    private static final LocalDate JANVIER = LocalDate.of(2027, 1, 1);
    private static final LocalDate MARS = LocalDate.of(2027, 3, 1);
    private static final LocalDate AVRIL = LocalDate.of(2027, 4, 1);
    private static final Instant SAISIE = Instant.parse("2026-12-01T12:00:00Z");
    private static final Localisation BAIE = Localisation.duTerritoire("baie-des-chaleurs");
    private static final Localisation UNITE_BAIE_1 = new Localisation("BAIE-DES-CHALEURS",
            Optional.of("unite-baie-1"));
    private static final Localisation UNITE_ROCHER_1 = new Localisation("ROCHER-PERCE", Optional.of("UNITE-ROCHER-1"));

    private final List<ValeurDeParametre> etablissement = new ArrayList<>();
    private final List<SurchargeDeParametre> surcharges = new ArrayList<>();

    private ParametresLocaux locaux() {
        return new ParametresLocaux(new ParametresDuModule(USAGER, SCHEMA, etablissement), Set.of(CIBLE), surcharges);
    }

    private void etablissement(String valeur, LocalDate du) {
        etablissement.add(new ValeurDeParametre(USAGER, CIBLE, valeur, du, "admin", SAISIE));
    }

    private void surcharge(CibleDeSurcharge cible, String valeur, LocalDate du, Instant saisie) {
        surcharges.add(new SurchargeDeParametre(cible, USAGER, CIBLE, Optional.ofNullable(valeur), du, "admin", saisie));
    }

    private ValeurResolue cible(LocalDate jour, Localisation lieu) {
        return locaux().resoudre(jour, lieu).getFirst();
    }

    @Nested
    @DisplayName("Résolution : unité, puis territoire, puis établissement, puis défaut")
    class Resolution {

        @Test
        @DisplayName("sans rien de fixé, le défaut du module vaut partout")
        void defaut() {
            assertThat(cible(MARS, UNITE_BAIE_1)).isEqualTo(new ValeurResolue(CIBLE, "0", ValeurResolue.DEFAUT, ""));
            assertThat(locaux().deLEtablissementLe(MARS)).containsExactly(
                    new ValeurResolue(CIBLE, "0", ValeurResolue.DEFAUT, ""));
        }

        @Test
        @DisplayName("la valeur de l'établissement l'emporte sur le défaut")
        void etablissementSurDefaut() {
            etablissement("40", JANVIER);

            assertThat(cible(MARS, BAIE)).isEqualTo(new ValeurResolue(CIBLE, "40", ValeurResolue.ETABLISSEMENT, ""));
            assertThat(locaux().deLEtablissementLe(MARS).getFirst().valeur()).isEqualTo("40");
        }

        @Test
        @DisplayName("le territoire l'emporte sur l'établissement, pour ses unités aussi")
        void territoireSurEtablissement() {
            etablissement("40", JANVIER);
            surcharge(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"), "30", JANVIER, SAISIE);

            assertThat(cible(MARS, BAIE)).isEqualTo(new ValeurResolue(CIBLE, "30", "TERRITOIRE", "BAIE-DES-CHALEURS"));
            assertThat(cible(MARS, UNITE_BAIE_1).valeur()).isEqualTo("30");
            assertThat(cible(MARS, UNITE_ROCHER_1).valeur()).as("un autre territoire hérite de l'établissement")
                    .isEqualTo("40");
        }

        @Test
        @DisplayName("l'unité l'emporte sur son territoire, sans toucher à ses voisines")
        void uniteSurTerritoire() {
            surcharge(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"), "30", JANVIER, SAISIE);
            surcharge(CibleDeSurcharge.unite("UNITE-BAIE-1"), "22", JANVIER, SAISIE);

            assertThat(cible(MARS, UNITE_BAIE_1)).isEqualTo(new ValeurResolue(CIBLE, "22", "UNITE", "UNITE-BAIE-1"));
            assertThat(cible(MARS, new Localisation("BAIE-DES-CHALEURS", Optional.of("UNITE-BAIE-2"))).valeur())
                    .isEqualTo("30");
        }

        @Test
        @DisplayName("chaque paramètre se résout pour lui-même : la surcharge d'un autre ne le touche pas")
        void cleParCle() {
            etablissement.add(new ValeurDeParametre(USAGER, SEUIL, "7", JANVIER, "admin", SAISIE));
            surcharges.add(new SurchargeDeParametre(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"), USAGER, SEUIL,
                    Optional.of("8"), JANVIER, "admin", SAISIE));
            ParametresLocaux deuxCles = new ParametresLocaux(new ParametresDuModule(USAGER, SCHEMA, etablissement),
                    Set.of(CIBLE, SEUIL), surcharges);

            assertThat(deuxCles.resoudre(MARS, BAIE)).containsExactly(
                    new ValeurResolue(CIBLE, "0", ValeurResolue.DEFAUT, ""),
                    new ValeurResolue(SEUIL, "8", "TERRITOIRE", "BAIE-DES-CHALEURS"));
        }

        @Test
        @DisplayName("un paramètre qui n'est pas surchargeable vaut celui de l'établissement, quel que soit le lieu")
        void nonLocalisable() {
            etablissement.add(new ValeurDeParametre(USAGER, SEUIL, "7", JANVIER, "admin", SAISIE));
            surcharge(CibleDeSurcharge.unite("UNITE-BAIE-1"), "22", JANVIER, SAISIE);

            assertThat(locaux().enVigueurLe(MARS, UNITE_BAIE_1).valeurs())
                    .containsEntry(CIBLE, "22").containsEntry(SEUIL, "7");
            assertThat(locaux().resoudre(MARS, UNITE_BAIE_1)).extracting(ValeurResolue::cle).containsExactly(CIBLE);
        }
    }

    @Nested
    @DisplayName("Dates d'effet et historique")
    class DatesDEffet {

        @Test
        @DisplayName("une surcharge ne s'applique pas avant sa date : le passé garde sa valeur")
        void pasAvantSaDate() {
            etablissement("40", JANVIER);
            surcharge(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"), "30", AVRIL, SAISIE);

            assertThat(cible(MARS, BAIE).valeur()).isEqualTo("40");
            assertThat(cible(AVRIL, BAIE).valeur()).isEqualTo("30");
        }

        @Test
        @DisplayName("à date égale, la saisie la plus récente l'emporte; l'ordre d'arrivée n'y fait rien")
        void saisieLaPlusRecente() {
            surcharge(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"), "35", JANVIER, SAISIE.plusSeconds(60));
            surcharge(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"), "30", JANVIER, SAISIE);

            assertThat(cible(MARS, BAIE).valeur()).isEqualTo("35");
            assertThat(locaux().historique(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS")))
                    .extracting(SurchargeDeParametre::saisieA).containsExactly(SAISIE, SAISIE.plusSeconds(60));
        }

        @Test
        @DisplayName("revenir à la valeur héritée rend la main au niveau supérieur à partir de sa date")
        void retourALHeritage() {
            etablissement("40", JANVIER);
            surcharge(CibleDeSurcharge.unite("UNITE-BAIE-1"), "22", JANVIER, SAISIE);
            surcharge(CibleDeSurcharge.unite("UNITE-BAIE-1"), null, AVRIL, SAISIE);

            assertThat(cible(MARS, UNITE_BAIE_1).valeur()).isEqualTo("22");
            assertThat(cible(AVRIL, UNITE_BAIE_1)).isEqualTo(new ValeurResolue(CIBLE, "40", ValeurResolue.ETABLISSEMENT, ""));
            assertThat(locaux().historique(CibleDeSurcharge.unite("UNITE-BAIE-1")).getLast().estUnRetourALHeritage())
                    .isTrue();
        }

        @Test
        @DisplayName("une valeur d'établissement future ne vaut pas encore")
        void etablissementFutur() {
            etablissement("40", AVRIL);

            assertThat(cible(MARS, BAIE).niveau()).isEqualTo(ValeurResolue.DEFAUT);
        }

        @Test
        @DisplayName("les surcharges d'un autre module sont ignorées")
        void autreModule() {
            surcharges.add(new SurchargeDeParametre(CibleDeSurcharge.territoire("BAIE-DES-CHALEURS"),
                    new CleDeModule("plateforme"), CIBLE, Optional.of("99"), JANVIER, "admin", SAISIE));

            assertThat(cible(MARS, BAIE).valeur()).isEqualTo("0");
        }
    }

    @Nested
    @DisplayName("Fixer une surcharge")
    class Surcharger {

        @Test
        @DisplayName("valide la valeur par le schéma et date à aujourd'hui par défaut")
        void valideEtDate() {
            SurchargeDeParametre fixee = locaux().surcharger(CibleDeSurcharge.territoire("ROCHER-PERCE"), CIBLE, " 025 ",
                    null, MARS, "admin", SAISIE);

            assertThat(fixee).isEqualTo(new SurchargeDeParametre(CibleDeSurcharge.territoire("ROCHER-PERCE"), USAGER,
                    CIBLE, Optional.of("25"), MARS, "admin", SAISIE));
        }

        @Test
        @DisplayName("une valeur vide demande le retour à la valeur héritée")
        void videRendLaMain() {
            assertThat(locaux().surcharger(CibleDeSurcharge.unite("UNITE-ROCHER-1"), CIBLE, " ", AVRIL, MARS, "admin",
                    SAISIE).estUnRetourALHeritage()).isTrue();
            assertThat(locaux().surcharger(CibleDeSurcharge.unite("UNITE-ROCHER-1"), CIBLE, null, AVRIL, MARS, "admin",
                    SAISIE).valeur()).isEmpty();
        }

        @Test
        @DisplayName("refuse un paramètre qui vaut pour tout l'établissement, une date passée, une valeur hors bornes")
        void refus() {
            CibleDeSurcharge territoire = CibleDeSurcharge.territoire("ROCHER-PERCE");

            assertThatThrownBy(() -> locaux().surcharger(territoire, SEUIL, "5", MARS, MARS, "admin", SAISIE))
                    .isInstanceOf(ConfigurationInvalide.class).hasMessageContaining("tout l'établissement");
            assertThatThrownBy(() -> locaux().surcharger(territoire, CIBLE, "5", JANVIER, MARS, "admin", SAISIE))
                    .isInstanceOf(ConfigurationInvalide.class).hasMessageContaining("rétroactivement");
            assertThatThrownBy(() -> locaux().surcharger(territoire, CIBLE, "501", MARS, MARS, "admin", SAISIE))
                    .isInstanceOf(ConfigurationInvalide.class);
        }

        @Test
        @DisplayName("un paramètre déclaré surchargeable doit exister au schéma du module")
        void localisableInconnu() {
            assertThatThrownBy(() -> new ParametresLocaux(new ParametresDuModule(USAGER, SCHEMA, List.of()),
                    Set.of("inconnu"), List.of()))
                    .isInstanceOf(ConfigurationInvalide.class).hasMessageContaining("inconnu");
            assertThat(locaux().localisables()).containsExactly(CIBLE);
            assertThat(locaux().deLEtablissement().module()).isEqualTo(USAGER);
        }
    }

    @Nested
    @DisplayName("Lieux et cibles")
    class Lieux {

        @Test
        @DisplayName("une cible est un territoire ou une unité, nommé; son code est normalisé")
        void cible() {
            assertThat(CibleDeSurcharge.unite(" clsc-1 ")).isEqualTo(new CibleDeSurcharge("UNITE", "CLSC-1"));
            assertThat(CibleDeSurcharge.unite("A").estUneUnite()).isTrue();
            assertThat(CibleDeSurcharge.territoire("A").estUneUnite()).isFalse();
            assertThatThrownBy(() -> new CibleDeSurcharge("EQUIPE", "A")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CibleDeSurcharge(null, "A")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CibleDeSurcharge.territoire(" ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CibleDeSurcharge.territoire(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un lieu se lit toujours dans un territoire; l'unité porte le sien")
        void localisation() {
            PointDeService unite = new PointDeService("unite-baie-1", IdentifiantEtablissement.capitaleNationale(),
                    "baie-des-chaleurs", "Unité Baie-des-Chaleurs 1", null);

            assertThat(Localisation.deLUnite(unite)).isEqualTo(UNITE_BAIE_1);
            assertThat(new Localisation("t", null).codeUnite()).isEmpty();
            assertThatThrownBy(() -> Localisation.duTerritoire(" ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Localisation.duTerritoire(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une surcharge porte tout ce qui la date et l'attribue")
        void surchargeComplete() {
            CibleDeSurcharge cible = CibleDeSurcharge.unite("A");
            Optional<String> valeur = Optional.of("1");
            assertThatThrownBy(() -> new SurchargeDeParametre(null, USAGER, CIBLE, valeur, MARS, "a", SAISIE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SurchargeDeParametre(cible, null, CIBLE, valeur, MARS, "a", SAISIE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SurchargeDeParametre(cible, USAGER, null, valeur, MARS, "a", SAISIE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SurchargeDeParametre(cible, USAGER, CIBLE, null, MARS, "a", SAISIE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SurchargeDeParametre(cible, USAGER, CIBLE, valeur, null, "a", SAISIE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SurchargeDeParametre(cible, USAGER, CIBLE, valeur, MARS, null, SAISIE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SurchargeDeParametre(cible, USAGER, CIBLE, valeur, MARS, "a", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
