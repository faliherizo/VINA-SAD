package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.RegleReponse;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de rédaction et de publication des questionnaires. */
@Repository
public class DepotRedactionQuestionnairesJpa implements DepotRedactionQuestionnaires {

    private final Repositories.QuestionnaireBrouillonRepository brouillons;
    private final Repositories.QuestionnaireRepository versions;

    public DepotRedactionQuestionnairesJpa(Repositories.QuestionnaireBrouillonRepository brouillons,
                                           Repositories.QuestionnaireRepository versions) {
        this.brouillons = brouillons;
        this.versions = versions;
    }

    @Override
    @Transactional
    public void enregistrerBrouillon(BrouillonQuestionnaire brouillon) {
        QuestionnaireBrouillonJpa entite = brouillons
                .findByCodeAndEtablissement(brouillon.code(), brouillon.etablissement().code())
                .orElseGet(QuestionnaireBrouillonJpa::new);

        entite.setCode(brouillon.code());
        entite.setEtablissement(brouillon.etablissement().code());
        entite.setTitre(brouillon.titre());
        entite.setDestination(brouillon.destination());
        entite.setModifiePar(brouillon.modifiePar());
        entite.setModifieA(brouillon.modifieA());
        entite.setEnrichissement(DefinitionEnrichieJson.ecrire(brouillon.questions(), brouillon.sections(),
                brouillon.validations(), brouillon.applicabilite()));

        entite.getQuestions().clear();
        for (Question question : brouillon.questions()) {
            QuestionBrouillonJpa ligne = new QuestionBrouillonJpa();
            ligne.setCode(question.code());
            ligne.setLibelle(question.libelle());
            ligne.setType(question.type());
            ligne.setChoix(question.choix().isEmpty() ? null
                    : question.choix().stream()
                            .map(choix -> choix.code() + QuestionBrouillonJpa.SEPARATEUR_CODE
                                    + choix.libelle())
                            .collect(java.util.stream.Collectors.joining(
                                    QuestionBrouillonJpa.SEPARATEUR)));
            ligne.setAide(question.aide());
            ligne.setObligatoire(question.obligatoire());
            question.conditionEventuelle().ifPresent(condition -> {
                ligne.setConditionQuestion(condition.codeQuestion());
                ligne.setConditionValeurs(String.join(",", condition.valeursAttendues()));
            });
            entite.getQuestions().add(ligne);
        }

        brouillons.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BrouillonQuestionnaire> brouillon(ContexteAutorisation contexte, String code) {
        return brouillons.findByCodeAndEtablissement(normaliser(code),
                contexte.etablissement().code()).map(DepotRedactionQuestionnairesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BrouillonQuestionnaire> brouillons(ContexteAutorisation contexte,
                                                   Pagination pagination) {
        var resultat = brouillons.findByEtablissementOrderByCodeAsc(contexte.etablissement().code(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(resultat.getContent().stream()
                        .map(DepotRedactionQuestionnairesJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional
    public void abandonnerBrouillon(ContexteAutorisation contexte, String code) {
        // Appel direct, non par référence de méthode : AucuneSuppressionPhysiqueArchitectureTest doit le voir.
        var brouillon = brouillons.findByCodeAndEtablissement(normaliser(code), contexte.etablissement().code());
        if (brouillon.isPresent()) {
            brouillons.delete(brouillon.get());
        }
    }

    @Override
    @Transactional
    public void publier(ContexteAutorisation contexte, VersionQuestionnaire version) {
        QuestionnaireJpa entite = new QuestionnaireJpa();
        entite.setCode(version.code());
        entite.setNumeroVersion(version.numeroVersion());
        entite.setTitre(version.titre());
        entite.setEntreeEnVigueur(version.entreeEnVigueur());
        entite.setEtablissement(contexte.etablissement().code());
        entite.setDestination(version.destination());
        entite.setEnrichissement(DefinitionEnrichieJson.ecrire(version.questions(), version.sections(),
                version.validations(), version.applicabilite()));

        for (Question question : version.questions()) {
            QuestionnaireJpa.QuestionJpa ligne = new QuestionnaireJpa.QuestionJpa();
            ligne.setQuestionnaire(entite);
            ligne.setCode(question.code());
            ligne.setLibelle(question.libelle());
            ligne.setType(question.type());
            ligne.setAide(question.aide());
            ligne.setObligatoire(question.obligatoire());
            ligne.setChoix(question.choix().stream().map(choix -> {
                QuestionnaireJpa.ChoixJpa option = new QuestionnaireJpa.ChoixJpa();
                option.setCode(choix.code());
                option.setLibelle(choix.libelle());
                return option;
            }).collect(java.util.stream.Collectors.toCollection(ArrayList::new)));
            // Sans la condition, une version publiée poserait toutes ses questions conditionnelles
            // et en exigerait certaines qui ne s'appliquent pas : le parcours adaptatif se perdait
            // ici, entre le brouillon (qui la garde) et la relecture (qui la lit).
            question.conditionEventuelle().ifPresent(condition -> {
                ligne.setConditionQuestion(condition.codeQuestion());
                ligne.setConditionValeurs(String.join(",", condition.valeursAttendues()));
            });
            entite.getQuestions().add(ligne);
        }

        for (RegleReponse regle : version.regles()) {
            QuestionnaireJpa.RegleReponseJpa ligne = new QuestionnaireJpa.RegleReponseJpa();
            ligne.setCode(regle.code());
            ligne.setCodeQuestion(regle.codeQuestion());
            ligne.setValeurs(String.join(",", regle.valeursDeclenchantes()));
            ligne.setConsigne(regle.consigne());
            ligne.setDelaiMinutes(regle.delai().toMinutes());
            entite.getRegles().add(ligne);
        }

        versions.save(entite);
    }

    /** Le numéro suit celui du catalogue commun quand l'établissement en reprend le code. */
    @Override
    @Transactional(readOnly = true)
    public int prochainNumeroDeVersion(ContexteAutorisation contexte, String code) {
        return versions.historique(contexte.etablissement().code(), normaliser(code), Limit.of(1)).stream()
                .findFirst().map(entite -> entite.getNumeroVersion() + 1).orElse(1);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionQuestionnaire> versions(ContexteAutorisation contexte, String code) {
        return versions.historique(contexte.etablissement().code(), normaliser(code), Limit.of(50)).stream()
                .map(DepotsEspaceUsagerJpa::versDomaine).toList();
    }

    /**
     * Relit les options sérialisées. Une entrée sans séparateur de code provient d'un brouillon
     * antérieur à la distinction code/libellé : son libellé sert alors des deux, ce qui préserve la
     * relecture sans réécrire l'historique.
     */
    private static List<Choix> versChoix(String serialise) {
        if (serialise == null || serialise.isEmpty()) {
            return List.of();
        }
        return java.util.Arrays.stream(serialise.split(QuestionBrouillonJpa.SEPARATEUR, -1))
                .filter(entree -> !entree.isBlank())
                .map(entree -> {
                    int separation = entree.indexOf(QuestionBrouillonJpa.SEPARATEUR_CODE);
                    return separation < 0
                            ? Choix.depuisLeLibelle(entree)
                            : new Choix(entree.substring(0, separation),
                                    entree.substring(separation + 1));
                })
                .toList();
    }

    private static String normaliser(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    /** Relit la condition d'affichage. Absente pour la très grande majorité des questions. */
    private static ConditionAffichage conditionDe(QuestionBrouillonJpa ligne) {
        String source = ligne.getConditionQuestion();
        if (source == null || source.isBlank()) {
            return null;
        }
        java.util.Set<String> valeurs = new java.util.LinkedHashSet<>(
                java.util.Arrays.stream(String.valueOf(ligne.getConditionValeurs()).split(","))
                        .map(String::trim).filter(valeur -> !valeur.isEmpty()).toList());
        return new ConditionAffichage(source, valeurs);
    }

    private static BrouillonQuestionnaire versDomaine(QuestionnaireBrouillonJpa entite) {
        DefinitionEnrichieJson.Lue enrichie = DefinitionEnrichieJson.lire(entite.getEnrichissement());
        List<Question> questions = entite.getQuestions().stream()
                .map(ligne -> new Question(ligne.getCode(), ligne.getLibelle(), ligne.getAide(),
                        ligne.getType(), versChoix(ligne.getChoix()), ligne.isObligatoire(),
                        conditionDe(ligne), enrichie.proprietesDe(ligne.getCode())))
                .toList();

        return BrouillonQuestionnaire.reconstituer(entite.getCode(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getTitre(),
                questions, entite.getModifiePar(), entite.getModifieA())
                .destineA(entite.getDestination())
                .enrichiDe(enrichie.sections(), enrichie.validations(), enrichie.applicabilite());
    }
}
