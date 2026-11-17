package ca.vinaitsolution.telesoin.domain.protocole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Le brouillon de protocole, jusqu'à sa publication.
 *
 * <p>Le brouillon refuse les incohérences qu'une version publiée rendrait invisibles : une règle
 * portant sur un paramètre qui n'est pas mesuré, ou observant un questionnaire que le protocole ne
 * présente pas, ne se déclencherait jamais. Publiée, elle donnerait l'illusion d'une surveillance
 * en place — le pire des défauts, puisque rien ne le signale.
 */
@DisplayName("Brouillon de protocole")
class BrouillonProtocoleTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-01T09:00:00Z");

    private static ParametreSuivi suivi(Parametre parametre) {
        return new ParametreSuivi(parametre, Duration.ofHours(24), Duration.ofHours(4),
                Seuil.auMoins(92));
    }

    private static RegleAlerte.HorsSeuil horsSeuil(String code, Parametre parametre) {
        return new RegleAlerte.HorsSeuil(code, parametre, NiveauAlerte.URGENTE);
    }

    private static BrouillonProtocole brouillon() {
        return BrouillonProtocole.creer("MPOC-STD", CIUSSS, "Suivi MPOC standard",
                "p.tremblay", T0);
    }

    @Nested
    @DisplayName("À la création")
    class Creation {

        @Test
        @DisplayName("il exige un code machinable et un libellé")
        void exigeCodeEtLibelle() {
            BrouillonProtocole nouveau = brouillon();
            assertThat(nouveau.code()).isEqualTo("MPOC-STD");
            assertThat(nouveau.libelle()).isEqualTo("Suivi MPOC standard");
            assertThat(nouveau.etablissement()).isEqualTo(CIUSSS);
            assertThat(nouveau.modifiePar()).isEqualTo("p.tremblay");
            assertThat(nouveau.modifieA()).isEqualTo(T0);
            assertThat(nouveau.parametres()).isEmpty();
            assertThat(nouveau.regles()).isEmpty();
            assertThat(nouveau.questionnaires()).isEmpty();

            for (String invalide : List.of("mpoc-std", "MPOC STD", "MPOC_STD", "-MPOC", "M")) {
                assertThatThrownBy(() -> BrouillonProtocole.creer(invalide, CIUSSS, "Libellé",
                        "p.tremblay", T0))
                        .as("code refusé : %s", invalide)
                        .isInstanceOf(RegleMetierViolee.class);
            }
            assertThatThrownBy(() -> BrouillonProtocole.creer(" ", CIUSSS, "Libellé",
                    "p.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> BrouillonProtocole.creer("MPOC-STD", CIUSSS, "  ",
                    "p.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
            assertThatThrownBy(() -> BrouillonProtocole.creer("MPOC-STD", null, "Libellé",
                    "p.tremblay", T0))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("toute modification est imputable à un auteur identifié")
        void toutEstImputable() {
            assertThatThrownBy(() -> BrouillonProtocole.creer("MPOC-STD", CIUSSS, "Libellé",
                    " ", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifié");
            assertThatThrownBy(() -> BrouillonProtocole.creer("MPOC-STD", CIUSSS, "Libellé",
                    null, T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifié");
        }

        @Test
        @DisplayName("le libellé est débarrassé de ses espaces de bord")
        void libelleEbarbe() {
            assertThat(BrouillonProtocole.creer("MPOC-STD", CIUSSS, "  Suivi MPOC  ",
                    "p.tremblay", T0).libelle()).isEqualTo("Suivi MPOC");
        }
    }

    @Nested
    @DisplayName("Les paramètres suivis")
    class Parametres {

        @Test
        @DisplayName("la liste est remplacée, jamais complétée")
        void listeRemplacee() {
            /*
             * Retirer un paramètre du protocole est une décision clinique ; si l'appel ajoutait au
             * lieu de remplacer, le paramètre retiré continuerait d'être exigé de l'usager.
             */
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(
                    List.of(suivi(Parametre.SATURATION_OXYGENE), suivi(Parametre.POIDS)),
                    "m.gagnon", T0);
            assertThat(redige.parametres()).hasSize(2);

            Instant plusTard = T0.plusSeconds(3600);
            redige.definirLesParametres(List.of(suivi(Parametre.POIDS)), "m.gagnon", plusTard);

            assertThat(redige.parametres()).extracting(ParametreSuivi::parametre)
                    .containsExactly(Parametre.POIDS);
            assertThat(redige.modifieA()).isEqualTo(plusTard);
            assertThat(redige.modifiePar()).isEqualTo("m.gagnon");
        }

        @Test
        @DisplayName("un même paramètre n'est suivi qu'une fois")
        void refuseUnParametreEnDouble() {
            BrouillonProtocole redige = brouillon();

            assertThatThrownBy(() -> redige.definirLesParametres(
                    List.of(suivi(Parametre.POIDS), suivi(Parametre.POIDS)), "m.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("qu'une fois");
            assertThat(redige.parametres()).isEmpty();
        }

        @Test
        @DisplayName("une liste absente vide la liste des paramètres")
        void listeAbsente() {
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(List.of(suivi(Parametre.POIDS)), "m.gagnon", T0);

            redige.definirLesParametres(null, "m.gagnon", T0);

            assertThat(redige.parametres()).isEmpty();
        }

        @Test
        @DisplayName("les listes exposées ne se modifient pas de l'extérieur")
        void listesFigees() {
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(List.of(suivi(Parametre.POIDS)), "m.gagnon", T0);
            redige.definirLesRegles(List.of(horsSeuil("POIDS-HAUT", Parametre.POIDS)),
                    "m.gagnon", T0);
            redige.rattacherUnQuestionnaire("MPOC-J", "m.gagnon", T0);

            assertThatThrownBy(() -> redige.parametres().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> redige.regles().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> redige.questionnaires().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("Les règles d'alerte")
    class Regles {

        @Test
        @DisplayName("la liste est remplacée, jamais complétée")
        void listeRemplacee() {
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(
                    List.of(suivi(Parametre.SATURATION_OXYGENE), suivi(Parametre.POIDS)),
                    "m.gagnon", T0);
            redige.definirLesRegles(
                    List.of(horsSeuil("SPO2-BAS", Parametre.SATURATION_OXYGENE),
                            horsSeuil("POIDS-HAUT", Parametre.POIDS)), "m.gagnon", T0);

            redige.definirLesRegles(List.of(horsSeuil("POIDS-HAUT", Parametre.POIDS)),
                    "m.gagnon", T0);

            assertThat(redige.regles()).extracting(RegleAlerte::code)
                    .containsExactly("POIDS-HAUT");
        }

        @Test
        @DisplayName("une règle porte sur un paramètre effectivement suivi")
        void refuseUneRegleSurUnParametreNonSuivi() {
            /*
             * Publiée, elle ne se déclencherait jamais faute de mesure à observer : le protocole
             * annoncerait une surveillance qui n'existe pas.
             */
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(List.of(suivi(Parametre.POIDS)), "m.gagnon", T0);

            assertThatThrownBy(() -> redige.definirLesRegles(
                    List.of(horsSeuil("SPO2-BAS", Parametre.SATURATION_OXYGENE)), "m.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'est pas suivi");
            assertThat(redige.regles()).isEmpty();
        }

        @Test
        @DisplayName("deux règles ne partagent pas le même code")
        void refuseDeuxCodesIdentiques() {
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(List.of(suivi(Parametre.POIDS)), "m.gagnon", T0);

            assertThatThrownBy(() -> redige.definirLesRegles(
                    List.of(horsSeuil("POIDS-HAUT", Parametre.POIDS),
                            horsSeuil("POIDS-HAUT", Parametre.POIDS)), "m.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("même code");
        }

        @Test
        @DisplayName("une règle sur questionnaire exige que ce questionnaire soit rattaché")
        void refuseUneRegleSurUnQuestionnaireNonRattache() {
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(List.of(suivi(Parametre.SATURATION_OXYGENE)),
                    "m.gagnon", T0);
            RegleAlerte surReponse = new RegleAlerte.ReponseAuQuestionnaire("EXACERBATION",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE, "MPOC-J", "ESSOUFFLEMENT",
                    Set.of("BEAUCOUP_PLUS"), Duration.ofHours(24), false);

            assertThatThrownBy(() -> redige.definirLesRegles(List.of(surReponse), "m.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne présente pas");

            redige.rattacherUnQuestionnaire("MPOC-J", "m.gagnon", T0);
            redige.definirLesRegles(List.of(surReponse), "m.gagnon", T0);

            assertThat(redige.regles()).hasSize(1);
        }

        @Test
        @DisplayName("une liste absente vide les règles")
        void listeAbsente() {
            BrouillonProtocole redige = brouillon();
            redige.definirLesParametres(List.of(suivi(Parametre.POIDS)), "m.gagnon", T0);
            redige.definirLesRegles(List.of(horsSeuil("POIDS-HAUT", Parametre.POIDS)),
                    "m.gagnon", T0);

            redige.definirLesRegles(null, "m.gagnon", T0);

            assertThat(redige.regles()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Les questionnaires rattachés")
    class Questionnaires {

        @Test
        @DisplayName("un rattachement est idempotent et horodaté")
        void rattachementIdempotent() {
            BrouillonProtocole redige = brouillon();
            Instant plusTard = T0.plusSeconds(3600);

            redige.rattacherUnQuestionnaire("MPOC-J", "m.gagnon", T0);
            redige.rattacherUnQuestionnaire("MPOC-J", "m.gagnon", plusTard);

            assertThat(redige.questionnaires())
                    .as("le rattacher deux fois le présenterait deux fois à l'usager")
                    .containsExactly("MPOC-J");
            assertThat(redige.modifieA()).isEqualTo(plusTard);
        }

        @Test
        @DisplayName("un code de questionnaire vide est refusé")
        void refuseUnCodeVide() {
            BrouillonProtocole redige = brouillon();

            assertThatThrownBy(() -> redige.rattacherUnQuestionnaire(" ", "m.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> redige.rattacherUnQuestionnaire(null, "m.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(redige.questionnaires()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Publication et rechargement")
    class PublicationEtRechargement {

        @Test
        @DisplayName("un protocole sans paramètre n'est pas publiable")
        void refusePublierSansParametre() {
            /*
             * Publié, il n'attendrait aucune mesure : l'usager serait inscrit à un suivi qui ne
             * lui demande jamais rien, et personne ne s'en apercevrait avant l'évaluation.
             */
            BrouillonProtocole vide = brouillon();

            assertThatThrownBy(vide::exigerPubliable)
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins un paramètre");

            vide.definirLesParametres(List.of(suivi(Parametre.POIDS)), "m.gagnon", T0);
            vide.exigerPubliable();
        }

        @Test
        @DisplayName("renommer refuse le vide et laisse le libellé intact")
        void renommer() {
            BrouillonProtocole redige = brouillon();

            redige.renommer("Suivi MPOC intensif");
            assertThat(redige.libelle()).isEqualTo("Suivi MPOC intensif");

            assertThatThrownBy(() -> redige.renommer(" "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(redige.libelle()).isEqualTo("Suivi MPOC intensif");
        }

        @Test
        @DisplayName("reconstitué, il retrouve paramètres, règles, questionnaires et signature")
        void reconstituerRestitueLEtat() {
            BrouillonProtocole recharge = BrouillonProtocole.reconstituer("MPOC-STD", CIUSSS,
                    "Suivi MPOC standard", List.of(suivi(Parametre.POIDS)),
                    List.of(horsSeuil("POIDS-HAUT", Parametre.POIDS)), List.of("MPOC-J"),
                    "m.gagnon", T0.plusSeconds(120));

            assertThat(recharge.parametres()).extracting(ParametreSuivi::parametre)
                    .containsExactly(Parametre.POIDS);
            assertThat(recharge.regles()).extracting(RegleAlerte::code)
                    .containsExactly("POIDS-HAUT");
            assertThat(recharge.questionnaires()).containsExactly("MPOC-J");
            assertThat(recharge.modifiePar()).isEqualTo("m.gagnon");
            assertThat(recharge.modifieA()).isEqualTo(T0.plusSeconds(120));
        }

        @Test
        @DisplayName("reconstitué sans listes, il repart vide plutôt que d'échouer")
        void reconstituerSansListes() {
            BrouillonProtocole recharge = BrouillonProtocole.reconstituer("MPOC-STD", CIUSSS,
                    "Suivi MPOC standard", null, null, null, "m.gagnon", T0);

            assertThat(recharge.parametres()).isEmpty();
            assertThat(recharge.regles()).isEmpty();
            assertThat(recharge.questionnaires()).isEmpty();
        }
    }
}
