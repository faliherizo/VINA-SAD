package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Version datée d'un questionnaire.
 *
 * <p>Régime versionné (décision d'architecture AD-03) : une réponse reste liée à la version du
 * questionnaire <strong>effectivement présentée à l'usager</strong>. Reformuler une question en
 * cours de projet ne doit pas rendre incomparables les réponses antérieures — il doit au contraire
 * rester visible qu'elles portaient sur une autre formulation.
 *
 * <p>Le lot A3 (ADR-0032) y ajoute les {@link Section sections}, les {@link ValidationCroisee
 * validations croisées} et la règle d'{@link Applicabilite applicabilité}, versionnées avec les
 * questions qu'elles référencent. Une version qui n'en use pas — toutes celles publiées avant — se
 * relit et se remplit comme avant.
 */
public record VersionQuestionnaire(String code, int numeroVersion, String titre,
                                   List<Question> questions, List<RegleReponse> regles,
                                   Instant entreeEnVigueur, Destination destination,
                                   List<Section> sections, List<ValidationCroisee> validations,
                                   Applicabilite applicabilite) {

    public VersionQuestionnaire {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-questionnaire-obligatoire-2",
                    "Le code d'un questionnaire est obligatoire.");
        }
        if (numeroVersion < 1) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.numero-version-questionnaire-commence-1",
                    "Le numéro de version d'un questionnaire commence à 1.");
        }
        if (titre == null || titre.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.titre-questionnaire-obligatoire-2",
                    "Le titre d'un questionnaire est obligatoire.");
        }
        if (entreeEnVigueur == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.date-entree-vigueur-obligatoire",
                    "La date d'entrée en vigueur est obligatoire.");
        }
        questions = questions == null ? List.of() : List.copyOf(questions);
        if (questions.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.questionnaire-comporte-moins-question",
                    "Un questionnaire comporte au moins une question.");
        }
        long codesDistincts = questions.stream().map(Question::code).distinct().count();
        if (codesDistincts != questions.size()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.deux-questions-peuvent-partager-meme-code",
                    "Deux questions ne peuvent pas partager le même code.");
        }
        validerLesConditions(questions);

        regles = regles == null ? List.of() : List.copyOf(regles);
        validerLesRegles(questions, regles);
        if (destination == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.destination-questionnaire-obligatoire",
                    "La destination d'un questionnaire est obligatoire.");
        }
        sections = sections == null ? List.of() : List.copyOf(sections);
        validations = validations == null ? List.of() : List.copyOf(validations);
        applicabilite = applicabilite == null ? Applicabilite.UNIVERSELLE : applicabilite;
        StructureDuFormulaire.valider(questions, sections, validations);
        exigerUnRenduMobile(titre, destination, questions, sections, validations, applicabilite);
    }

    /** Version sans section, validation ni applicabilité — toutes celles publiées avant le lot A3. */
    public VersionQuestionnaire(String code, int numeroVersion, String titre,
                                List<Question> questions, List<RegleReponse> regles,
                                Instant entreeEnVigueur, Destination destination) {
        this(code, numeroVersion, titre, questions, regles, entreeEnVigueur, destination, List.of(), List.of(),
                Applicabilite.UNIVERSELLE);
    }

    /**
     * Un questionnaire de l'usager est rendu par l'application mobile, qui ne connaît que le moteur
     * d'origine. Le publier avec une nouveauté qu'elle ignore lui ferait présenter un formulaire
     * incomplet — une question calculée vide, une section répétable sans bouton d'ajout — ou refuser
     * au serveur ce qu'elle aurait affiché. Le refus a donc lieu ici, à la publication.
     */
    private static void exigerUnRenduMobile(String titre, Destination destination, List<Question> questions,
                                            List<Section> sections, List<ValidationCroisee> validations,
                                            Applicabilite applicabilite) {
        if (destination != Destination.USAGER
                || estRenduMobile(questions, sections, validations, applicabilite)) {
            return;
        }
        throw new RegleMetierViolee("refus.domaine.questionnaire.destine-usager-dont-application-mobile-rend-ni",
                "« {{titre}} » est destiné à l'usager, dont l'application mobile ne rend ni date, ni choix multiple, ni valeur calculée, ni section, ni expression, ni préremplissage, ni validation croisée, ni règle d'applicabilité : retirez-les, ou destinez-le à l'intervenant.",
                ParametreDeRefus.texte("titre", String.valueOf(titre)));
    }

    private static boolean estRenduMobile(List<Question> questions, List<Section> sections,
                                          List<ValidationCroisee> validations, Applicabilite applicabilite) {
        return sections.isEmpty() && validations.isEmpty() && applicabilite.estUniverselle()
                && questions.stream().allMatch(Question::estRendueParLeMobile);
    }

    /**
     * La version use-t-elle du moteur enrichi (lot A3) ? Faux pour toute version que l'application
     * mobile sait rendre — en particulier pour toutes celles publiées avant le lot.
     */
    public boolean estEnrichie() {
        return !estRenduMobile(questions, sections, validations, applicabilite);
    }

    /**
     * La version se remplit-elle hors ligne, dans la tournée de l'intervenant (critère 6.8, ADR-0118, ADR-0129, ADR-0140) ?
     * Oui, calculs, sections répétées, conditions et validations croisées compris : l'appareil les évalue avec le même
     * langage, de la version {@link #versionDuLangageExigee()}. La règle d'applicabilité est décidée par le serveur en
     * composant la tournée et revérifiée au rejeu. Le préremplissage par une donnée du dossier aussi, depuis ADR-0143 : le
     * paquet emporte les seules valeurs que les questions déclarent, datées, et le rejeu les compare à la valeur courante
     * ({@link ConcordanceDuDossier}). Le serveur revalide tout à la synchronisation; un écart y devient un conflit
     * conservé. La décision reste au domaine — et non codée en dur par le paquet — pour qu'une capacité future qui ne
     * se ferait pas sur l'appareil s'y déclare ici.
     */
    public boolean seRemplitHorsLigne() {
        return true;
    }

    /**
     * Version du langage d'expressions qu'un appareil doit savoir évaluer pour remplir cette version hors ligne
     * (ADR-0140); 0 si rien n'y est à évaluer — dates et choix multiples compris, que tout appareil saisit depuis
     * ADR-0129.
     */
    public int versionDuLangageExigee() {
        boolean exige = !sections.isEmpty() || !validations.isEmpty()
                || questions.stream().anyMatch(Question::exigeLeLangage);
        return exige ? Expression.VERSION_DU_LANGAGE : 0;
    }

    public Optional<Section> section(String codeSection) {
        return sections.stream().filter(section -> section.code().equals(codeSection)).findFirst();
    }

    /** Version destinée à l'usager — le cas de tous les questionnaires antérieurs à DYN-07. */
    public VersionQuestionnaire(String code, int numeroVersion, String titre,
                                List<Question> questions, List<RegleReponse> regles,
                                Instant entreeEnVigueur) {
        this(code, numeroVersion, titre, questions, regles, entreeEnVigueur, Destination.USAGER);
    }

    /** Version sans règle de suite — la forme la plus courante. */
    public VersionQuestionnaire(String code, int numeroVersion, String titre,
                                List<Question> questions, Instant entreeEnVigueur) {
        this(code, numeroVersion, titre, questions, List.of(), entreeEnVigueur, Destination.USAGER);
    }

    /**
     * Refuse une réponse venue d'ailleurs que de la destination publiée.
     *
     * <p>Vérifié au serveur, non par l'écran qui propose le formulaire : un code de questionnaire se
     * devine, et une évaluation clinique ne doit pas pouvoir être soumise depuis l'espace de
     * l'usager, ni l'inverse.
     */
    public void exigerDestination(Destination attendue) {
        if (destination != attendue) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.destine-remplit-ici",
                    "« {{titre}} » est destiné à {{usager}} : il ne se remplit pas ici.",
                    ParametreDeRefus.texte("titre", String.valueOf(titre)),
                    ParametreDeRefus.texte("usager", String.valueOf(destination == Destination.USAGER ? "l'usager" : "l'intervenant")));
        }
    }

    /**
     * Vérifie qu'une règle peut se déclencher.
     *
     * <p>Mêmes fautes que pour les conditions, mêmes conséquences : une règle qui référence une
     * question absente ou une option qui n'existe pas ne se déclenche jamais. L'auteur la croit
     * active, et personne ne rappelle l'usager.
     */
    private static void validerLesRegles(List<Question> questions, List<RegleReponse> regles) {
        long codesDistincts = regles.stream().map(RegleReponse::code).distinct().count();
        if (codesDistincts != regles.size()) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.deux-regles-reponse-peuvent-partager-meme-code", "Deux règles de réponse ne peuvent pas partager le même code : la tâche "
                            + "produite serait inattribuable à sa règle.");
        }

        for (RegleReponse regle : regles) {
            Question question = questions.stream()
                    .filter(candidate -> candidate.code().equals(regle.codeQuestion()))
                    .findFirst()
                    .orElseThrow(() -> new RegleMetierViolee("refus.domaine.questionnaire.regle-porte-question-absente-questionnaire",
                            "La règle « {{regle}} » porte sur une question absente du questionnaire : {{regle2}}.",
                            ParametreDeRefus.texte("regle", String.valueOf(regle.code())),
                            ParametreDeRefus.texte("regle2", String.valueOf(regle.codeQuestion()))));

            if (!question.type().exigeDesChoix()) {
                continue;
            }
            List<String> codesOfferts = question.choix().stream().map(Choix::code).toList();
            List<String> inconnues = regle.valeursDeclenchantes().stream()
                    .filter(valeur -> !codesOfferts.contains(valeur))
                    .toList();
            if (!inconnues.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.regle-attend-reponse-offre",
                        "La règle « {{regle}} » attend de « {{question}} » une réponse qu'elle n'offre pas : {{inconnues}}.",
                        ParametreDeRefus.texte("regle", String.valueOf(regle.code())),
                        ParametreDeRefus.texte("question", String.valueOf(question.code())),
                        ParametreDeRefus.texte("inconnues", String.valueOf(String.join(", ", inconnues))));
            }
        }
    }

    /**
     * Règles déclenchées par une soumission.
     *
     * <p>Restreintes aux questions <strong>effectivement posées</strong> : une réponse résiduelle à
     * une question que le parcours a masquée ne doit déclencher aucune suite. Sans cette
     * restriction, modifier une réponse antérieure laisserait derrière elle des tâches fondées sur
     * une branche que l'usager n'a finalement pas empruntée.
     */
    public List<RegleReponse> reglesDeclencheesPar(Map<String, String> reponses) {
        List<String> posees = questionsPosees(reponses).stream().map(Question::code).toList();
        return regles.stream()
                .filter(regle -> posees.contains(regle.codeQuestion()))
                .filter(regle -> regle.seDeclenchePour(reponses))
                .toList();
    }

    /**
     * Vérifie que chaque parcours conditionnel est praticable.
     *
     * <p>Trois erreurs se corrigent ici plutôt qu'en production, où elles se manifesteraient par une
     * question qui ne s'affiche jamais — un défaut qu'on ne remarque pas, puisqu'il ne produit
     * qu'une absence :
     *
     * <ol>
     *   <li>dépendre d'une question <strong>inexistante</strong> ;</li>
     *   <li>dépendre d'une question <strong>postérieure</strong>, donc sans réponse au moment où la
     *       condition s'évalue ;</li>
     *   <li>attendre une valeur que la question dont on dépend <strong>n'offre pas</strong> —
     *       souvent une faute de frappe dans un code d'option.</li>
     * </ol>
     */
    private static void validerLesConditions(List<Question> questions) {
        Map<String, Integer> rangs = new LinkedHashMap<>();
        for (int rang = 0; rang < questions.size(); rang++) {
            rangs.put(questions.get(rang).code(), rang);
        }

        for (int rang = 0; rang < questions.size(); rang++) {
            Question question = questions.get(rang);
            ConditionAffichage condition = question.condition();
            if (condition == null) {
                continue;
            }

            Integer rangSource = rangs.get(condition.codeQuestion());
            if (rangSource == null) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.depend-question-absente-questionnaire",
                        "« {{question}} » dépend d'une question absente du questionnaire : {{condition}}.",
                        ParametreDeRefus.texte("question", String.valueOf(question.code())),
                        ParametreDeRefus.texte("condition", String.valueOf(condition.codeQuestion())));
            }
            if (rangSource >= rang) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.depend-qui-posee-apres-condition-pourrait-jamais",
                        "« {{question}} » dépend de « {{condition}} », qui est posée après elle : la condition ne pourrait jamais être satisfaite.",
                        ParametreDeRefus.texte("question", String.valueOf(question.code())),
                        ParametreDeRefus.texte("condition", String.valueOf(condition.codeQuestion())));
            }

            Question source = questions.get(rangSource);
            if (!source.type().exigeDesChoix()) {
                continue;
            }
            List<String> codesOfferts = source.choix().stream().map(Choix::code).toList();
            List<String> inconnues = condition.valeursAttendues().stream()
                    .filter(valeur -> !codesOfferts.contains(valeur))
                    .toList();
            if (!inconnues.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.attend-reponse-offre",
                        "« {{question}} » attend de « {{source}} » une réponse qu'elle n'offre pas : {{inconnues}}.",
                        ParametreDeRefus.texte("question", String.valueOf(question.code())),
                        ParametreDeRefus.texte("source", String.valueOf(source.code())),
                        ParametreDeRefus.texte("inconnues", String.valueOf(String.join(", ", inconnues))));
            }
        }
    }

    /**
     * Questions effectivement posées, au vu des réponses déjà données.
     *
     * <p>L'ordre de déclaration est celui de la présentation, et les conditions ne portent que vers
     * l'amont : un seul passage suffit donc, chaque réponse étant connue lorsqu'on décide d'afficher
     * ce qui la suit.
     */
    public List<Question> questionsPosees(Map<String, String> reponses) {
        Map<String, String> retenues = new LinkedHashMap<>();
        List<Question> posees = new ArrayList<>();

        for (Question question : questions) {
            if (!question.estPoseeAvec(retenues)) {
                continue;
            }
            posees.add(question);
            String reponse = reponses == null ? null : reponses.get(question.code());
            if (reponse != null) {
                retenues.put(question.code(), reponse);
            }
        }
        return List.copyOf(posees);
    }

    /** Questions obligatoires <strong>effectivement posées</strong> — les seules exigibles. */
    public List<Question> questionsObligatoiresPosees(Map<String, String> reponses) {
        return questionsPosees(reponses).stream().filter(Question::obligatoire).toList();
    }

    /** Le questionnaire comporte-t-il au moins un embranchement ? */
    public boolean comporteUnParcoursAdaptatif() {
        return questions.stream().anyMatch(question -> question.condition() != null);
    }

    public Optional<Question> question(String codeQuestion) {
        return questions.stream().filter(question -> question.code().equals(codeQuestion)).findFirst();
    }

    public List<Question> questionsObligatoires() {
        return questions.stream().filter(Question::obligatoire).toList();
    }
}
