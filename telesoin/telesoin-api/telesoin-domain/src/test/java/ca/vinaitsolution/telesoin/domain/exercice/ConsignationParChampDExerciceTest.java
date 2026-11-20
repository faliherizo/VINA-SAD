package ca.vinaitsolution.telesoin.domain.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 4.1 et 4.7 (ADR-0039) : champs d'exercice, règles de consignation, motif de correction. */
@DisplayName("Consignation par champ d'exercice")
class ConsignationParChampDExerciceTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantValeur INFIRMIERE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur TRAVAIL_SOCIAL = new IdentifiantValeur(UUID.randomUUID());
    private static final SignatureDeVersion ADMIN =
            new SignatureDeVersion("admin.essai", Instant.parse("2026-11-19T12:00:00Z"));
    private static final String VISITE = UUID.randomUUID().toString();

    private static RegleDeConsignation reservee(boolean motifExige, IdentifiantValeur... champs) {
        return new RegleDeConsignation(ICI, NatureDeConsignation.TYPE_DE_NOTE, VISITE, Set.of(champs), motifExige,
                Optional.of(ADMIN));
    }

    private static MouvementDExercice mouvement(IdentifiantValeur champ, boolean attribution) {
        return new MouvementDExercice(ICI, "ts.essai", champ, attribution, ADMIN);
    }

    @Nested
    @DisplayName("Règle de consignation")
    class Regles {

        @Test
        @DisplayName("par défaut : ouverte à tous, motif exigé, sans définition")
        void parDefaut() {
            RegleDeConsignation regle = RegleDeConsignation.parDefaut(ICI, NatureDeConsignation.FICHE_DE_FORMULAIRE,
                    "  GRILLE-CHUTE ");

            assertThat(regle.estParDefaut()).isTrue();
            assertThat(regle.reference()).isEqualTo("GRILLE-CHUTE");
            assertThat(regle.motifDeCorrectionExige()).isTrue();
            assertThat(regle.estOuverteA(ChampsDExercice.aucun())).isTrue();
            assertThatCode(() -> regle.exigerOuverteA(ChampsDExercice.aucun())).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("restreinte : ouverte au champ autorisé, refusée aux autres et à qui n'en a aucun")
        void restreinte() {
            RegleDeConsignation regle = reservee(true, INFIRMIERE);

            assertThat(regle.estParDefaut()).isFalse();
            assertThat(regle.estOuverteA(new ChampsDExercice(Set.of(INFIRMIERE, TRAVAIL_SOCIAL)))).isTrue();
            assertThat(regle.estOuverteA(new ChampsDExercice(Set.of(TRAVAIL_SOCIAL)))).isFalse();
            assertThatThrownBy(() -> regle.exigerOuverteA(new ChampsDExercice(Set.of(TRAVAIL_SOCIAL))))
                    .isInstanceOf(ChampDExerciceNonAutorise.class).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("champ d'exercice");
            assertThatThrownBy(() -> regle.exigerOuverteA(ChampsDExercice.aucun()))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
        }

        @Test
        @DisplayName("motif exigé : refusé vide ou blanc, retenu sans espaces superflus, borné à 512 caractères")
        void motifExige() {
            RegleDeConsignation regle = reservee(true);

            assertThatThrownBy(() -> regle.motif(null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> regle.motif("   ")).isInstanceOf(RegleMetierViolee.class);
            assertThat(regle.motif("  Erreur de saisie ").texte()).contains("Erreur de saisie");
            assertThat(regle.motif("m".repeat(512)).texte()).hasValueSatisfying(texte -> assertThat(texte).hasSize(512));
            assertThatThrownBy(() -> regle.motif("m".repeat(513))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("512");
        }

        @Test
        @DisplayName("motif facultatif : absent s'il n'est pas saisi, retenu s'il l'est, toujours borné")
        void motifFacultatif() {
            RegleDeConsignation regle = reservee(false);

            assertThat(regle.motif(null).texte()).isEmpty();
            assertThat(regle.motif("  ").texte()).isEmpty();
            assertThat(regle.motif(" Précision ").texte()).contains("Précision");
            assertThatThrownBy(() -> regle.motif("m".repeat(513))).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une règle sans établissement, sans nature, sans référence ou trop large")
        void invariantes() {
            assertThatThrownBy(() -> new RegleDeConsignation(null, NatureDeConsignation.TYPE_DE_NOTE, VISITE, Set.of(),
                    true, Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeConsignation(ICI, null, VISITE, Set.of(), true, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            for (String reference : new String[] {null, "  ", "R".repeat(65)}) {
                assertThatThrownBy(() -> new RegleDeConsignation(ICI, NatureDeConsignation.TYPE_DE_NOTE, reference,
                        Set.of(), true, Optional.empty())).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("64");
            }
            Set<IdentifiantValeur> trop = new HashSet<>();
            for (int i = 0; i < 41; i++) {
                trop.add(new IdentifiantValeur(UUID.randomUUID()));
            }
            assertThatThrownBy(() -> new RegleDeConsignation(ICI, NatureDeConsignation.TYPE_DE_NOTE, VISITE, trop, true,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("40");
            RegleDeConsignation sansChamps = new RegleDeConsignation(ICI, NatureDeConsignation.TYPE_DE_NOTE, VISITE,
                    null, false, null);
            assertThat(sansChamps.champsAutorises()).isEmpty();
            assertThat(sansChamps.definition()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Champs d'exercice d'un compte")
    class Champs {

        @Test
        @DisplayName("se rejouent depuis le registre : attribution, attribution, retrait")
        void rejouer() {
            ChampsDExercice champs = ChampsDExercice.rejouer(List.of(mouvement(INFIRMIERE, true),
                    mouvement(TRAVAIL_SOCIAL, true), mouvement(INFIRMIERE, false)));

            assertThat(champs.valeurs()).containsExactly(TRAVAIL_SOCIAL);
            assertThat(champs.contient(TRAVAIL_SOCIAL)).isTrue();
            assertThat(champs.contient(INFIRMIERE)).isFalse();
            assertThat(new ChampsDExercice(null).valeurs()).isEmpty();
        }

        @Test
        @DisplayName("un mouvement porte établissement, compte, champ et signature")
        void mouvementInvalide() {
            assertThat(new MouvementDExercice(ICI, "  inf.essai ", INFIRMIERE, true, ADMIN).compte())
                    .isEqualTo("inf.essai");
            assertThatThrownBy(() -> new MouvementDExercice(null, "c", INFIRMIERE, true, ADMIN))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MouvementDExercice(ICI, "c", null, true, ADMIN))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MouvementDExercice(ICI, "c", INFIRMIERE, true, null))
                    .isInstanceOf(RegleMetierViolee.class);
            for (String compte : new String[] {null, " ", "c".repeat(129)}) {
                assertThatThrownBy(() -> new MouvementDExercice(ICI, compte, INFIRMIERE, true, ADMIN))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("compte");
            }
        }
    }
}
