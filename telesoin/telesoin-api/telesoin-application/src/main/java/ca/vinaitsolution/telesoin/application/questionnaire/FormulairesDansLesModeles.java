package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ApplicabiliteDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ConditionDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.OptionDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ProprietesDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ProvenanceDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.QuestionDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.SectionDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ValidationDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotProvenanceQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProvenanceQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * Les formulaires dans les modèles de paramétrage (DYN-06, DYN-07).
 *
 * <p><strong>La capture prend la dernière version publiée</strong>, non le brouillon : c'est elle que
 * les usagers et les intervenants du pilote remplissent, donc l'instrument éprouvé, alors que le
 * brouillon peut être une refonte inachevée. Un formulaire jamais publié n'est pas capturé.
 *
 * <p><strong>L'application crée un brouillon</strong>, jamais une version publiée. Publier présente
 * le formulaire à des usagers ou en fait une fiche clinique : c'est un geste du pilotage clinique de
 * l'établissement, qui relit, ajuste et publie. Une publication faite par l'exploitation l'en
 * priverait, et contournerait la vérification du droit d'usage, qui a lieu à la publication.
 *
 * <p>La provenance suit le formulaire, sans la confirmation du droit d'usage : un instrument sous
 * licence reste impubliable dans la cible tant qu'elle n'a pas confirmé son propre droit.
 *
 * <p>Les options d'une question tirée d'un référentiel sont copiées dans le formulaire (DYN-07) : le
 * brouillon ne référence aucune valeur de la cible, et ne peut donc pas en désigner une absente.
 *
 * <p><strong>La définition enrichie voyage</strong> (US-453, ADR-0032) : sections, propriétés des champs
 * (section, condition et calcul exprimés, source de préremplissage), validations croisées et règle
 * d'applicabilité. À l'application, tout est vérifié comme à la conception, avant d'écrire : chaque expression est
 * analysée de nouveau par le langage borné du moteur; la structure doit être celle qu'une publication
 * accepterait; chaque source doit être déclarée au catalogue; chaque code d'applicabilité doit exister dans la
 * cible. Un refus est une ligne motivée du rapport, et la cible reste intacte.
 */
public class FormulairesDansLesModeles implements VoletDeModele<FormulaireDeModele> {

    static final String CATEGORIE = "formulaire";

    private final DepotRedactionQuestionnaires redaction;
    private final DepotProvenanceQuestionnaires provenances;
    private final Verifications verifications;
    private final Clock horloge;

    /**
     * Ce que l'application d'un formulaire enrichi vérifie dans la cible : les sources de préremplissage
     * déclarées, et les codes d'applicabilité qu'elle connaît.
     */
    public record Verifications(CatalogueDesSourcesDuDossier sources, DimensionsDeCiblage dimensions) {
    }

    /**
     * Sans catalogue ni annuaire : aucune source ne se préremplit et seule une applicabilité universelle
     * s'applique — le refus par défaut de tout ce qui ne se vérifie pas.
     */
    public FormulairesDansLesModeles(DepotRedactionQuestionnaires redaction,
                                     DepotProvenanceQuestionnaires provenances, Clock horloge) {
        this(redaction, provenances, new Verifications(CatalogueDesSourcesDuDossier.vide(), null), horloge);
    }

    public FormulairesDansLesModeles(DepotRedactionQuestionnaires redaction,
                                     DepotProvenanceQuestionnaires provenances, Verifications verifications,
                                     Clock horloge) {
        this.redaction = redaction;
        this.provenances = provenances;
        this.verifications = verifications;
        this.horloge = horloge;
    }

    @Override
    public List<FormulaireDeModele> capturer(IdentifiantEtablissement source) {
        ContexteAutorisation lecture = ContexteAutorisation.systeme(source);
        List<FormulaireDeModele> formulaires = new ArrayList<>();
        for (BrouillonQuestionnaire brouillon : brouillonsDe(lecture)) {
            redaction.versions(lecture, brouillon.code()).stream()
                    .max(Comparator.comparingInt(VersionQuestionnaire::numeroVersion))
                    .ifPresent(version -> formulaires.add(versModele(version,
                            provenances.provenanceDe(lecture, version.code()))));
        }
        return formulaires;
    }

    @Override
    public Ligne appliquer(IdentifiantEtablissement cible, FormulaireDeModele formulaire, Application application) {
        try {
            return ecrire(ContexteAutorisation.systeme(cible), formulaire, application);
        } catch (RegleMetierViolee refus) {
            return new Ligne(CATEGORIE, formulaire.code(), Issue.REFUSE, refus.getMessage());
        }
    }

    /** Tout est validé avant d'écrire : un élément refusé ne laisse rien de partiel dans la cible. */
    private Ligne ecrire(ContexteAutorisation ecriture, FormulaireDeModele formulaire, Application application) {
        BrouillonQuestionnaire candidat = brouillonDe(ecriture.etablissement(), formulaire, application.auteur());
        Optional<ProvenanceQuestionnaire> existante = provenances.provenanceDe(ecriture, candidat.code());
        Optional<ProvenanceQuestionnaire> provenance = provenanceDe(candidat, formulaire.provenance(), existante);
        exigerApplicable(ecriture, candidat);
        Optional<BrouillonQuestionnaire> existant = redaction.brouillon(ecriture, candidat.code());
        boolean inchange = existant.isPresent() && identiques(existant.get(), candidat)
                && (provenance.isEmpty() || provenance.equals(existante));
        if (existant.isPresent() && (!application.aligner() || inchange)) {
            return new Ligne(CATEGORIE, candidat.code(), Issue.DEJA_PRESENT, "");
        }
        redaction.enregistrerBrouillon(candidat);
        provenance.ifPresent(provenances::enregistrer);
        return new Ligne(CATEGORIE, candidat.code(), existant.isPresent() ? Issue.ALIGNE : Issue.AJOUTE, "");
    }

    private BrouillonQuestionnaire brouillonDe(IdentifiantEtablissement cible, FormulaireDeModele formulaire,
                                              String auteur) {
        BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.creer(formulaire.code(), cible, formulaire.titre(),
                auteur, horloge.instant());
        brouillon.definirLesQuestions(formulaire.questions().stream().map(FormulairesDansLesModeles::versQuestion)
                .toList(), auteur, horloge.instant());
        brouillon.destiner(enumeration(Destination.class, formulaire.destination(), "la destination"), auteur, horloge.instant());
        brouillon.structurer(formulaire.sections().stream().map(FormulairesDansLesModeles::versSection).toList(),
                formulaire.validations().stream().map(FormulairesDansLesModeles::versValidation).toList(),
                auteur, horloge.instant());
        brouillon.rendreApplicable(versApplicabilite(formulaire.applicabilite()), auteur, horloge.instant());
        return brouillon;
    }

    /**
     * Les vérifications de la conception, rejouées dans la cible avant d'écrire : la structure qu'une publication
     * accepterait (essai sans enregistrement), les sources déclarées, les codes d'applicabilité connus.
     */
    private void exigerApplicable(ContexteAutorisation ecriture, BrouillonQuestionnaire candidat) {
        candidat.publier(1, horloge.instant());
        verifications.sources().exigerConnues(candidat.questions());
        if (candidat.applicabilite().estUniverselle()) {
            return;
        }
        if (verifications.dimensions() == null) {
            throw new RegleMetierViolee("refus.application.questionnaire.aucun-annuaire-etablissement-verifie-regle",
                    "Aucun annuaire de l'établissement ne vérifie la règle d'applicabilité de "
                    + "ce formulaire : elle ne s'applique pas.");
        }
        verifications.dimensions().exigerConnues(ecriture, candidat.applicabilite());
    }

    /** La confirmation du droit d'usage que la cible a déjà obtenue est conservée, jamais importée. */
    private static Optional<ProvenanceQuestionnaire> provenanceDe(BrouillonQuestionnaire brouillon,
                                                                  ProvenanceDeModele declaree,
                                                                  Optional<ProvenanceQuestionnaire> existante) {
        if (declaree == null) {
            return Optional.empty();
        }
        return Optional.of(new ProvenanceQuestionnaire(brouillon.code(), brouillon.etablissement(),
                enumeration(Licence.class, declaree.licence(), "la licence"), declaree.source(), declaree.reference(),
                existante.map(ProvenanceQuestionnaire::confirmePar).orElse(null),
                existante.map(ProvenanceQuestionnaire::confirmeA).orElse(null)));
    }

    private static boolean identiques(BrouillonQuestionnaire existant, BrouillonQuestionnaire candidat) {
        return existant.titre().equals(candidat.titre()) && existant.destination() == candidat.destination()
                && existant.questions().equals(candidat.questions())
                && existant.sections().equals(candidat.sections())
                && existant.validations().equals(candidat.validations())
                && existant.applicabilite().equals(candidat.applicabilite());
    }

    private List<BrouillonQuestionnaire> brouillonsDe(ContexteAutorisation lecture) {
        List<BrouillonQuestionnaire> brouillons = new ArrayList<>();
        Page<BrouillonQuestionnaire> page = redaction.brouillons(lecture, new Pagination(0, Pagination.TAILLE_MAXIMALE));
        brouillons.addAll(page.elements());
        while (page.aUnePageSuivante()) {
            page = redaction.brouillons(lecture, new Pagination(page.numeroPage() + 1, Pagination.TAILLE_MAXIMALE));
            brouillons.addAll(page.elements());
        }
        return brouillons;
    }

    private static FormulaireDeModele versModele(VersionQuestionnaire version,
                                                 Optional<ProvenanceQuestionnaire> provenance) {
        return new FormulaireDeModele(version.code(), version.titre(), version.destination().name(),
                version.questions().stream().map(FormulairesDansLesModeles::versModele).toList(),
                provenance.map(declaree -> new ProvenanceDeModele(declaree.licence().name(), declaree.source(),
                        declaree.reference())).orElse(null),
                version.sections().stream().map(section -> new SectionDeModele(section.code(), section.libelle(),
                        section.repetable(), section.maximum())).toList(),
                version.validations().stream().map(validation -> new ValidationDeModele(validation.code(),
                        validation.expression().source(), validation.message(), validation.codeQuestion())).toList(),
                versModele(version.applicabilite()));
    }

    private static ApplicabiliteDeModele versModele(Applicabilite applicabilite) {
        if (applicabilite.estUniverselle()) {
            return null;
        }
        return new ApplicabiliteDeModele(applicabilite.professions(), applicabilite.roles(),
                applicabilite.services(), applicabilite.programmes(), applicabilite.territoires(),
                applicabilite.contextes());
    }

    private static ProprietesDeModele versModele(ProprietesDuChamp proprietes) {
        if (proprietes.estVide()) {
            return null;
        }
        return new ProprietesDeModele(proprietes.section(),
                proprietes.afficherSiEventuel().map(expression -> expression.source()).orElse(null),
                proprietes.calculEventuel().map(expression -> expression.source()).orElse(null),
                proprietes.source());
    }

    private static Section versSection(SectionDeModele section) {
        return new Section(section.code(), section.libelle(), section.repetable(), section.maximum());
    }

    /** L'expression est analysée de nouveau, par le langage borné du moteur : un texte invalide est un refus. */
    private static ValidationCroisee versValidation(ValidationDeModele validation) {
        return ValidationCroisee.depuis(validation.code(), validation.expression(), validation.message(),
                validation.question());
    }

    private static Applicabilite versApplicabilite(ApplicabiliteDeModele applicabilite) {
        if (applicabilite == null) {
            return Applicabilite.UNIVERSELLE;
        }
        return new Applicabilite(applicabilite.professions(), applicabilite.roles(), applicabilite.services(),
                applicabilite.programmes(), applicabilite.territoires(), applicabilite.contextes());
    }

    private static QuestionDeModele versModele(Question question) {
        return new QuestionDeModele(question.code(), question.libelle(), question.aide(), question.type().name(),
                question.choix().stream().map(choix -> new OptionDeModele(choix.code(), choix.libelle())).toList(),
                question.obligatoire(), question.conditionEventuelle()
                        .map(condition -> new ConditionDeModele(condition.codeQuestion(),
                                List.copyOf(condition.valeursAttendues())))
                        .orElse(null), versModele(question.proprietes()));
    }

    private static Question versQuestion(QuestionDeModele question) {
        ConditionDeModele condition = question.condition();
        ProprietesDeModele proprietes = question.proprietes();
        return new Question(question.code(), question.libelle(), question.aide(),
                enumeration(TypeQuestion.class, question.type(), "le type de question"),
                question.options().stream().map(option -> new Choix(option.code(), option.libelle())).toList(),
                question.obligatoire(),
                condition == null ? null : new ConditionAffichage(condition.question(),
                        new LinkedHashSet<>(condition.valeurs())),
                proprietes == null ? ProprietesDuChamp.AUCUNE : ProprietesDuChamp.depuis(proprietes.section(),
                        proprietes.afficherSi(), proprietes.calcul(), proprietes.source()));
    }

    /** Un nom que le moteur ne connaît pas — modèle capturé par une version antérieure — est un refus motivé. */
    private static <T extends Enum<T>> T enumeration(Class<T> type, String nom, String nature) {
        return Arrays.stream(type.getEnumConstants()).filter(valeur -> valeur.name().equals(nom)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.questionnaire.valeur-inconnue-moteur-formulaires",
                        "Valeur inconnue du moteur de formulaires pour {{nature}} : « {{nom}} ».",
                        ParametreDeRefus.texte("nature", String.valueOf(nature)),
                        ParametreDeRefus.texte("nom", String.valueOf(nom))));
    }
}
