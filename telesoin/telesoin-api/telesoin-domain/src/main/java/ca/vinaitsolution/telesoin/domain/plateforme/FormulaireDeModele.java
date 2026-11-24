package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.List;
import java.util.Set;

/**
 * Un formulaire capturé dans un modèle de paramétrage (DYN-06, DYN-07) : la dernière version que
 * l'établissement pilote a publiée, sa destination et sa provenance, et — depuis US-453 — sa définition
 * enrichie (ADR-0032) : sections, propriétés de chaque champ (section, condition et calcul exprimés, source de
 * préremplissage), validations croisées et règle d'applicabilité.
 *
 * <p>Document propre au modèle plutôt que les types du moteur de formulaires, pour deux raisons. Un
 * modèle capturé aujourd'hui doit encore se relire quand le moteur aura évolué; et le module socle
 * des modèles ne dépend pas du module optionnel des questionnaires — c'est ce dernier qui traduit,
 * dans les deux sens. Les expressions y voyagent donc sous leur texte source, analysées de nouveau — et
 * bornées — à l'application.
 *
 * <p>Un modèle capturé avant US-453 se relit sans définition enrichie : aucune section, aucune validation,
 * aucune propriété, applicabilité universelle.
 *
 * @param destination   {@code USAGER} ou {@code INTERVENANT}, tel que le moteur le nomme
 * @param provenance    ce que le pilote a déclaré de l'origine du formulaire, ou {@code null} s'il n'a
 *                      rien déclaré
 * @param applicabilite la règle d'applicabilité, ou {@code null} si le formulaire s'applique partout
 */
public record FormulaireDeModele(String code, String titre, String destination, List<QuestionDeModele> questions,
                                 ProvenanceDeModele provenance, List<SectionDeModele> sections,
                                 List<ValidationDeModele> validations, ApplicabiliteDeModele applicabilite) {

    public FormulaireDeModele {
        questions = List.copyOf(questions == null ? List.of() : questions);
        sections = List.copyOf(sections == null ? List.of() : sections);
        validations = List.copyOf(validations == null ? List.of() : validations);
    }

    /** Formulaire sans définition enrichie — la forme de toute capture antérieure à US-453. */
    public FormulaireDeModele(String code, String titre, String destination, List<QuestionDeModele> questions,
                              ProvenanceDeModele provenance) {
        this(code, titre, destination, questions, provenance, List.of(), List.of(), null);
    }

    /**
     * Une question, avec ses options copiées, sa condition d'affichage simple éventuelle et ses propriétés
     * enrichies éventuelles ({@code null} : aucune).
     */
    public record QuestionDeModele(String code, String libelle, String aide, String type, List<OptionDeModele> options,
                                   boolean obligatoire, ConditionDeModele condition, ProprietesDeModele proprietes) {

        public QuestionDeModele {
            options = List.copyOf(options == null ? List.of() : options);
        }

        /** Question sans propriété enrichie. */
        public QuestionDeModele(String code, String libelle, String aide, String type, List<OptionDeModele> options,
                                boolean obligatoire, ConditionDeModele condition) {
            this(code, libelle, aide, type, options, obligatoire, condition, null);
        }
    }

    /** Une option de réponse : code stable et libellé. */
    public record OptionDeModele(String code, String libelle) {
    }

    /** La question n'est posée que si la réponse à {@code question} est l'une des {@code valeurs}. */
    public record ConditionDeModele(String question, List<String> valeurs) {

        public ConditionDeModele {
            valeurs = List.copyOf(valeurs == null ? List.of() : valeurs);
        }
    }

    /**
     * Propriétés enrichies d'un champ : section qui le contient, condition d'affichage et calcul exprimés dans le
     * langage borné du moteur (texte source), source de préremplissage. Chacune peut manquer.
     */
    public record ProprietesDeModele(String section, String afficherSi, String calcul, String source) {
    }

    /** Une section, répétable ou non, et son nombre maximal d'occurrences. */
    public record SectionDeModele(String code, String libelle, boolean repetable, int maximum) {
    }

    /** Une validation croisée : son expression (texte source), son message, la question qui l'affiche. */
    public record ValidationDeModele(String code, String expression, String message, String question) {
    }

    /** La règle d'applicabilité, par dimension ; une dimension vide ne restreint rien. */
    public record ApplicabiliteDeModele(Set<String> professions, Set<String> roles, Set<String> services,
                                        Set<String> programmes, Set<String> territoires, Set<String> contextes) {

        public ApplicabiliteDeModele {
            professions = Set.copyOf(professions == null ? Set.of() : professions);
            roles = Set.copyOf(roles == null ? Set.of() : roles);
            services = Set.copyOf(services == null ? Set.of() : services);
            programmes = Set.copyOf(programmes == null ? Set.of() : programmes);
            territoires = Set.copyOf(territoires == null ? Set.of() : territoires);
            contextes = Set.copyOf(contextes == null ? Set.of() : contextes);
        }
    }

    /**
     * Régime de droits déclaré par le pilote. La confirmation du droit d'usage n'en fait jamais
     * partie : elle engage l'établissement qui l'a obtenue, et nul autre.
     */
    public record ProvenanceDeModele(String licence, String source, String reference) {
    }
}
