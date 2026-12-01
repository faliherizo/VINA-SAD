package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Catalogue des sources déclarées (critère 4.4) : ce qu'un champ peut nommer comme source, et la
 * lecture, au moment d'ouvrir une saisie, des valeurs qui le préremplissent.
 *
 * <p>Une question ne nomme qu'une source du catalogue : un code inconnu est refusé à la rédaction,
 * faute de quoi le champ resterait vide à chaque ouverture sans que personne sache pourquoi.
 */
public class CatalogueDesSourcesDuDossier {

    private final List<SourcesDuDossier> familles;

    public CatalogueDesSourcesDuDossier(List<SourcesDuDossier> familles) {
        this.familles = List.copyOf(familles);
    }

    /** Catalogue sans source : aucune question ne peut alors se préremplir. */
    public static CatalogueDesSourcesDuDossier vide() {
        return new CatalogueDesSourcesDuDossier(List.of());
    }

    public List<SourcesDuDossier.SourceDeclaree> declarees() {
        return familles.stream().flatMap(famille -> famille.declarees().stream()).toList();
    }

    /** Refuse une question qui nomme une source que le catalogue ne déclare pas. */
    public void exigerConnues(List<Question> questions) {
        Set<String> connues = new HashSet<>();
        declarees().forEach(source -> connues.add(source.code()));
        for (Question question : questions) {
            question.proprietes().sourceEventuelle().filter(source -> !connues.contains(source)).ifPresent(source -> {
                throw new RegleMetierViolee("refus.application.questionnaire.preremplit-source-inconnue-catalogue",
                        "« {{question}} » se préremplit d'une source inconnue du catalogue : {{source}}.",
                        ParametreDeRefus.texte("question", String.valueOf(question.code())),
                        ParametreDeRefus.texte("source", String.valueOf(source)));
            });
        }
    }

    /** Valeurs du dossier qui préremplissent la version, par code de question. */
    public Map<String, OrigineDuPreremplissage> preremplir(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                           VersionQuestionnaire version, Instant maintenant) {
        Map<String, String> sourcesParQuestion = new LinkedHashMap<>();
        version.questions().forEach(question -> question.proprietes().sourceEventuelle()
                .ifPresent(source -> sourcesParQuestion.put(question.code(), source)));
        Set<String> demandees = new HashSet<>(sourcesParQuestion.values());
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        if (!demandees.isEmpty()) {
            familles.forEach(famille -> lues.putAll(famille.lire(contexte, usager, demandees, maintenant)));
        }
        Map<String, OrigineDuPreremplissage> parQuestion = new LinkedHashMap<>();
        sourcesParQuestion.forEach((question, source) -> {
            OrigineDuPreremplissage origine = lues.get(source);
            if (origine != null) {
                parQuestion.put(question, origine);
            }
        });
        return parQuestion;
    }
}
