package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Questionnaire en cours de rédaction par un pilote clinique (section 8 et 10.3 de l'avis :
 * « la création et la modification de questionnaires »).
 *
 * <p>Décision d'architecture AD-22, qui n'invente rien : elle <strong>réplique le régime des
 * protocoles</strong> (AD-15) — brouillon librement modifiable, puis version publiée immuable. Un
 * second modèle de versionnage, propre aux questionnaires, aurait divergé du premier au premier
 * correctif, et l'équipe d'évaluation aurait eu deux histoires différentes à reconstituer.
 *
 * <p>La contrainte qui compte ici est celle de la comparabilité : une réponse reste attachée à la
 * version <em>effectivement présentée</em>. Republier ne réécrit donc jamais le sens d'une réponse
 * déjà donnée.
 */
public final class BrouillonQuestionnaire {

    private final String code;
    private final IdentifiantEtablissement etablissement;

    private String titre;
    private Destination destination = Destination.USAGER;
    private final List<Question> questions = new ArrayList<>();
    private List<Section> sections = List.of();
    private List<ValidationCroisee> validations = List.of();
    private Applicabilite applicabilite = Applicabilite.UNIVERSELLE;
    private String modifiePar;
    private Instant modifieA;

    private BrouillonQuestionnaire(String code, IdentifiantEtablissement etablissement, String titre) {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-questionnaire-obligatoire",
                    "Le code du questionnaire est obligatoire.");
        }
        if (!code.matches("^[A-Z0-9][A-Z0-9-]{1,63}$")) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-questionnaire-doit-etre-majuscules-chiffres-tirets",
                    "Le code du questionnaire doit être en majuscules, chiffres ou tirets — « {{code}} » ne convient pas.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        this.code = code;
        this.etablissement = Objects.requireNonNull(etablissement);
        renommer(titre);
    }

    public static BrouillonQuestionnaire creer(String code, IdentifiantEtablissement etablissement,
                                               String titre, String auteur, Instant maintenant) {
        BrouillonQuestionnaire brouillon = new BrouillonQuestionnaire(code, etablissement, titre);
        brouillon.marquerModifie(auteur, maintenant);
        return brouillon;
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static BrouillonQuestionnaire reconstituer(String code,
                                                      IdentifiantEtablissement etablissement,
                                                      String titre, List<Question> questions,
                                                      String modifiePar, Instant modifieA) {
        BrouillonQuestionnaire brouillon = new BrouillonQuestionnaire(code, etablissement, titre);
        brouillon.questions.addAll(questions == null ? List.of() : questions);
        brouillon.modifiePar = modifiePar;
        brouillon.modifieA = modifieA;
        return brouillon;
    }

    /**
     * Change la destination du formulaire. La version déjà publiée garde la sienne : seule la
     * prochaine publication en hérite.
     */
    public void destiner(Destination nouvelle, String auteur, Instant maintenant) {
        if (nouvelle == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.destination-questionnaire-obligatoire",
                    "La destination d'un questionnaire est obligatoire.");
        }
        this.destination = nouvelle;
        marquerModifie(auteur, maintenant);
    }

    /** Reconstitution de la destination conservée — réservée aux adaptateurs, comme {@link #reconstituer}. */
    public BrouillonQuestionnaire destineA(Destination conservee) {
        this.destination = conservee == null ? Destination.USAGER : conservee;
        return this;
    }

    /**
     * Fixe les sections et les validations croisées (lot A3). Leur cohérence avec les questions est
     * vérifiée à l'essai et à la publication, quand la version se construit : le brouillon, lui, reste
     * librement modifiable dans l'ordre que l'auteur choisit.
     */
    public void structurer(List<Section> nouvellesSections, List<ValidationCroisee> nouvellesValidations,
                           String auteur, Instant maintenant) {
        this.sections = nouvellesSections == null ? List.of() : List.copyOf(nouvellesSections);
        this.validations = nouvellesValidations == null ? List.of() : List.copyOf(nouvellesValidations);
        marquerModifie(auteur, maintenant);
    }

    /** Fixe la règle d'applicabilité (critère 4.9); la prochaine publication en hérite. */
    public void rendreApplicable(Applicabilite nouvelle, String auteur, Instant maintenant) {
        this.applicabilite = nouvelle == null ? Applicabilite.UNIVERSELLE : nouvelle;
        marquerModifie(auteur, maintenant);
    }

    /** Reconstitution des ajouts du lot A3 — réservée aux adaptateurs, comme {@link #reconstituer}. */
    public BrouillonQuestionnaire enrichiDe(List<Section> conservees, List<ValidationCroisee> validationsConservees,
                                            Applicabilite applicabiliteConservee) {
        this.sections = conservees == null ? List.of() : List.copyOf(conservees);
        this.validations = validationsConservees == null ? List.of() : List.copyOf(validationsConservees);
        this.applicabilite = applicabiliteConservee == null ? Applicabilite.UNIVERSELLE : applicabiliteConservee;
        return this;
    }

    public void renommer(String nouveauTitre) {
        if (nouveauTitre == null || nouveauTitre.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.titre-questionnaire-obligatoire",
                    "Le titre du questionnaire est obligatoire.");
        }
        this.titre = nouveauTitre.trim();
    }

    /**
     * Remplace la liste des questions. Les codes doivent rester distincts : deux questions de même
     * code produiraient une réponse qu'on ne saurait pas rattacher, et l'erreur ne se découvrirait
     * qu'à l'analyse des données.
     */
    public void definirLesQuestions(List<Question> nouvelles, String auteur, Instant maintenant) {
        List<Question> retenues = nouvelles == null ? List.of() : nouvelles;
        long distincts = retenues.stream().map(Question::code).distinct().count();
        if (distincts != retenues.size()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.deux-questions-peuvent-partager-meme-code",
                    "Deux questions ne peuvent pas partager le même code.");
        }
        questions.clear();
        questions.addAll(retenues);
        marquerModifie(auteur, maintenant);
    }

    /**
     * Fige le brouillon en une version publiable.
     *
     * <p>Un questionnaire sans question est refusé : publié, il serait présenté à l'usager comme une
     * tâche du jour vide, qu'il ne pourrait ni remplir ni écarter.
     */
    public VersionQuestionnaire publier(int numeroVersion, Instant maintenant) {
        if (questions.isEmpty()) {
            throw new RegleMetierViolee(
                    "refus.domaine.questionnaire.questionnaire-publiable-comporte-moins-question", "Un questionnaire publiable comporte au moins une question.");
        }
        return new VersionQuestionnaire(code, numeroVersion, titre, List.copyOf(questions), List.of(),
                maintenant, destination, sections, validations, applicabilite);
    }

    private void marquerModifie(String auteur, Instant maintenant) {
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.modification-questionnaire-toujours-imputable",
                    "La modification d'un questionnaire est toujours imputable.");
        }
        this.modifiePar = auteur;
        this.modifieA = Objects.requireNonNull(maintenant);
    }

    public String code() {
        return code;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String titre() {
        return titre;
    }

    public Destination destination() {
        return destination;
    }

    public List<Question> questions() {
        return Collections.unmodifiableList(questions);
    }

    public List<Section> sections() {
        return sections;
    }

    public List<ValidationCroisee> validations() {
        return validations;
    }

    public Applicabilite applicabilite() {
        return applicabilite;
    }

    public String modifiePar() {
        return modifiePar;
    }

    public Instant modifieA() {
        return modifieA;
    }
}
