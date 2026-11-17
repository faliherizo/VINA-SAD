package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Le brouillon de questionnaire, jusqu'à sa publication.
 *
 * <p>Le brouillon est librement modifiable ; la version publiée ne l'est pas. C'est ce qui garantit
 * qu'une réponse déjà donnée reste attachée à la version <em>effectivement présentée</em> à
 * l'usager. Republier ne réécrit jamais le sens d'une réponse passée.
 */
@DisplayName("Brouillon de questionnaire")
class BrouillonQuestionnaireTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-01T09:00:00Z");

    private static Question question(String code) {
        return new Question(code, "Êtes-vous essoufflé au repos ?", null, TypeQuestion.OUI_NON,
                List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non")), true, null);
    }

    private static BrouillonQuestionnaire brouillon() {
        return BrouillonQuestionnaire.creer("MPOC-J", CIUSSS, "Suivi quotidien MPOC",
                "p.tremblay", T0);
    }

    @Nested
    @DisplayName("À la création")
    class Creation {

        @Test
        @DisplayName("il exige un code en majuscules, chiffres et tirets")
        void exigeUnCodeMachinable() {
            /*
             * Le code sert de clé de rapprochement entre versions successives et jeux de réponses ;
             * accepter « suivi mpoc » en ferait une clé sensible à la casse et aux espaces.
             */
            assertThat(brouillon().code()).isEqualTo("MPOC-J");

            for (String invalide : List.of("mpoc-j", "MPOC J", "MPOC_J", "-MPOC", "M", "MPOC!")) {
                assertThatThrownBy(() -> BrouillonQuestionnaire.creer(invalide, CIUSSS, "Titre",
                        "p.tremblay", T0))
                        .as("code refusé : %s", invalide)
                        .isInstanceOf(RegleMetierViolee.class);
            }
        }

        @Test
        @DisplayName("il exige un code, un titre et un établissement")
        void exigeSesIdentifiants() {
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer(null, CIUSSS, "Titre",
                    "p.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer("  ", CIUSSS, "Titre",
                    "p.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer("MPOC-J", CIUSSS, " ",
                    "p.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("titre");
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer("MPOC-J", null, "Titre",
                    "p.tremblay", T0))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("toute modification est imputable à quelqu'un, à un instant")
        void toutEstImputable() {
            /*
             * Un questionnaire clinique modifié par « personne » ne peut pas être expliqué en
             * revue de qualité : l'imputabilité est une exigence, pas une commodité.
             */
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer("MPOC-J", CIUSSS, "Titre",
                    "  ", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer("MPOC-J", CIUSSS, "Titre",
                    null, T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer("MPOC-J", CIUSSS, "Titre",
                    "p.tremblay", null))
                    .isInstanceOf(NullPointerException.class);

            BrouillonQuestionnaire nouveau = brouillon();
            assertThat(nouveau.modifiePar()).isEqualTo("p.tremblay");
            assertThat(nouveau.modifieA()).isEqualTo(T0);
            assertThat(nouveau.etablissement()).isEqualTo(CIUSSS);
            assertThat(nouveau.questions()).isEmpty();
        }

        @Test
        @DisplayName("le titre est débarrassé de ses espaces de bord")
        void leTitreEstEbarbe() {
            BrouillonQuestionnaire elague = BrouillonQuestionnaire.creer("MPOC-J", CIUSSS,
                    "  Suivi quotidien  ", "p.tremblay", T0);

            assertThat(elague.titre()).isEqualTo("Suivi quotidien");
        }
    }

    @Nested
    @DisplayName("Pendant la rédaction")
    class Redaction {

        @Test
        @DisplayName("renommer remplace le titre et refuse le vide")
        void renommer() {
            BrouillonQuestionnaire redige = brouillon();

            redige.renommer("Suivi hebdomadaire MPOC");
            assertThat(redige.titre()).isEqualTo("Suivi hebdomadaire MPOC");

            assertThatThrownBy(() -> redige.renommer(" "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(redige.titre())
                    .as("un renommage refusé laisse le titre intact")
                    .isEqualTo("Suivi hebdomadaire MPOC");
        }

        @Test
        @DisplayName("définir les questions remplace la liste et réenregistre l'auteur")
        void definirLesQuestions() {
            BrouillonQuestionnaire redige = brouillon();
            Instant plusTard = T0.plusSeconds(3600);

            redige.definirLesQuestions(List.of(question("ESSOUFFLEMENT"), question("TOUX")),
                    "m.gagnon", plusTard);

            assertThat(redige.questions()).extracting(Question::code)
                    .containsExactly("ESSOUFFLEMENT", "TOUX");
            assertThat(redige.modifiePar()).isEqualTo("m.gagnon");
            assertThat(redige.modifieA()).isEqualTo(plusTard);

            redige.definirLesQuestions(List.of(question("TOUX")), "m.gagnon", plusTard);
            assertThat(redige.questions())
                    .as("la liste est remplacée, pas complétée")
                    .extracting(Question::code).containsExactly("TOUX");
        }

        @Test
        @DisplayName("deux questions ne partagent pas le même code")
        void refuseDeuxCodesIdentiques() {
            BrouillonQuestionnaire redige = brouillon();

            assertThatThrownBy(() -> redige.definirLesQuestions(
                    List.of(question("TOUX"), question("TOUX")), "m.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("même code");
            assertThat(redige.questions())
                    .as("un refus laisse la liste précédente en place")
                    .isEmpty();
        }

        @Test
        @DisplayName("une liste absente vide le questionnaire sans échouer")
        void listeAbsente() {
            BrouillonQuestionnaire redige = brouillon();
            redige.definirLesQuestions(List.of(question("TOUX")), "m.gagnon", T0);

            redige.definirLesQuestions(null, "m.gagnon", T0);

            assertThat(redige.questions()).isEmpty();
        }

        @Test
        @DisplayName("la liste exposée ne se modifie pas de l'extérieur")
        void laListeExposeeEstFigee() {
            BrouillonQuestionnaire redige = brouillon();
            redige.definirLesQuestions(List.of(question("TOUX")), "m.gagnon", T0);

            assertThatThrownBy(() -> redige.questions().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("À la publication")
    class Publication {

        @Test
        @DisplayName("un questionnaire vide n'est pas publiable")
        void refusePublierUnQuestionnaireVide() {
            /*
             * Publié vide, il apparaîtrait à l'usager comme une tâche du jour qu'il ne pourrait ni
             * remplir ni écarter — un blocage silencieux du parcours quotidien.
             */
            BrouillonQuestionnaire vide = brouillon();

            assertThatThrownBy(() -> vide.publier(1, T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins une question");
        }

        @Test
        @DisplayName("la version publiée est un instantané détaché du brouillon")
        void laVersionPublieeEstDetachee() {
            BrouillonQuestionnaire redige = brouillon();
            redige.definirLesQuestions(List.of(question("ESSOUFFLEMENT")), "m.gagnon", T0);

            VersionQuestionnaire publiee = redige.publier(2, T0.plusSeconds(60));

            redige.renommer("Titre modifié après publication");
            redige.definirLesQuestions(List.of(question("TOUX")), "m.gagnon", T0);

            assertThat(publiee.code()).isEqualTo("MPOC-J");
            assertThat(publiee.numeroVersion()).isEqualTo(2);
            assertThat(publiee.titre()).isEqualTo("Suivi quotidien MPOC");
            assertThat(publiee.questions()).extracting(Question::code)
                    .containsExactly("ESSOUFFLEMENT");
            assertThat(publiee.entreeEnVigueur()).isEqualTo(T0.plusSeconds(60));
        }
    }

    @Test
    @DisplayName("reconstitué, il retrouve ses questions et sa dernière signature")
    void reconstituerRestitueLEtat() {
        BrouillonQuestionnaire recharge = BrouillonQuestionnaire.reconstituer("MPOC-J", CIUSSS,
                "Suivi quotidien MPOC", List.of(question("TOUX")), "m.gagnon",
                T0.plusSeconds(120));

        assertThat(recharge.questions()).extracting(Question::code).containsExactly("TOUX");
        assertThat(recharge.modifiePar()).isEqualTo("m.gagnon");
        assertThat(recharge.modifieA()).isEqualTo(T0.plusSeconds(120));

        BrouillonQuestionnaire sansQuestion = BrouillonQuestionnaire.reconstituer("MPOC-J", CIUSSS,
                "Suivi", null, "m.gagnon", T0);
        assertThat(sansQuestion.questions()).isEmpty();
    }
}
