package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Valeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Moteur de formulaires enrichi (lot A3, critères 4.3 et 4.9 du Devis, ADR-0032) : types ajoutés,
 * propriétés du champ, sections, validations croisées, applicabilité et compatibilité mobile.
 */
@DisplayName("Formulaires enrichis")
class FormulaireEnrichiTest {

    private static final List<Choix> AB = List.of(new Choix("A", "A"), new Choix("B", "B"));

    static Question question(String code, TypeQuestion type, ProprietesDuChamp proprietes) {
        return new Question(code, code, null, type, type.exigeDesChoix() ? AB : List.of(), false, null, proprietes);
    }

    static VersionQuestionnaire version(Destination destination, List<Question> questions, List<Section> sections,
                                        List<ValidationCroisee> validations, Applicabilite applicabilite) {
        return new VersionQuestionnaire("F", 1, "Formulaire", questions, List.of(), Instant.EPOCH, destination,
                sections, validations, applicabilite);
    }

    @Nested
    @DisplayName("Types de question ajoutés")
    class Types {

        @Test
        @DisplayName("la date, le choix multiple et le calcul ne sont pas rendus par le mobile")
        void mobile() {
            assertThat(List.of(TypeQuestion.values())).filteredOn(TypeQuestion::estRenduParLeMobile)
                    .containsExactly(TypeQuestion.OUI_NON, TypeQuestion.ECHELLE, TypeQuestion.CHOIX_UNIQUE,
                            TypeQuestion.NUMERIQUE, TypeQuestion.TEXTE);
            assertThat(TypeQuestion.CHOIX_MULTIPLE.exigeDesChoix()).isTrue();
            assertThat(TypeQuestion.CALCUL.exigeDesChoix()).isFalse();
        }

        @Test
        @DisplayName("une date se reçoit au format AAAA-MM-JJ et doit exister")
        void date() {
            Question date = question("D", TypeQuestion.DATE, null);

            assertThat(date.accepte("2026-11-19")).isTrue();
            assertThat(date.accepte(" 2024-02-29 ")).isTrue();
            assertThat(date.accepte("2026-02-29")).isFalse();
            assertThat(date.accepte("19/11/2026")).isFalse();
            assertThat(date.valeurDe("2026-11-19")).isEqualTo(new Valeur.Jour(LocalDate.of(2026, 11, 19).toEpochDay()));
        }

        @Test
        @DisplayName("un choix multiple reçoit des codes offerts, sans répétition")
        void choixMultiple() {
            Question multiple = question("M", TypeQuestion.CHOIX_MULTIPLE, null);

            assertThat(multiple.accepte("A,B")).isTrue();
            assertThat(multiple.accepte("A")).isTrue();
            assertThat(multiple.accepte("A,A")).isFalse();
            assertThat(multiple.accepte("A,C")).isFalse();
            assertThat(multiple.accepte(" , ")).isFalse();
            assertThat(multiple.valeurDe("A, B").decrire()).isEqualTo("liste:[texte:A,texte:B]");
        }

        @Test
        @DisplayName("une valeur calculée accepte tout : le serveur la recalcule")
        void calcul() {
            Question calcul = question("C", TypeQuestion.CALCUL,
                    new ProprietesDuChamp(null, null, Expression.analyser("1 + 1"), null));

            assertThat(calcul.accepte("n'importe quoi")).isTrue();
            assertThat(calcul.estRendueParLeMobile()).isFalse();
        }

        @Test
        @DisplayName("lit chaque réponse dans le langage d'expressions selon son type")
        void valeurs() {
            assertThat(question("N", TypeQuestion.NUMERIQUE, null).valeurDe("2,5")).isEqualTo(Valeur.nombre(2.5));
            assertThat(question("O", TypeQuestion.OUI_NON, null).valeurDe("oui")).isEqualTo(Valeur.VRAI);
            assertThat(question("O", TypeQuestion.OUI_NON, null).valeurDe("NON")).isEqualTo(Valeur.FAUX);
            assertThat(question("O", TypeQuestion.OUI_NON, null).valeurDe("peut-être")).isEqualTo(Valeur.NUL);
            assertThat(question("T", TypeQuestion.TEXTE, null).valeurDe(" libre ")).isEqualTo(new Valeur.Texte("libre"));
            assertThat(question("T", TypeQuestion.TEXTE, null).valeurDe(null)).isEqualTo(Valeur.NUL);
            assertThat(question("T", TypeQuestion.TEXTE, null).valeurDe("  ")).isEqualTo(Valeur.NUL);
        }
    }

    @Nested
    @DisplayName("Propriétés du champ")
    class Proprietes {

        @Test
        @DisplayName("une question sans propriété reste celle du moteur d'origine")
        void aucune() {
            Question origine = Question.ouiNon("Q", "Q ?", true);

            assertThat(origine.proprietes()).isSameAs(ProprietesDuChamp.AUCUNE);
            assertThat(origine.estRendueParLeMobile()).isTrue();
            assertThat(origine.section()).isEmpty();
            assertThat(new Question("Q", "Q", null, TypeQuestion.TEXTE, null, false, null, null).proprietes())
                    .isEqualTo(ProprietesDuChamp.AUCUNE);
        }

        @Test
        @DisplayName("normalise les codes de section et de source, et analyse les expressions saisies")
        void normalisation() {
            ProprietesDuChamp proprietes = ProprietesDuChamp.depuis(" plaies ", "A > 1", " ", " sante.allergies ");

            assertThat(proprietes.section()).isEqualTo("PLAIES");
            assertThat(proprietes.source()).isEqualTo("SANTE.ALLERGIES");
            assertThat(proprietes.afficherSiEventuel()).contains(Expression.analyser("A > 1"));
            assertThat(proprietes.calculEventuel()).isEmpty();
            assertThat(proprietes.sectionEventuelle()).contains("PLAIES");
            assertThat(proprietes.sourceEventuelle()).contains("SANTE.ALLERGIES");
            assertThat(proprietes.estVide()).isFalse();
            assertThat(ProprietesDuChamp.depuis(null, null, "1", null).calculEventuel()).isPresent();
            assertThat(ProprietesDuChamp.depuis("", null, null, "").estVide()).isTrue();
            assertThat(ProprietesDuChamp.depuis(null, "vrai", null, null).estVide()).isFalse();
            assertThat(ProprietesDuChamp.depuis(null, null, "1", null).estVide()).isFalse();
            assertThat(ProprietesDuChamp.depuis(null, null, null, "S").estVide()).isFalse();
        }

        @Test
        @DisplayName("refuse un code de section ou de source qui n'en est pas un")
        void codesInvalides() {
            assertThatThrownBy(() -> new ProprietesDuChamp("section 1", null, null, null))
                    .hasMessageContaining("Le code de section");
            assertThatThrownBy(() -> new ProprietesDuChamp(null, null, null, "dossier/allergies"))
                    .hasMessageContaining("n'est pas un code de source");
        }

        @Test
        @DisplayName("le calcul est réservé à la valeur calculée, qui ne se saisit pas")
        void calculReserve() {
            ProprietesDuChamp calcul = new ProprietesDuChamp(null, null, Expression.analyser("1"), null);

            assertThatThrownBy(() -> question("N", TypeQuestion.NUMERIQUE, calcul))
                    .hasMessageContaining("seule une question de type « Valeur calculée » en porte");
            assertThatThrownBy(() -> question("C", TypeQuestion.CALCUL, ProprietesDuChamp.AUCUNE))
                    .hasMessageContaining("l'expression est obligatoire");
            assertThatThrownBy(() -> new Question("C", "C", null, TypeQuestion.CALCUL, List.of(), true, null, calcul))
                    .hasMessageContaining("ne se saisit pas");
            assertThatThrownBy(() -> new Question("C", "C", null, TypeQuestion.CALCUL, AB, false, null, calcul))
                    .hasMessageContaining("ne se saisit pas");
            assertThatThrownBy(() -> question("C", TypeQuestion.CALCUL,
                    new ProprietesDuChamp(null, null, Expression.analyser("1"), "SANTE.ALLERGIES")))
                    .hasMessageContaining("ne se saisit pas");
        }

        @Test
        @DisplayName("une question n'a qu'une condition d'affichage, simple ou exprimée")
        void uneSeuleCondition() {
            ProprietesDuChamp exprimee = ProprietesDuChamp.depuis(null, "A = 'OUI'", null, null);
            Question avecExpression = question("Q", TypeQuestion.TEXTE, exprimee);

            assertThatThrownBy(() -> avecExpression.conditionnee(ConditionAffichage.siLaReponseEst("A", "OUI")))
                    .hasMessageContaining("deux conditions d'affichage");
            Question conditionnee = question("Q", TypeQuestion.TEXTE, ProprietesDuChamp.depuis("S", null, null, null))
                    .conditionnee(ConditionAffichage.siLaReponseEst("A", "OUI"));
            assertThat(conditionnee.section()).contains("S");
            assertThat(conditionnee.avec(ProprietesDuChamp.AUCUNE).section()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Sections, validations croisées et applicabilité")
    class Elements {

        @Test
        @DisplayName("une section a un code, un intitulé borné, et des occurrences bornées si elle se répète")
        void section() {
            assertThat(Section.simple("s", " Identité ")).isEqualTo(new Section("S", "Identité", false, 1));
            assertThat(new Section("S", "Identité", false, 9).maximum()).isOne();
            assertThat(Section.repetable("S", "Plaies", 50).maximum()).isEqualTo(Section.MAXIMUM_ABSOLU);
            assertThatThrownBy(() -> new Section(null, "x", false, 1)).hasMessageContaining("Le code d'une section");
            assertThatThrownBy(() -> new Section("a b", "x", false, 1)).hasMessageContaining("Le code d'une section");
            assertThatThrownBy(() -> Section.simple("S", " ")).hasMessageContaining("a un intitulé");
            assertThatThrownBy(() -> Section.simple("S", null)).hasMessageContaining("a un intitulé");
            assertThatThrownBy(() -> Section.simple("S", "x".repeat(201))).hasMessageContaining("200 caractères");
            assertThatThrownBy(() -> Section.repetable("S", "x", 0)).hasMessageContaining("de 1 à 50");
            assertThatThrownBy(() -> Section.repetable("S", "x", 51)).hasMessageContaining("de 1 à 50");
        }

        @Test
        @DisplayName("une validation croisée a un code, une expression, un message borné et une question")
        void validation() {
            Expression vraie = Expression.analyser("vrai");
            assertThat(new ValidationCroisee(" v-1 ", vraie, " Corrigez. ", " Q ")).isEqualTo(
                    new ValidationCroisee("V-1", vraie, "Corrigez.", "Q"));
            assertThatThrownBy(() -> new ValidationCroisee(null, vraie, "m", "Q")).hasMessageContaining("Le code");
            assertThatThrownBy(() -> new ValidationCroisee("v 1", vraie, "m", "Q")).hasMessageContaining("Le code");
            assertThatThrownBy(() -> new ValidationCroisee("V", null, "m", "Q")).hasMessageContaining("une expression");
            assertThatThrownBy(() -> new ValidationCroisee("V", vraie, null, "Q")).hasMessageContaining("quoi corriger");
            assertThatThrownBy(() -> new ValidationCroisee("V", vraie, " ", "Q")).hasMessageContaining("quoi corriger");
            assertThatThrownBy(() -> new ValidationCroisee("V", vraie, "m".repeat(301), "Q"))
                    .hasMessageContaining("300 caractères");
            assertThatThrownBy(() -> new ValidationCroisee("V", vraie, "m", null)).hasMessageContaining("la question");
            assertThatThrownBy(() -> new ValidationCroisee("V", vraie, "m", " ")).hasMessageContaining("la question");
        }

        @Test
        @DisplayName("une dimension vide ne restreint rien, une dimension renseignée exige une valeur connue")
        void applicabilite() {
            Applicabilite regle = new Applicabilite(Set.of(" INF ", ""), null, Set.of("SAD"), Set.of(),
                    Set.of("T1"), Set.of("DOMICILE"));
            SituationDeSaisie conforme = new SituationDeSaisie(Optional.of("INF"), Set.of("ROLE"), Set.of("SAD", "X"),
                    Set.of(), Optional.of("T1"), Optional.of("DOMICILE"));

            assertThat(regle.professions()).containsExactly("INF");
            assertThat(regle.estUniverselle()).isFalse();
            assertThat(Applicabilite.UNIVERSELLE.estUniverselle()).isTrue();
            assertThat(regle.estApplicableA(conforme)).isTrue();
            assertThat(regle.motifsDeNonApplicabilite(SituationDeSaisie.inconnue())).containsExactly(
                    "profession hors de : INF", "service hors de : SAD", "territoire hors de : T1",
                    "contexte d'intervention hors de : DOMICILE");
            assertThat(new Applicabilite(null, Set.of("R"), null, Set.of("P"), null, null)
                    .motifsDeNonApplicabilite(conforme)).containsExactly("rôle hors de : R", "programme hors de : P");
            assertThat(regle.dimensions()).containsOnlyKeys("professions", "roles", "services", "programmes",
                    "territoires", "contextes");
        }

        @Test
        @DisplayName("une règle d'applicabilité borne ses codes et leur nombre")
        void bornesDeLApplicabilite() {
            Set<String> trop = new HashSet<>(IntStream.range(0, 51).mapToObj(rang -> "C" + rang).toList());
            Set<String> avecNul = new HashSet<>();
            avecNul.add(null);

            assertThatThrownBy(() -> new Applicabilite(Set.of("x".repeat(65)), null, null, null, null, null))
                    .hasMessageContaining("64 caractères");
            assertThatThrownBy(() -> new Applicabilite(null, null, null, null, trop, null))
                    .hasMessageContaining("au plus 50 territoires");
            assertThat(new Applicabilite(avecNul, null, null, null, null, null).estUniverselle()).isTrue();
        }

        @Test
        @DisplayName("une situation sans dimension vaut une situation inconnue")
        void situation() {
            assertThat(new SituationDeSaisie(null, null, null, null, null, null)).isEqualTo(SituationDeSaisie.inconnue());
        }
    }

    @Nested
    @DisplayName("Structure d'une version")
    class Structure {

        private final Question texte = question("T", TypeQuestion.TEXTE, null);

        @Test
        @DisplayName("refuse deux sections de même code, une section inconnue et une section en pointillé")
        void sections() {
            ProprietesDuChamp dansS = ProprietesDuChamp.depuis("S", null, null, null);
            ProprietesDuChamp dansU = ProprietesDuChamp.depuis("U", null, null, null);
            List<Section> deux = List.of(Section.simple("S", "S"), Section.simple("U", "U"));

            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(texte),
                    List.of(Section.simple("S", "S"), Section.simple("S", "Bis")), List.of(), null))
                    .hasMessageContaining("Deux sections partagent le code « S »");
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.TEXTE, dansS)),
                    List.of(), List.of(), null)).hasMessageContaining("qui n'existe pas");
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.TEXTE, dansS),
                    question("B", TypeQuestion.TEXTE, dansU), question("C", TypeQuestion.TEXTE, dansS)), deux, List.of(),
                    null)).hasMessageContaining("se suivent");
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.TEXTE, dansS),
                    texte, question("C", TypeQuestion.TEXTE, dansS)), deux, List.of(), null))
                    .hasMessageContaining("se suivent");
            assertThatCode(() -> version(Destination.INTERVENANT, List.of(texte, question("A", TypeQuestion.TEXTE, dansS),
                    question("B", TypeQuestion.TEXTE, dansS), question("C", TypeQuestion.TEXTE, dansU)), deux, List.of(),
                    null)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("ne préremplit pas les lignes d'un groupe répétable, mais une section simple, si")
        void sourceDansUnGroupe() {
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.TEXTE,
                    ProprietesDuChamp.depuis("G", null, null, "SANTE.ALLERGIES"))),
                    List.of(Section.repetable("G", "G", 3)), List.of(), null))
                    .hasMessageContaining("groupe répétable");
            assertThatCode(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.TEXTE,
                    ProprietesDuChamp.depuis("G", null, null, "SANTE.ALLERGIES"))),
                    List.of(Section.simple("G", "G")), List.of(), null)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("une condition ou un calcul ne lit que des questions antérieures et existantes")
        void anteriorite() {
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.TEXTE,
                    ProprietesDuChamp.depuis(null, "INCONNUE = 'x'", null, null))), List.of(), List.of(), null))
                    .hasMessageContaining("n'est pas une question du formulaire");
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.CALCUL,
                    ProprietesDuChamp.depuis(null, null, "B + 1", null)), question("B", TypeQuestion.NUMERIQUE, null)),
                    List.of(), List.of(), null)).hasMessageContaining("vient après elle");
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(question("A", TypeQuestion.CALCUL,
                    ProprietesDuChamp.depuis(null, null, "A + 1", null))), List.of(), List.of(), null))
                    .hasMessageContaining("vient après elle");
        }

        @Test
        @DisplayName("une validation a un code unique, s'affiche sous une question et ne lit que des questions")
        void validations() {
            ValidationCroisee surT = ValidationCroisee.depuis("V", "vide(T)", "Corrigez.", "T");

            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(texte), List.of(),
                    List.of(surT, surT), null)).hasMessageContaining("Deux validations");
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(texte), List.of(),
                    List.of(ValidationCroisee.depuis("V", "vrai", "m", "X")), null)).hasMessageContaining("s'affiche sous");
            assertThatThrownBy(() -> version(Destination.INTERVENANT, List.of(texte), List.of(),
                    List.of(ValidationCroisee.depuis("V", "X = 1", "m", "T")), null)).hasMessageContaining("lit « X »");
        }

        @Test
        @DisplayName("refuse de destiner à l'usager ce que l'application mobile ne sait pas rendre")
        void mobile() {
            String refus = "dont l'application mobile ne rend";

            assertThatThrownBy(() -> version(Destination.USAGER, List.of(question("D", TypeQuestion.DATE, null)),
                    List.of(), List.of(), null)).hasMessageContaining(refus);
            assertThatThrownBy(() -> version(Destination.USAGER, List.of(texte), List.of(Section.simple("S", "S")),
                    List.of(), null)).hasMessageContaining(refus);
            assertThatThrownBy(() -> version(Destination.USAGER, List.of(texte), List.of(),
                    List.of(ValidationCroisee.depuis("V", "vrai", "m", "T")), null)).hasMessageContaining(refus);
            assertThatThrownBy(() -> version(Destination.USAGER, List.of(texte), List.of(), List.of(),
                    new Applicabilite(Set.of("INF"), null, null, null, null, null))).hasMessageContaining(refus);
            assertThatThrownBy(() -> version(Destination.USAGER, List.of(question("Q", TypeQuestion.TEXTE,
                    ProprietesDuChamp.depuis(null, null, null, "SANTE.ALLERGIES"))), List.of(), List.of(), null))
                    .hasMessageContaining(refus);

            VersionQuestionnaire usager = version(Destination.USAGER, List.of(texte), null, null, null);
            assertThat(usager.estEnrichie()).isFalse();
            assertThat(usager.sections()).isEmpty();
            assertThat(usager.validations()).isEmpty();
            assertThat(usager.applicabilite()).isEqualTo(Applicabilite.UNIVERSELLE);
            VersionQuestionnaire intervenant = version(Destination.INTERVENANT, List.of(texte),
                    List.of(Section.simple("S", "S")), List.of(), null);
            assertThat(intervenant.estEnrichie()).isTrue();
            assertThat(intervenant.section("S")).isPresent();
            assertThat(intervenant.section("X")).isEmpty();
        }

        @Test
        @DisplayName("une version d'avant le lot se construit comme avant, sans rien d'enrichi")
        void compatibilite() {
            VersionQuestionnaire ancienne = new VersionQuestionnaire("Q", 1, "Q", List.of(texte), List.of(),
                    Instant.EPOCH, Destination.INTERVENANT);

            assertThat(ancienne.estEnrichie()).isFalse();
            assertThat(ancienne.applicabilite()).isEqualTo(Applicabilite.UNIVERSELLE);
        }
    }

    @Nested
    @DisplayName("Brouillon enrichi")
    class Brouillon {

        private final IdentifiantEtablissement etablissement = new IdentifiantEtablissement("ETAB");

        @Test
        @DisplayName("structure, rend applicable et publie avec ses sections, validations et règle")
        void publication() {
            BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.creer("EVAL", etablissement, "Évaluation",
                    "pilote", Instant.EPOCH);
            brouillon.destiner(Destination.INTERVENANT, "pilote", Instant.EPOCH);
            brouillon.definirLesQuestions(List.of(question("T", TypeQuestion.TEXTE,
                    ProprietesDuChamp.depuis("S", null, null, null))), "pilote", Instant.EPOCH);
            brouillon.structurer(List.of(Section.simple("S", "S")),
                    List.of(ValidationCroisee.depuis("V", "vrai", "m", "T")), "pilote", Instant.EPOCH);
            Applicabilite infirmieres = new Applicabilite(Set.of("INF"), null, null, null, null, null);
            brouillon.rendreApplicable(infirmieres, "pilote", Instant.ofEpochSecond(60));

            VersionQuestionnaire publiee = brouillon.publier(1, Instant.EPOCH);

            assertThat(publiee.sections()).hasSize(1);
            assertThat(publiee.validations()).hasSize(1);
            assertThat(publiee.applicabilite()).isEqualTo(infirmieres);
            assertThat(brouillon.modifieA()).isEqualTo(Instant.ofEpochSecond(60));

            brouillon.structurer(null, null, "pilote", Instant.EPOCH);
            brouillon.rendreApplicable(null, "pilote", Instant.EPOCH);
            assertThat(brouillon.sections()).isEmpty();
            assertThat(brouillon.validations()).isEmpty();
            assertThat(brouillon.applicabilite()).isEqualTo(Applicabilite.UNIVERSELLE);
        }

        @Test
        @DisplayName("se reconstitue avec ses ajouts, ou sans eux")
        void reconstitution() {
            BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.reconstituer("EVAL", etablissement, "É",
                    List.of(), "pilote", Instant.EPOCH).enrichiDe(List.of(Section.simple("S", "S")), List.of(),
                    Applicabilite.UNIVERSELLE);
            assertThat(brouillon.sections()).hasSize(1);

            BrouillonQuestionnaire vide = BrouillonQuestionnaire.reconstituer("EVAL", etablissement, "É",
                    List.of(), "pilote", Instant.EPOCH).enrichiDe(null, null, null);
            assertThat(vide.sections()).isEmpty();
            assertThat(vide.validations()).isEmpty();
            assertThat(vide.applicabilite()).isEqualTo(Applicabilite.UNIVERSELLE);
        }
    }

    @Nested
    @DisplayName("Évaluation d'une saisie")
    class Evaluation {

        @Test
        @DisplayName("regroupe les obligations manquantes, puis dit chaque autre anomalie")
        void refus() {
            EvaluationDuFormulaire evaluation = new EvaluationDuFormulaire(Map.of(), List.of(), Map.of(), List.of(
                    manquante("A"),
                    manquante("B"),
                    EvaluationDuFormulaire.Anomalie.deValidation("FIN", "V", "La fin suit le début.")));

            assertThat(evaluation.estValide()).isFalse();
            assertThatThrownBy(evaluation::exigerValide).isInstanceOf(RegleMetierViolee.class).hasMessage(
                    "Réponse incomplète : question(s) obligatoire(s) sans réponse — A, B. La fin suit le début.");
            assertThatThrownBy(new EvaluationDuFormulaire(Map.of(), List.of(), Map.of(), List.of(
                    new EvaluationDuFormulaire.Anomalie("X", EvaluationDuFormulaire.INCONNUE, "X",
                            MotifDeRefus.de("refus.domaine.questionnaire.anomalie.question-inconnue",
                                    "Question inconnue dans ce questionnaire : {{cle}}.",
                                    ParametreDeRefus.texte("cle", "X")))))::exigerValide)
                    .hasMessage("Question inconnue dans ce questionnaire : X.");
            assertThatCode(new EvaluationDuFormulaire(Map.of(), List.of(), Map.of(), List.of())::exigerValide)
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("le refus porte la clé de sa phrase, et cite les obligations manquantes et les autres anomalies")
        void refusTraduisible() {
            EvaluationDuFormulaire.Anomalie manquante =
                    manquante("A");
            EvaluationDuFormulaire.Anomalie autre =
                    EvaluationDuFormulaire.Anomalie.deValidation("FIN", "V", "La fin suit le début.");

            assertThat(motif(List.of(manquante, autre))).satisfies(motif -> {
                assertThat(motif.cle()).isEqualTo(
                        "refus.domaine.questionnaire.reponses-obligatoires-manquantes-et-incoherences");
                assertThat(motif.parametres()).extracting(ParametreDeRefus::enFrancais)
                        .containsExactly("A", "La fin suit le début.");
            });
            assertThat(motif(List.of(manquante)).cle())
                    .isEqualTo("refus.domaine.questionnaire.reponses-obligatoires-manquantes");
            assertThat(motif(List.of(manquante)).enFrancais())
                    .isEqualTo("Réponse incomplète : question(s) obligatoire(s) sans réponse — A.");
            assertThat(motif(List.of(autre)).cle()).isEqualTo("refus.domaine.questionnaire.saisie-incoherente");
        }

        private static EvaluationDuFormulaire.Anomalie manquante(String code) {
            return new EvaluationDuFormulaire.Anomalie(code, EvaluationDuFormulaire.MANQUANTE, code,
                    MotifDeRefus.de("refus.domaine.questionnaire.anomalie.obligatoire",
                            "« {{question}} » est obligatoire.", ParametreDeRefus.texte("question", code)));
        }

        private MotifDeRefus motif(List<EvaluationDuFormulaire.Anomalie> anomalies) {
            EvaluationDuFormulaire evaluation = new EvaluationDuFormulaire(Map.of(), List.of(), Map.of(), anomalies);
            Throwable refus = catchThrowable(evaluation::exigerValide);
            assertThat(refus).isInstanceOf(RegleMetierViolee.class);
            return ((RegleMetierViolee) refus).motif().orElseThrow();
        }

        @Test
        @DisplayName("ne signale pas une validation dont le verdict est inconnu, ni une réponse vide facultative")
        void inconnu() {
            VersionQuestionnaire version = version(Destination.INTERVENANT,
                    List.of(question("A", TypeQuestion.NUMERIQUE, null), question("B", TypeQuestion.NUMERIQUE, null)),
                    List.of(), List.of(ValidationCroisee.depuis("V", "B >= A", "B suit A.", "B")), null);

            EvaluationDuFormulaire evaluation = EvaluateurDeFormulaire.evaluer(version, Map.of("A", "3", "B", " "),
                    LocalDate.EPOCH);

            assertThat(evaluation.estValide()).isTrue();
            assertThat(evaluation.retenues()).containsExactly(Map.entry("A", "3"));
            assertThat(evaluation.occurrences()).isEmpty();
            assertThat(EvaluateurDeFormulaire.evaluer(version, null, LocalDate.EPOCH).posees()).containsExactly("A", "B");
        }

        @Test
        @DisplayName("une question masquée dont la réponse est vide n'est pas hors parcours")
        void masqueeSansReponse() {
            VersionQuestionnaire version = version(Destination.INTERVENANT,
                    List.of(question("A", TypeQuestion.NUMERIQUE, null), question("B", TypeQuestion.TEXTE,
                            ProprietesDuChamp.depuis(null, "A > 1", null, null))), List.of(), List.of(), null);

            assertThat(EvaluateurDeFormulaire.evaluer(version, Map.of("A", "0", "B", ""), LocalDate.EPOCH).anomalies())
                    .isEmpty();
        }

        @Test
        @DisplayName("un calcul inconnu n'est pas retenu dans la fiche")
        void calculInconnu() {
            VersionQuestionnaire version = version(Destination.INTERVENANT,
                    List.of(question("A", TypeQuestion.NUMERIQUE, null), question("C", TypeQuestion.CALCUL,
                            ProprietesDuChamp.depuis(null, null, "10 / A", null))), List.of(), List.of(), null);

            assertThat(EvaluateurDeFormulaire.evaluer(version, Map.of("A", "0"), LocalDate.EPOCH).retenues())
                    .containsOnlyKeys("A");
        }

        @Test
        @DisplayName("une condition simple dans un groupe ne voit que sa ligne et les réponses hors groupe")
        void conditionSimpleHorsGroupe() {
            Question chute = new Question("CHUTE", "Chute", null, TypeQuestion.OUI_NON, List.of(), false);
            Question lieu = new Question("LIEU", "Lieu", null, TypeQuestion.TEXTE, List.of(), true,
                    ConditionAffichage.siLaReponseEst("CHUTE", "OUI"), ProprietesDuChamp.depuis("G", null, null, null));
            Question autre = new Question("AUTRE", "Autre", null, TypeQuestion.TEXTE, List.of(), false, null,
                    ProprietesDuChamp.depuis("H", null, null, null));
            VersionQuestionnaire version = version(Destination.INTERVENANT, List.of(chute, lieu, autre),
                    List.of(Section.repetable("G", "G", 2), Section.repetable("H", "H", 2)), List.of(), null);

            EvaluationDuFormulaire evaluation = EvaluateurDeFormulaire.evaluer(version,
                    Map.of("CHUTE", "OUI", "LIEU[1]", "Cuisine", "AUTRE[1]", "x"), LocalDate.EPOCH);

            assertThat(evaluation.posees()).containsExactly("CHUTE", "LIEU[1]", "AUTRE[1]");
            assertThat(evaluation.estValide()).isTrue();
        }
    }
}
