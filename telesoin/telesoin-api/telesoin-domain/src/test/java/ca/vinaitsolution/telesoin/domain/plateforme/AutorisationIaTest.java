package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Contrat 10.26.02-03 — une autorisation écrite porte les rubriques a) à e), se lit comme la lettre de
 * l'organisme (fin de validité incluse), et ne se modifie que par des décisions ajoutées, jamais
 * rétroactives.
 */
@DisplayName("Autorisation d'utiliser l'IA (FONC-S13, Contrat 10.26)")
class AutorisationIaTest {

    static final LocalDate JANVIER = LocalDate.parse("2027-01-01");
    static final LocalDate MARS = LocalDate.parse("2027-03-01");
    static final LocalDate DECEMBRE = LocalDate.parse("2027-12-31");
    static final TraceDeSaisie SAISIE = new TraceDeSaisie("exploitation", Instant.parse("2027-01-02T15:00:00Z"));

    static RubriquesDeLAutorisationIa rubriques() {
        return new RubriquesDeLAutorisationIa(" Assistant du domicile ", "Questions de l'usager",
                Set.of(CategorieDeRenseignements.RENSEIGNEMENTS_DE_SANTE), "Revue humaine; journal",
                "Aucun", "Québec, parc de l'établissement");
    }

    static AutorisationIa autorisation(LocalDate du, LocalDate au, String conditions) {
        return new AutorisationIa(UUID.randomUUID(), new TermesDeLAutorisationIa(
                new EcritDeLOrganisme(" LET-2027-01 ", JANVIER), new PeriodeDeValidite(du, au), rubriques(),
                conditions), SAISIE, null);
    }

    static DecisionDeLOrganisme decision(NatureDeLaDecisionIa nature, LocalDate effectifDu, String texte) {
        return new DecisionDeLOrganisme(nature, new EcritDeLOrganisme("LET-2027-07", MARS), effectifDu, texte,
                new TraceDeSaisie("exploitation", Instant.parse("2027-03-01T15:00:00Z")));
    }

    @Nested
    @DisplayName("termes")
    class Termes {

        @Test
        @DisplayName("chaque rubrique a) à e) est exigée; les catégories peuvent être vides")
        void rubriquesExigees() {
            assertThat(rubriques().natureEtFinalites()).isEqualTo("Assistant du domicile");
            assertThat(rubriques().categories()).containsExactly(CategorieDeRenseignements.RENSEIGNEMENTS_DE_SANTE);
            assertThat(new RubriquesDeLAutorisationIa("a", "b", null, "c", "d", "e").categories()).isEmpty();
            assertThat(new RubriquesDeLAutorisationIa("a", "b", Set.of(), "c", "d", "e").categories()).isEmpty();
            assertThatThrownBy(() -> new RubriquesDeLAutorisationIa(null, "b", null, "c", "d", "e"))
                    .isInstanceOf(AutorisationIaInvalide.class).hasMessageContaining("a) la nature");
            assertThatThrownBy(() -> new RubriquesDeLAutorisationIa("a", " ", null, "c", "d", "e"))
                    .hasMessageContaining("b) les types");
            assertThatThrownBy(() -> new RubriquesDeLAutorisationIa("a", "b", null, "", "d", "e"))
                    .hasMessageContaining("c) les mesures");
            assertThatThrownBy(() -> new RubriquesDeLAutorisationIa("a", "b", null, "c", null, "e"))
                    .hasMessageContaining("« aucun »");
            assertThatThrownBy(() -> new RubriquesDeLAutorisationIa("a", "b", null, "c", "d", null))
                    .hasMessageContaining("e) le lieu");
            String trop = "x".repeat(RubriquesDeLAutorisationIa.LONGUEUR_MAXIMALE + 1);
            assertThatThrownBy(() -> new RubriquesDeLAutorisationIa("a", "b", null, trop, "d", "e"))
                    .hasMessageContaining("l'écrit de l'organisme fait foi");
            assertThat(new RubriquesDeLAutorisationIa("a", "b", null, trop.substring(1), "d", "e").mesures())
                    .hasSize(RubriquesDeLAutorisationIa.LONGUEUR_MAXIMALE);
            EcritDeLOrganisme ecrit = new EcritDeLOrganisme("LET-1", JANVIER);
            PeriodeDeValidite periode = new PeriodeDeValidite(JANVIER, null);
            assertThatThrownBy(() -> new TermesDeLAutorisationIa(ecrit, periode, rubriques(), trop))
                    .hasMessageContaining("Les conditions");
            assertThatThrownBy(() -> new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT, ecrit, MARS, trop, SAISIE))
                    .hasMessageContaining("Le texte de la décision");
        }

        @Test
        @DisplayName("l'écrit porte référence et date; la période, un début et une fin qui ne le précède pas")
        void ecritEtPeriode() {
            assertThat(new EcritDeLOrganisme(" LET-1 ", JANVIER).reference()).isEqualTo("LET-1");
            assertThat(new EcritDeLOrganisme("R".repeat(200), JANVIER).reference()).hasSize(200);
            assertThatThrownBy(() -> new EcritDeLOrganisme("R".repeat(201), JANVIER))
                    .hasMessageContaining("pas son contenu");
            assertThatThrownBy(() -> new EcritDeLOrganisme(null, JANVIER)).isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new EcritDeLOrganisme(" ", JANVIER)).isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new EcritDeLOrganisme("LET-1", null)).isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new PeriodeDeValidite(null, null)).isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new PeriodeDeValidite(MARS, JANVIER)).hasMessageContaining("ne précède pas");
            assertThat(new PeriodeDeValidite(MARS, MARS).couvre(MARS)).isTrue();
            assertThat(new PeriodeDeValidite(MARS, null).fin()).isEmpty();
            assertThat(new PeriodeDeValidite(MARS, null).couvre(JANVIER)).isFalse();
        }

        @Test
        @DisplayName("la saisie porte son auteur et son instant; les termes, leurs trois parties")
        void saisieEtTermes() {
            assertThatThrownBy(() -> new TraceDeSaisie(null, Instant.EPOCH)).isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new TraceDeSaisie(" ", Instant.EPOCH)).isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new TraceDeSaisie("x", null)).isInstanceOf(AutorisationIaInvalide.class);
            EcritDeLOrganisme ecrit = new EcritDeLOrganisme("LET-1", JANVIER);
            PeriodeDeValidite periode = new PeriodeDeValidite(JANVIER, null);
            assertThatThrownBy(() -> new TermesDeLAutorisationIa(null, periode, rubriques(), null))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new TermesDeLAutorisationIa(ecrit, null, rubriques(), null))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new TermesDeLAutorisationIa(ecrit, periode, null, null))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThat(new TermesDeLAutorisationIa(ecrit, periode, rubriques(), "  ").conditionsInitiales()).isEmpty();
            assertThat(new TermesDeLAutorisationIa(ecrit, periode, rubriques(), " Local ").conditionsInitiales())
                    .contains("Local");
        }

        @Test
        @DisplayName("une autorisation porte identifiant, termes et inscription")
        void autorisationComplete() {
            AutorisationIa modele = autorisation(JANVIER, null, null);
            assertThatThrownBy(() -> new AutorisationIa(null, modele.termes(), SAISIE, List.of()))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new AutorisationIa(UUID.randomUUID(), null, SAISIE, List.of()))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new AutorisationIa(UUID.randomUUID(), modele.termes(), null, List.of()))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThat(modele.inscription()).isEqualTo(SAISIE);
            assertThat(modele.identifiant()).isNotNull();
        }
    }

    @Nested
    @DisplayName("état dans le temps")
    class Etat {

        @Test
        @DisplayName("à venir, en vigueur jusqu'au dernier jour inclus, puis expirée")
        void periode() {
            AutorisationIa autorisation = autorisation(MARS, DECEMBRE, null);
            assertThat(autorisation.etatLe(JANVIER)).isEqualTo(EtatDeLAutorisationIa.A_VENIR);
            assertThat(autorisation.etatLe(MARS)).isEqualTo(EtatDeLAutorisationIa.EN_VIGUEUR);
            assertThat(autorisation.etatLe(DECEMBRE)).isEqualTo(EtatDeLAutorisationIa.EN_VIGUEUR);
            assertThat(autorisation.etatLe(DECEMBRE.plusDays(1))).isEqualTo(EtatDeLAutorisationIa.EXPIREE);
            assertThat(autorisation.estEnVigueurLe(JANVIER)).isFalse();
        }

        @Test
        @DisplayName("retirée à la date d'effet du retrait, pas avant")
        void retrait() {
            AutorisationIa retiree = autorisation(JANVIER, null, null)
                    .decider(decision(NatureDeLaDecisionIa.RETRAIT, MARS.plusDays(10), "Risque jugé"), MARS);
            assertThat(retiree.etatLe(MARS)).isEqualTo(EtatDeLAutorisationIa.EN_VIGUEUR);
            assertThat(retiree.etatLe(MARS.plusDays(10))).isEqualTo(EtatDeLAutorisationIa.RETIREE);
            assertThat(retiree.retrait()).isPresent();
        }

        @Test
        @DisplayName("les conditions s'additionnent à mesure que les restrictions prennent effet")
        void conditions() {
            AutorisationIa autorisation = autorisation(JANVIER, null, "Moteur local seulement")
                    .decider(decision(NatureDeLaDecisionIa.RESTRICTION, MARS.plusDays(5), "Pas de proches"), MARS);
            assertThat(autorisation.conditionsLe(MARS)).containsExactly("Moteur local seulement");
            assertThat(autorisation.conditionsLe(MARS.plusDays(5)))
                    .containsExactly("Moteur local seulement", "Pas de proches");
            assertThat(autorisation(JANVIER, null, null).conditionsLe(MARS)).isEmpty();
            assertThat(autorisation.decisions()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("décisions de l'organisme (10.26.03)")
    class Decisions {

        @Test
        @DisplayName("une décision porte nature, écrit, date, saisie et un texte qui dit quoi")
        void decisionComplete() {
            EcritDeLOrganisme ecrit = new EcritDeLOrganisme("LET-2", MARS);
            TraceDeSaisie saisie = SAISIE;
            assertThatThrownBy(() -> new DecisionDeLOrganisme(null, ecrit, MARS, "x", saisie))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT, null, MARS, "x", saisie))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT, ecrit, null, "x", saisie))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT, ecrit, MARS, "x", null))
                    .isInstanceOf(AutorisationIaInvalide.class);
            assertThatThrownBy(() -> new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT, ecrit, MARS, " ", saisie))
                    .hasMessageContaining("motif");
            assertThatThrownBy(() -> new DecisionDeLOrganisme(NatureDeLaDecisionIa.RESTRICTION, ecrit, MARS, null,
                    saisie)).hasMessageContaining("conditions");
            assertThat(new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT, ecrit, MARS, " motif ", saisie).texte())
                    .isEqualTo("motif");
        }

        @Test
        @DisplayName("refuse le rétroactif, toute décision après un retrait, et au-delà de l'expiration")
        void refus() {
            AutorisationIa autorisation = autorisation(JANVIER, DECEMBRE, null);
            assertThatThrownBy(() -> autorisation.decider(decision(NatureDeLaDecisionIa.RETRAIT, JANVIER, "m"), MARS))
                    .isInstanceOf(AutorisationIaInvalide.class).hasMessageContaining("rétroactivement");
            assertThatThrownBy(() -> autorisation.decider(
                    decision(NatureDeLaDecisionIa.RESTRICTION, DECEMBRE.plusDays(1), "c"), MARS))
                    .hasMessageContaining("expiré");
            AutorisationIa retiree = autorisation.decider(decision(NatureDeLaDecisionIa.RETRAIT, MARS, "m"), MARS);
            assertThatThrownBy(() -> retiree.decider(decision(NatureDeLaDecisionIa.RESTRICTION, MARS, "c"), MARS))
                    .hasMessageContaining("déjà retirée");
            assertThat(autorisation.decider(decision(NatureDeLaDecisionIa.RESTRICTION, DECEMBRE, "c"), MARS)
                    .decisions()).hasSize(1);
        }

        @Test
        @DisplayName("les décisions se lisent dans l'ordre de leur prise d'effet")
        void ordre() {
            DecisionDeLOrganisme tardive = decision(NatureDeLaDecisionIa.RESTRICTION, DECEMBRE, "tard");
            DecisionDeLOrganisme hative = decision(NatureDeLaDecisionIa.RESTRICTION, MARS, "tôt");
            AutorisationIa autorisation = new AutorisationIa(UUID.randomUUID(),
                    autorisation(JANVIER, null, null).termes(), SAISIE, List.of(tardive, hative));
            assertThat(autorisation.decisions()).containsExactly(hative, tardive);
            DecisionDeLOrganisme memeJourPlusTard = new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT,
                    new EcritDeLOrganisme("LET-9", MARS), MARS, "retrait",
                    new TraceDeSaisie("exploitation", Instant.parse("2027-03-09T00:00:00Z")));
            AutorisationIa memeJour = new AutorisationIa(UUID.randomUUID(),
                    autorisation(JANVIER, null, null).termes(), SAISIE, List.of(memeJourPlusTard, hative));
            assertThat(memeJour.decisions()).containsExactly(hative, memeJourPlusTard);
            assertThat(memeJour.retrait()).contains(memeJourPlusTard);
            assertThat(memeJour.conditionsLe(MARS)).containsExactly("tôt");
            assertThat(EnumSet.allOf(NatureDeLaDecisionIa.class)).hasSize(2);
        }
    }

    @Test
    @DisplayName("un système d'IA déclare clé, module et moteur; ses libellés se déduisent de sa clé")
    void systemeDIa() {
        SystemeDIa systeme = new SystemeDIa("assistant", new CleDeModule("ia-assistance"), "Règles locales", false);
        assertThat(systeme.cleFinalite()).isEqualTo("ia.systeme.assistant.finalite");
        assertThat(systeme.cleSources()).isEqualTo("ia.systeme.assistant.sources");
        CleDeModule module = new CleDeModule("ia-assistance");
        assertThatThrownBy(() -> new SystemeDIa(null, module, "m", false)).isInstanceOf(AutorisationIaInvalide.class);
        assertThatThrownBy(() -> new SystemeDIa(" ", module, "m", false)).isInstanceOf(AutorisationIaInvalide.class);
        assertThatThrownBy(() -> new SystemeDIa("a", null, "m", false)).isInstanceOf(AutorisationIaInvalide.class);
        assertThatThrownBy(() -> new SystemeDIa("a", module, null, false)).isInstanceOf(AutorisationIaInvalide.class);
        assertThatThrownBy(() -> new SystemeDIa("a", module, " ", false)).isInstanceOf(AutorisationIaInvalide.class);
        assertThatThrownBy(() -> new SystemeDIa("a", module, "m", false, null))
                .isInstanceOf(AutorisationIaInvalide.class);
        assertThat(systeme.assujettissement()).isEqualTo(AssujettissementALAutorisationIa.PAR_SON_MODULE);
    }

    @Test
    @DisplayName("ADR-0020 : un modèle est soumis quel que soit son module; des règles ne le sont jamais")
    void assujettissement() {
        CleDeModule dossier = new CleDeModule("dossier-sante");
        SystemeDIa parUnModele = new SystemeDIa("interpretation", dossier, "Modèle m", true,
                AssujettissementALAutorisationIa.selonSonMoteur(true));
        SystemeDIa parDesRegles = new SystemeDIa("interpretation", dossier, "Règles locales", false,
                AssujettissementALAutorisationIa.selonSonMoteur(false));
        SystemeDIa parSonModule = new SystemeDIa("assistant", new CleDeModule("ia-assistance"), "m", false);

        assertThat(parUnModele.assujettissement()).isEqualTo(AssujettissementALAutorisationIa.PAR_SON_MOTEUR);
        assertThat(parUnModele.estSoumisALAutorisation(false)).as("module ordinaire, moteur appris").isTrue();
        assertThat(parUnModele.estSoumisALAutorisation(true)).isTrue();
        assertThat(parDesRegles.assujettissement())
                .isEqualTo(AssujettissementALAutorisationIa.AUCUN_REGLES_DETERMINISTES);
        assertThat(parDesRegles.estSoumisALAutorisation(false)).isFalse();
        assertThat(parDesRegles.estSoumisALAutorisation(true)).as("des règles ne sont pas de l'IA").isFalse();
        assertThat(parSonModule.estSoumisALAutorisation(true)).isTrue();
        assertThat(parSonModule.estSoumisALAutorisation(false)).isFalse();
    }
}
