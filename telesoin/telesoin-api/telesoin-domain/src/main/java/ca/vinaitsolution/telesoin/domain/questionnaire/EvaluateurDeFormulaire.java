package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Environnement;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Formatage;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Valeur;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Évaluation d'une saisie contre une version de formulaire enrichi (critère 4.3 du Devis, ADR-0032).
 *
 * <p>Un seul passage, dans l'ordre de présentation : une condition ou un calcul ne lit que des
 * questions antérieures, déjà évaluées. Une question masquée ne retient rien, et ce qui la lit la
 * voit « inconnue » — exactement comme le parcours adaptatif d'origine, où une réponse résiduelle à
 * une question masquée n'appelle plus rien.
 *
 * <p>Dans un groupe répétable, une expression lit les questions de <strong>sa</strong> ligne; hors
 * du groupe, elle en lit la liste des valeurs (ce que {@code somme}, {@code nombre} ou {@code max}
 * agrègent). L'évaluateur du navigateur suit ce même algorithme, vérifié par les cas partagés.
 */
public final class EvaluateurDeFormulaire {

    private static final Pattern CLE_REPETEE = Pattern.compile("^(.+)\\[([0-9]{1,3})]$");

    private final VersionQuestionnaire version;
    private final Map<String, String> reponses;
    private final long aujourdhui;
    private final Map<String, Question> parCode = new HashMap<>();
    private final Map<String, Integer> occurrences = new LinkedHashMap<>();
    private final Map<String, Valeur> valeurs = new HashMap<>();
    private final Map<String, String> brutes = new HashMap<>();
    private final Map<String, String> retenues = new LinkedHashMap<>();
    private final List<String> posees = new ArrayList<>();
    private final List<EvaluationDuFormulaire.Anomalie> anomalies = new ArrayList<>();

    private EvaluateurDeFormulaire(VersionQuestionnaire version, Map<String, String> reponses, LocalDate jour) {
        this.version = version;
        this.reponses = reponses == null ? Map.of() : reponses;
        this.aujourdhui = jour.toEpochDay();
        version.questions().forEach(question -> parCode.put(question.code(), question));
    }

    /** Évalue une saisie; {@code jour} est la date du jour au calendrier de l'établissement. */
    public static EvaluationDuFormulaire evaluer(VersionQuestionnaire version, Map<String, String> reponses,
                                                 LocalDate jour) {
        EvaluateurDeFormulaire evaluateur = new EvaluateurDeFormulaire(version, reponses, jour);
        evaluateur.compterLesOccurrences();
        evaluateur.parcourir();
        evaluateur.valider();
        return new EvaluationDuFormulaire(evaluateur.retenues, evaluateur.posees, evaluateur.occurrences,
                evaluateur.anomalies);
    }

    /**
     * Le nombre d'occurrences d'un groupe est le plus grand rang reçu; une clé mal formée est refusée.
     *
     * <p>Les clés sont lues dans l'ordre lexicographique (ADR-0140) : les réponses arrivent dans une table sans ordre,
     * et l'ordre des anomalies — donc la phrase du refus — variait d'une exécution à l'autre.
     */
    private void compterLesOccurrences() {
        version.sections().stream().filter(Section::repetable).forEach(section -> occurrences.put(section.code(), 0));
        for (String cle : new TreeSet<>(reponses.keySet())) {
            Matcher repetee = CLE_REPETEE.matcher(cle);
            String base = repetee.matches() ? repetee.group(1) : cle;
            Question question = parCode.get(base);
            if (question == null) {
                signaler(cle, EvaluationDuFormulaire.INCONNUE, base, MotifDeRefus.de("refus.domaine.questionnaire.anomalie.question-inconnue",
                        "Question inconnue dans ce questionnaire : {{cle}}.", ParametreDeRefus.texte("cle", cle)));
                continue;
            }
            Optional<Section> groupe = groupeDe(question);
            if (repetee.matches() != groupe.isPresent()) {
                ParametreDeRefus libelle = ParametreDeRefus.texte("question", question.libelle());
                signaler(cle, EvaluationDuFormulaire.INCONNUE, base, repetee.matches()
                        ? MotifDeRefus.de("refus.domaine.questionnaire.anomalie.ne-se-repete-pas", "« {{question}} » ne se répète pas.", libelle)
                        : MotifDeRefus.de("refus.domaine.questionnaire.anomalie.se-repete",
                                "« {{question}} » se répète : sa réponse porte le rang de sa ligne.", libelle));
                continue;
            }
            groupe.ifPresent(section -> retenirLeRang(cle, question, section, repetee.group(2)));
        }
    }

    /**
     * Un rang s'écrit sans zéro de tête (ADR-0140) : « ITEM[007] » comptait pour la septième ligne, mais sa réponse,
     * cherchée sous « ITEM[7] », n'était jamais lue — elle disparaissait sans anomalie. Elle est désormais refusée.
     */
    private void retenirLeRang(String cle, Question question, Section section, String rangEcrit) {
        int rang = Integer.parseInt(rangEcrit);
        if (rang > 0 && !rangEcrit.equals(Integer.toString(rang))) {
            signaler(cle, EvaluationDuFormulaire.INCONNUE, question.code(), MotifDeRefus.de("refus.domaine.questionnaire.anomalie.rang-sans-zero",
                    "Le rang d'une ligne s'écrit sans zéro de tête : {{cle}}.", ParametreDeRefus.texte("cle", cle)));
            return;
        }
        if (rang < 1 || rang > section.maximum()) {
            signaler(cle, EvaluationDuFormulaire.INCONNUE, question.code(), MotifDeRefus.de("refus.domaine.questionnaire.anomalie.lignes-au-plus",
                    "« {{groupe}} » compte au plus {{maximum}} ligne(s).",
                    ParametreDeRefus.texte("groupe", section.libelle()),
                    ParametreDeRefus.nombre("maximum", section.maximum())));
            return;
        }
        occurrences.merge(section.code(), rang, Math::max);
    }

    private void parcourir() {
        for (Question question : version.questions()) {
            Optional<Section> groupe = groupeDe(question);
            if (groupe.isEmpty()) {
                traiter(question, question.code(), 0);
                continue;
            }
            for (int rang = 1; rang <= occurrences.get(groupe.get().code()); rang++) {
                traiter(question, question.code() + "[" + rang + "]", rang);
            }
        }
    }

    private void traiter(Question question, String cle, int rang) {
        String brute = reponses.get(cle);
        boolean saisie = brute != null && !brute.isBlank();
        if (!estPosee(question, rang)) {
            if (saisie) {
                signaler(cle, EvaluationDuFormulaire.HORS_PARCOURS, question.code(),
                        MotifDeRefus.de("refus.domaine.questionnaire.anomalie.hors-parcours", "« {{question}} » n'était pas posée dans ce parcours.",
                                ParametreDeRefus.texte("question", question.libelle())));
            }
            return;
        }
        posees.add(cle);
        if (question.type() == TypeQuestion.CALCUL) {
            Valeur calculee = question.proprietes().calcul().evaluer(environnement(question, rang));
            valeurs.put(cle, calculee);
            String ecrite = Formatage.pourLaFiche(calculee);
            if (!ecrite.isEmpty()) {
                retenues.put(cle, ecrite);
            }
            return;
        }
        if (!saisie) {
            if (question.obligatoire()) {
                signaler(cle, EvaluationDuFormulaire.MANQUANTE, question.code(),
                        MotifDeRefus.de("refus.domaine.questionnaire.anomalie.obligatoire", "« {{question}} » est obligatoire.",
                                ParametreDeRefus.texte("question", question.libelle())));
            }
            return;
        }
        if (!question.accepte(brute)) {
            signaler(cle, EvaluationDuFormulaire.IRRECEVABLE, question.code(),
                    MotifDeRefus.de("refus.domaine.questionnaire.anomalie.non-recevable", "Réponse non recevable pour « {{question}} ».",
                            ParametreDeRefus.texte("question", question.libelle())));
            return;
        }
        retenues.put(cle, brute.trim());
        brutes.put(cle, brute.trim());
        valeurs.put(cle, question.valeurDe(brute));
    }

    private boolean estPosee(Question question, int rang) {
        if (question.condition() != null) {
            return question.condition().estSatisfaitePar(brutesVuesDe(question, rang));
        }
        return question.proprietes().afficherSiEventuel()
                .map(condition -> Valeur.VRAI.equals(condition.evaluer(environnement(question, rang))))
                .orElse(true);
    }

    /** Validations croisées, sur l'ensemble de la saisie : un groupe répétable s'y lit en liste. */
    private void valider() {
        Environnement general = environnement(null, 0);
        for (ValidationCroisee validation : version.validations()) {
            if (Valeur.FAUX.equals(validation.expression().evaluer(general))) {
                anomalies.add(EvaluationDuFormulaire.Anomalie.deValidation(validation.codeQuestion(), validation.code(),
                        validation.message()));
            }
        }
    }

    /** Ce qu'une expression de {@code lectrice} lit, à la ligne {@code rang} de son groupe. */
    private Environnement environnement(Question lectrice, int rang) {
        String groupeLecteur = lectrice == null ? null : groupeDe(lectrice).map(Section::code).orElse(null);
        return new Environnement() {
            @Override
            public Valeur valeurDe(String code) {
                // Un code inconnu n'est lu que par une expression que la structure aurait refusée : il
                // vaut « inconnu », comme une question sans réponse.
                Optional<Section> groupe = Optional.ofNullable(parCode.get(code)).flatMap(lue -> groupeDe(lue));
                if (groupe.isEmpty()) {
                    return valeurs.getOrDefault(code, Valeur.NUL);
                }
                if (groupe.get().code().equals(groupeLecteur)) {
                    return valeurs.getOrDefault(code + "[" + rang + "]", Valeur.NUL);
                }
                List<Valeur> lignes = new ArrayList<>();
                for (int ligne = 1; ligne <= occurrences.get(groupe.get().code()); ligne++) {
                    lignes.add(valeurs.getOrDefault(code + "[" + ligne + "]", Valeur.NUL));
                }
                return new Valeur.Liste(lignes);
            }

            @Override
            public long aujourdhui() {
                return aujourdhui;
            }
        };
    }

    /** Réponses brutes visibles par une condition simple : celles hors groupe, et celles de sa ligne. */
    private Map<String, String> brutesVuesDe(Question question, int rang) {
        Map<String, String> vues = new HashMap<>();
        String suffixe = "[" + rang + "]";
        String groupe = groupeDe(question).map(Section::code).orElse(null);
        brutes.forEach((cle, brute) -> {
            if (!cle.endsWith("]")) {
                vues.put(cle, brute);
            } else if (groupe != null && cle.endsWith(suffixe)) {
                String base = cle.substring(0, cle.length() - suffixe.length());
                groupeDe(parCode.get(base)).filter(section -> section.code().equals(groupe))
                        .ifPresent(section -> vues.put(base, brute));
            }
        });
        return vues;
    }

    private Optional<Section> groupeDe(Question question) {
        return question.section().flatMap(version::section).filter(Section::repetable);
    }

    private void signaler(String cle, String nature, String code, MotifDeRefus motif) {
        anomalies.add(new EvaluationDuFormulaire.Anomalie(cle, nature, code, motif));
    }
}
