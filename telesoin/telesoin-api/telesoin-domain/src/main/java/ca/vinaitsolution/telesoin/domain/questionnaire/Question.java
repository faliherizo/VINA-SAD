package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Fonctions;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Valeur;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Question d'un questionnaire.
 *
 * <p>Les choix sont validés à la construction : un questionnaire dont un choix serait absent
 * produirait une réponse inexploitable, ce qui ne se découvre qu'en analysant les données — trop
 * tard pour un projet d'évaluation de quatorze mois.
 *
 * <p>Le <strong>texte d'aide</strong> est repris du filtre d'orientation du socle existant, dont le
 * modèle de question porte une {@code description} à côté de son {@code texte}. Il sert à ce qu'une
 * question reste courte tout en demeurant compréhensible : « Vos sécrétions ont-elles changé de
 * couleur ? » se pose en une ligne, et l'explication de ce qu'on entend par là se lit dessous, par
 * qui en a besoin. Reformuler la question pour y loger l'explication produit des libellés que
 * personne ne lit jusqu'au bout.
 *
 * <p>Les {@link ProprietesDuChamp propriétés du champ} (lot A3, ADR-0032) ajoutent la section, la
 * condition et le calcul déclaratifs, et la source de préremplissage. Une question publiée avant le
 * lot n'en a aucune, et se relit à l'identique.
 */
public record Question(String code, String libelle, String aide, TypeQuestion type,
                       List<Choix> choix, boolean obligatoire, ConditionAffichage condition,
                       ProprietesDuChamp proprietes) {

    public Question {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-question-obligatoire",
                    "Le code d'une question est obligatoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.libelle-question-obligatoire",
                    "Le libellé d'une question est obligatoire.");
        }
        if (type == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.type-question-obligatoire",
                    "Le type d'une question est obligatoire.");
        }
        aide = aide == null || aide.isBlank() ? null : aide.trim();
        choix = choix == null ? List.of() : List.copyOf(choix);

        if (type.exigeDesChoix() && choix.size() < 2) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.question-type-exige-moins-deux-choix",
                    "Une question de type « {{type}} » exige au moins deux choix.",
                    ParametreDeRefus.texte("type", String.valueOf(type.libelle())));
        }
        long codesDistincts = choix.stream().map(Choix::code).distinct().count();
        if (codesDistincts != choix.size()) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.deux-options-reponse-peuvent-partager-meme-code", "Deux options de réponse ne peuvent pas partager le même code : la réponse "
                            + "recueillie serait inattribuable à l'analyse.");
        }
        proprietes = proprietes == null ? ProprietesDuChamp.AUCUNE : proprietes;
        exigerUnCalculCoherent(code, type, choix, obligatoire, proprietes);
        if (condition != null && proprietes.afficherSi() != null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.porte-deux-conditions-affichage-gardez-condition-simple",
                    "« {{code}} » porte deux conditions d'affichage : gardez la condition simple ou l'expression, pas les deux.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }

    /** Question sans propriété du lot A3 — toutes celles publiées avant lui. */
    public Question(String code, String libelle, String aide, TypeQuestion type,
                    List<Choix> choix, boolean obligatoire, ConditionAffichage condition) {
        this(code, libelle, aide, type, choix, obligatoire, condition, ProprietesDuChamp.AUCUNE);
    }

    /** Question toujours posée — la forme la plus courante, et celle qu'on veut par défaut. */
    public Question(String code, String libelle, String aide, TypeQuestion type,
                    List<Choix> choix, boolean obligatoire) {
        this(code, libelle, aide, type, choix, obligatoire, null);
    }

    public static Question ouiNon(String code, String libelle, boolean obligatoire) {
        return new Question(code, libelle, null, TypeQuestion.OUI_NON, List.of(), obligatoire);
    }

    public static Question echelle(String code, String libelle, List<String> graduations) {
        return new Question(code, libelle, null, TypeQuestion.ECHELLE,
                graduations.stream().map(Choix::depuisLeLibelle).toList(), true);
    }

    /**
     * Une valeur calculée ne se saisit pas : elle n'a ni option, ni obligation, ni source, et elle
     * porte son calcul. Inversement, un calcul posé sur une question saisie écraserait la saisie.
     */
    private static void exigerUnCalculCoherent(String code, TypeQuestion type, List<Choix> choix,
                                               boolean obligatoire, ProprietesDuChamp proprietes) {
        if (type != TypeQuestion.CALCUL) {
            if (proprietes.calcul() != null) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.porte-calcul-seule-question-type-valeur-calculee",
                        "« {{code}} » porte un calcul : seule une question de type « Valeur calculée » en porte.",
                        ParametreDeRefus.texte("code", String.valueOf(code)));
            }
            return;
        }
        if (proprietes.calcul() == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.valeur-calculee-dit-comment-calculer-expression-obligatoire",
                    "La valeur calculée « {{code}} » dit comment la calculer : l'expression est obligatoire.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        if (obligatoire || !choix.isEmpty() || proprietes.source() != null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.valeur-calculee-saisit-ni-obligatoire-ni-choix",
                    "La valeur calculée « {{code}} » ne se saisit pas : elle n'est ni obligatoire, ni à choix, ni préremplie.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }

    /** La même question, posée seulement si la condition est satisfaite. */
    public Question conditionnee(ConditionAffichage condition) {
        return new Question(code, libelle, aide, type, choix, obligatoire, condition, proprietes);
    }

    /** La même question, avec les propriétés du lot A3. */
    public Question avec(ProprietesDuChamp nouvelles) {
        return new Question(code, libelle, aide, type, choix, obligatoire, condition, nouvelles);
    }

    public Optional<ConditionAffichage> conditionEventuelle() {
        return Optional.ofNullable(condition);
    }

    /** Code de la section qui contient la question, s'il y en a une. */
    public Optional<String> section() {
        return proprietes.sectionEventuelle();
    }

    /** La question relève-t-elle du seul moteur d'origine, celui que rend l'application mobile ? */
    public boolean estRendueParLeMobile() {
        return type.estRenduParLeMobile() && proprietes.estVide();
    }

    /**
     * La question demande-t-elle à l'appareil d'évaluer une expression (ADR-0140) ? Une question rangée dans une section
     * l'exige aussi, mais par sa version, qui porte alors la section.
     */
    boolean exigeLeLangage() {
        return type == TypeQuestion.CALCUL || proprietes.afficherSiEventuel().isPresent();
    }

    /**
     * Cette question est-elle posée, au vu des réponses déjà données ?
     *
     * <p>Sans condition, elle l'est toujours : c'est le cas de la très grande majorité, et faire
     * porter à l'auteur le poids de déclarer « toujours » n'apporterait rien.
     */
    public boolean estPoseeAvec(Map<String, String> reponses) {
        return condition == null || condition.estSatisfaitePar(reponses);
    }

    public Optional<String> texteDAide() {
        return Optional.ofNullable(aide);
    }

    /** Libellés des options, dans l'ordre de présentation — ce que l'usager lit. */
    public List<String> libellesDesChoix() {
        return choix.stream().map(Choix::libelle).toList();
    }

    /**
     * Une valeur est-elle recevable pour cette question ?
     *
     * <p>La valeur attendue est le <strong>code</strong> de l'option, non son libellé : c'est le
     * code qui est conservé, et c'est lui qui doit rester stable quand la formulation évolue.
     */
    public boolean accepte(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return !obligatoire;
        }
        return switch (type) {
            case OUI_NON -> "OUI".equalsIgnoreCase(valeur) || "NON".equalsIgnoreCase(valeur);
            case ECHELLE, CHOIX_UNIQUE ->
                    choix.stream().anyMatch(option -> option.code().equalsIgnoreCase(valeur));
            case NUMERIQUE -> valeur.matches("-?\\d+([.,]\\d+)?");
            case DATE -> !(Fonctions.jour(valeur.trim()) instanceof Valeur.Nulle);
            case CHOIX_MULTIPLE -> accepteLesCodes(codesChoisis(valeur));
            case TEXTE, CALCUL -> true;
        };
    }

    /** Un choix multiple : au moins un code, chacun offert, aucun répété. */
    private boolean accepteLesCodes(List<String> codes) {
        return !codes.isEmpty() && codes.stream().distinct().count() == codes.size()
                && codes.stream().allMatch(code -> choix.stream().anyMatch(option -> option.code().equals(code)));
    }

    /**
     * Valeur d'une réponse brute dans le langage d'expressions : nombre, jour, booléen (oui/non),
     * liste (choix multiple) ou texte. Une réponse vide ou illisible est « inconnue ».
     */
    public Valeur valeurDe(String brute) {
        if (brute == null || brute.isBlank()) {
            return Valeur.NUL;
        }
        String reponse = brute.trim();
        return switch (type) {
            case NUMERIQUE -> Fonctions.nombreSaisi(reponse);
            case DATE -> Fonctions.jour(reponse);
            case OUI_NON -> ouiNon(reponse);
            case CHOIX_MULTIPLE -> new Valeur.Liste(codesChoisis(reponse).stream()
                    .map(code -> (Valeur) new Valeur.Texte(code)).toList());
            default -> new Valeur.Texte(reponse);
        };
    }

    private static Valeur ouiNon(String reponse) {
        if ("OUI".equalsIgnoreCase(reponse)) {
            return Valeur.VRAI;
        }
        return "NON".equalsIgnoreCase(reponse) ? Valeur.FAUX : Valeur.NUL;
    }

    /** Codes d'un choix multiple, conservé sous la forme « A,B,C ». */
    private static List<String> codesChoisis(String reponse) {
        return Arrays.stream(reponse.split(",")).map(String::trim).filter(code -> !code.isEmpty()).toList();
    }
}
