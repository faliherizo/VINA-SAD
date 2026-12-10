package ca.vinaitsolution.telesoin.domain.dictionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 11.4 du Devis (ADR-0034) : définitions, unités, validité et correspondances datées. */
@DisplayName("Dictionnaire des interventions et des services (critère 11.4)")
class DictionnaireDesInterventionsTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final LocalDate JANVIER = LocalDate.of(2026, 1, 1);
    private static final LocalDate JUILLET = LocalDate.of(2026, 7, 1);
    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("CISSS-TEST");
    private static final IdentifiantValeur VALEUR = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur I_CLSC = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur LOCALE = new IdentifiantValeur(UUID.randomUUID());

    private static EntreeDuDictionnaire.Definition definition() {
        return new EntreeDuDictionnaire.Definition(" Visite d'une infirmière au domicile. ", null, 45,
                PeriodeDeValidite.depuis(JANVIER));
    }

    private static EntreeDuDictionnaire entree() {
        return EntreeDuDictionnaire.nouvelle(UUID.randomUUID(), ETABLISSEMENT, "service-offert", VALEUR, definition(),
                "admin", MAINTENANT);
    }

    private static Correspondance correspondance(IdentifiantValeur nomenclature, String code, LocalDate du,
                                                 LocalDate au) {
        return new Correspondance(UUID.randomUUID(), nomenclature, code, null, new PeriodeDeValidite(du, au),
                "admin", MAINTENANT);
    }

    @Nested
    @DisplayName("Période de validité")
    class Validite {

        @Test
        @DisplayName("du premier jour inclus au dernier exclu, ouverte tant qu'elle n'a pas de fin")
        void couverture() {
            PeriodeDeValidite semestre = new PeriodeDeValidite(JANVIER, JUILLET);

            assertThat(semestre.couvre(JANVIER)).isTrue();
            assertThat(semestre.couvre(JUILLET.minusDays(1))).isTrue();
            assertThat(semestre.couvre(JUILLET)).isFalse();
            assertThat(semestre.couvre(JANVIER.minusDays(1))).isFalse();
            assertThat(PeriodeDeValidite.depuis(JANVIER).couvre(LocalDate.of(2099, 1, 1))).isTrue();
            assertThat(semestre.fin()).contains(JUILLET);
            assertThat(PeriodeDeValidite.depuis(JANVIER).fin()).isEmpty();
        }

        @Test
        @DisplayName("deux périodes se chevauchent si elles ont un jour en commun")
        void chevauchement() {
            PeriodeDeValidite semestre = new PeriodeDeValidite(JANVIER, JUILLET);

            assertThat(semestre.chevauche(PeriodeDeValidite.depuis(JUILLET))).isFalse();
            assertThat(PeriodeDeValidite.depuis(JUILLET).chevauche(semestre)).isFalse();
            assertThat(semestre.chevauche(PeriodeDeValidite.depuis(JUILLET.minusDays(1)))).isTrue();
            assertThat(PeriodeDeValidite.depuis(JANVIER).chevauche(PeriodeDeValidite.depuis(JUILLET))).isTrue();
            assertThat(semestre.chevauche(new PeriodeDeValidite(JANVIER.minusDays(10), JANVIER))).isFalse();
            assertThat(semestre.chevauche(new PeriodeDeValidite(JANVIER.plusMonths(2), JUILLET.plusMonths(1)))).isTrue();
        }

        @Test
        @DisplayName("se ferme à une date, jamais plus tard que sa fin, jamais à son premier jour")
        void fermeture() {
            assertThat(PeriodeDeValidite.depuis(JANVIER).fermerLe(JUILLET).au()).isEqualTo(JUILLET);
            assertThat(new PeriodeDeValidite(JANVIER, JUILLET).fermerLe(JUILLET.minusDays(1)).au())
                    .isEqualTo(JUILLET.minusDays(1));
            assertThatThrownBy(() -> new PeriodeDeValidite(JANVIER, JUILLET).fermerLe(JUILLET))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà close");
            assertThatThrownBy(() -> PeriodeDeValidite.depuis(JANVIER).fermerLe(JANVIER))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("a un premier jour, et une fin qui le suit")
        void invariants() {
            assertThatThrownBy(() -> new PeriodeDeValidite(null, JUILLET)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PeriodeDeValidite(JUILLET, JANVIER)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Fiche")
    class Fiche {

        @Test
        @DisplayName("complète une valeur d'un des deux référentiels documentés")
        void nouvelle() {
            EntreeDuDictionnaire entree = entree();

            assertThat(entree.definition().texte()).isEqualTo("Visite d'une infirmière au domicile.");
            assertThat(entree.definition().uniteEventuelle()).isEmpty();
            assertThat(entree.correspondances()).isEmpty();
            assertThat(EntreeDuDictionnaire.TYPES_DOCUMENTES).containsExactly("type-d-intervention", "service-offert");
            assertThatThrownBy(() -> EntreeDuDictionnaire.nouvelle(UUID.randomUUID(), ETABLISSEMENT, "programme",
                    VALEUR, definition(), "admin", MAINTENANT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("programme");
        }

        @Test
        @DisplayName("une définition a un texte d'au plus 2000 caractères, une durée de 1 à 1440 minutes, une validité")
        void definitionInvalide() {
            PeriodeDeValidite validite = PeriodeDeValidite.depuis(JANVIER);
            IdentifiantValeur unite = new IdentifiantValeur(UUID.randomUUID());
            assertThat(new EntreeDuDictionnaire.Definition("D", unite, null, validite).uniteEventuelle()).contains(unite);
            assertThat(new EntreeDuDictionnaire.Definition("D", null, 1440, validite).dureeNormeeMinutes()).isEqualTo(1440);
            assertThatThrownBy(() -> new EntreeDuDictionnaire.Definition(null, null, null, validite))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire.Definition(" ", null, null, validite))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire.Definition("x".repeat(2001), null, null, validite))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire.Definition("D", null, 0, validite))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire.Definition("D", null, 1441, validite))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire.Definition("D", null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige son identifiant, son établissement, sa valeur, sa définition et son dernier auteur")
        void invariants() {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new EntreeDuDictionnaire(null, ETABLISSEMENT, "service-offert", VALEUR,
                    definition(), null, "a", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire(id, null, "service-offert", VALEUR, definition(), null,
                    "a", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire(id, ETABLISSEMENT, "service-offert", null, definition(),
                    null, "a", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire(id, ETABLISSEMENT, "service-offert", VALEUR, null, null,
                    "a", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire(id, ETABLISSEMENT, "service-offert", VALEUR, definition(),
                    null, null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire(id, ETABLISSEMENT, "service-offert", VALEUR, definition(),
                    null, " ", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDuDictionnaire(id, ETABLISSEMENT, "service-offert", VALEUR, definition(),
                    null, "a", null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se redéfinit sans perdre ses correspondances, et date son dernier auteur")
        void redefinition() {
            EntreeDuDictionnaire avecCode = entree().ajouter(correspondance(I_CLSC, "C-1", JANVIER, null));
            EntreeDuDictionnaire.Definition nouvelle = new EntreeDuDictionnaire.Definition("Autre", null, null,
                    PeriodeDeValidite.depuis(JUILLET));

            EntreeDuDictionnaire redefinie = avecCode.definir(nouvelle, "admin2", MAINTENANT.plusSeconds(1));

            assertThat(redefinie.definition()).isEqualTo(nouvelle);
            assertThat(redefinie.correspondances()).hasSize(1);
            assertThat(redefinie.modifieePar()).isEqualTo("admin2");
        }
    }

    @Nested
    @DisplayName("Correspondances")
    class Correspondances {

        @Test
        @DisplayName("une valeur a un code par nomenclature à un moment donné, et plusieurs nomenclatures à la fois")
        void plusieursNomenclatures() {
            EntreeDuDictionnaire entree = entree()
                    .ajouter(correspondance(I_CLSC, "C-1", JANVIER, JUILLET))
                    .ajouter(correspondance(I_CLSC, "C-2", JUILLET, null))
                    .ajouter(correspondance(LOCALE, "L-9", JANVIER, null));

            assertThat(entree.enVigueurLe(JANVIER)).extracting(Correspondance::code).containsExactly("C-1", "L-9");
            assertThat(entree.enVigueurLe(JUILLET)).extracting(Correspondance::code).containsExactly("C-2", "L-9");
        }

        @Test
        @DisplayName("refuse une correspondance qui en chevauche une autre de la même nomenclature, ou qui existe déjà")
        void chevauchement() {
            Correspondance premiere = correspondance(I_CLSC, "C-1", JANVIER, null);
            EntreeDuDictionnaire entree = entree().ajouter(premiere);

            assertThatThrownBy(() -> entree.ajouter(correspondance(I_CLSC, "C-2", JUILLET, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("C-1");
            assertThatThrownBy(() -> entree.ajouter(premiere)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("existe déjà");
        }

        @Test
        @DisplayName("se ferme à une date, reste lisible pour le passé, et laisse place à la suivante")
        void fermeture() {
            Correspondance ancienne = correspondance(I_CLSC, "C-1", JANVIER, null);
            Correspondance autre = correspondance(LOCALE, "L-9", JANVIER, null);
            EntreeDuDictionnaire fermee = entree().ajouter(ancienne).ajouter(autre)
                    .fermer(ancienne.identifiant(), JUILLET, "admin2", MAINTENANT);

            assertThat(fermee.correspondances()).filteredOn(c -> c.identifiant().equals(ancienne.identifiant()))
                    .singleElement().satisfies(c -> assertThat(c.validite().au()).isEqualTo(JUILLET));
            assertThat(fermee.enVigueurLe(JANVIER)).hasSize(2);
            assertThat(fermee.ajouter(correspondance(I_CLSC, "C-2", JUILLET, null)).enVigueurLe(JUILLET))
                    .extracting(Correspondance::code).containsExactly("L-9", "C-2");
            assertThatThrownBy(() -> fermee.fermer(UUID.randomUUID(), JUILLET, "a", MAINTENANT))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("saisie par erreur, se retire le jour même : ne vaut aucun jour, ne chevauche plus, reste lisible")
        void retraitLeJourMeme() {
            Correspondance erronee = correspondance(I_CLSC, "C-ERR", JUILLET, null);
            Correspondance autre = correspondance(LOCALE, "L-9", JANVIER, null);
            EntreeDuDictionnaire retiree = entree().ajouter(erronee).ajouter(autre)
                    .retirer(erronee.identifiant(), JUILLET, "admin2", MAINTENANT);

            Correspondance lue = retiree.correspondances().stream()
                    .filter(c -> c.identifiant().equals(erronee.identifiant())).findFirst().orElseThrow();
            assertThat(lue.estRetiree()).isTrue();
            assertThat(lue.retrait()).isEqualTo(new Correspondance.Retrait("admin2", MAINTENANT));
            assertThat(lue.validite()).as("la période ne change pas").isEqualTo(erronee.validite());
            assertThat(lue.couvre(JUILLET)).isFalse();
            assertThat(autre.estRetiree()).isFalse();
            Correspondance memePeriode = correspondance(I_CLSC, "C-1", JUILLET, null);
            assertThat(memePeriode.chevauche(lue)).as("une active ne chevauche pas une retirée").isFalse();
            assertThat(lue.chevauche(memePeriode)).isFalse();
            assertThat(memePeriode.chevauche(erronee)).isTrue();
            assertThat(retiree.enVigueurLe(JUILLET)).extracting(Correspondance::code).containsExactly("L-9");
            assertThat(retiree.ajouter(correspondance(I_CLSC, "C-1", JUILLET, null)).enVigueurLe(JUILLET))
                    .as("la nomenclature reçoit le bon code dès aujourd'hui")
                    .extracting(Correspondance::code).containsExactly("L-9", "C-1");
        }

        @Test
        @DisplayName("une correspondance à venir se retire aussi; une retirée ne chevauche pas la nouvelle venue")
        void retraitAVenir() {
            Correspondance aVenir = correspondance(I_CLSC, "C-1", JUILLET.plusDays(10), null);
            EntreeDuDictionnaire retiree = entree().ajouter(aVenir)
                    .retirer(aVenir.identifiant(), JUILLET, "admin2", MAINTENANT);

            assertThat(retiree.ajouter(correspondance(I_CLSC, "C-2", JUILLET, null)).enVigueurLe(JUILLET.plusDays(20)))
                    .extracting(Correspondance::code).containsExactly("C-2");
        }

        @Test
        @DisplayName("refuse de retirer celle qui a déjà valu, une déjà retirée, ou de fermer une retirée")
        void retraitRefuse() {
            Correspondance ancienne = correspondance(I_CLSC, "C-1", JANVIER, null);
            EntreeDuDictionnaire entree = entree().ajouter(ancienne);

            assertThatThrownBy(() -> entree.retirer(ancienne.identifiant(), JUILLET, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("fermez-le plutôt")
                    .hasMessageContaining("2026-01-01");
            EntreeDuDictionnaire retiree = entree.retirer(ancienne.identifiant(), JANVIER, "a", MAINTENANT);
            assertThatThrownBy(() -> retiree.retirer(ancienne.identifiant(), JANVIER, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà retiré");
            assertThatThrownBy(() -> retiree.fermer(ancienne.identifiant(), JUILLET, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà retiré");
            assertThatThrownBy(() -> entree.retirer(UUID.randomUUID(), JANVIER, "a", MAINTENANT))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> new Correspondance.Retrait(null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance.Retrait(" ", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance.Retrait("a", null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("porte un code de 1 à 60 caractères, un libellé facultatif d'au plus 200, sa validité et son auteur")
        void invariants() {
            UUID id = UUID.randomUUID();
            PeriodeDeValidite validite = PeriodeDeValidite.depuis(JANVIER);
            Correspondance lue = new Correspondance(id, I_CLSC, " C-1 ", " Libellé ", validite, "a", MAINTENANT);
            assertThat(lue.code()).isEqualTo("C-1");
            assertThat(lue.libelle()).isEqualTo("Libellé");
            assertThat(new Correspondance(id, I_CLSC, "C", " ", validite, "a", MAINTENANT).libelle()).isNull();
            assertThatThrownBy(() -> new Correspondance(null, I_CLSC, "C", null, validite, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, null, "C", null, validite, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, "C", null, null, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, null, null, validite, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, " ", null, validite, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, "x".repeat(61), null, validite, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, "C", "x".repeat(201), validite, "a", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, "C", null, validite, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, "C", null, validite, " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Correspondance(id, I_CLSC, "C", null, validite, "a", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
