package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Réponses d'un usager à une version donnée de questionnaire.
 *
 * <p>Fait clinique en écriture seule. La validation a lieu à la construction : une réponse
 * incomplète ou portant sur une question inconnue n'entre pas dans le système. Mieux vaut refuser la
 * soumission et demander à l'usager de compléter, que stocker une donnée dont l'analyste découvrira
 * l'inexploitabilité douze mois plus tard.
 *
 * <p>Le mode de collecte est conservé, comme pour les mesures : une réponse saisie par un proche
 * aidant ne s'interprète pas comme une réponse de l'usager lui-même.
 */
public record ReponseQuestionnaire(
        UUID identifiant,
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        String codeQuestionnaire,
        int numeroVersion,
        Instant repondueA,
        String auteur,
        ModeCollecte modeCollecte,
        Map<String, String> reponses) {

    public ReponseQuestionnaire {
        Objects.requireNonNull(identifiant, "L'identifiant de la réponse est obligatoire.");
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.reponse-porte-toujours-son-usager-son",
                    "Une réponse porte toujours son usager et son établissement.");
        }
        if (codeQuestionnaire == null || codeQuestionnaire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.questionnaire-repondu-doit-etre-identifie",
                    "Le questionnaire répondu doit être identifié.");
        }
        if (repondueA == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.horodatage-reponse-obligatoire",
                    "L'horodatage de la réponse est obligatoire.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.auteur-reponse-doit-etre-identifie",
                    "L'auteur de la réponse doit être identifié.");
        }
        if (modeCollecte == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.mode-collecte-obligatoire",
                    "Le mode de collecte est obligatoire.");
        }
        reponses = reponses == null ? Map.of() : Map.copyOf(reponses);
    }

    /**
     * Construit une réponse après l'avoir validée contre la version du questionnaire présentée.
     *
     * @throws RegleMetierViolee si une question obligatoire manque, si un code est inconnu, ou si
     *                           une valeur n'est pas recevable pour le type de sa question
     */
    public static ReponseQuestionnaire soumettre(VersionQuestionnaire version, Soumission soumission) {
        return soumettre(version, soumission, UUID.randomUUID());
    }

    /**
     * Même validation, avec l'identifiant de la fiche fourni par l'appelant.
     *
     * <p>Une version enrichie (lot A3) est évaluée par {@link EvaluateurDeFormulaire} : conditions et
     * calculs déclaratifs, groupes répétables, validations croisées. Les valeurs calculées sont
     * <strong>recalculées ici</strong> et remplacent ce que le client aurait envoyé : c'est le serveur
     * qui fait foi.
     */
    public static ReponseQuestionnaire soumettre(VersionQuestionnaire version, Soumission soumission,
                                                 UUID identifiant) {
        if (!version.estEnrichie()) {
            validerSelonLeMoteurDOrigine(version, soumission);
            return nouvelle(identifiant, version, soumission, soumission.reponses());
        }
        EvaluationDuFormulaire evaluation = EvaluateurDeFormulaire.evaluer(version, soumission.reponses(),
                soumission.jour());
        evaluation.exigerValide();
        return nouvelle(identifiant, version, soumission, evaluation.retenues());
    }

    private static ReponseQuestionnaire nouvelle(UUID identifiant, VersionQuestionnaire version, Soumission soumission,
                                                 Map<String, String> reponses) {
        return new ReponseQuestionnaire(identifiant, soumission.usager(), soumission.etablissement(), version.code(),
                version.numeroVersion(), soumission.repondueA(), soumission.auteur(), soumission.modeCollecte(),
                reponses);
    }

    private static void validerSelonLeMoteurDOrigine(VersionQuestionnaire version, Soumission soumission) {
        // Le parcours est recalculé à partir des réponses reçues, jamais tenu pour acquis : le
        // client décide de ce qu'il affiche, le serveur de ce qu'il exige et de ce qu'il accepte.
        List<Question> posees = version.questionsPosees(soumission.reponses());
        List<String> codesPosees = posees.stream().map(Question::code).toList();

        // Une question masquée n'est pas exigible, fût-elle obligatoire : c'est tout l'objet d'un
        // parcours adaptatif. La réclamer rendrait le questionnaire impossible à terminer.
        List<String> manquantes = posees.stream()
                .filter(Question::obligatoire)
                .map(Question::code)
                .filter(code -> estVide(soumission.reponses().get(code)))
                .toList();
        if (!manquantes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.reponse-incomplete",
                    "Réponse incomplète : question(s) obligatoire(s) sans réponse — {{manquantes}}.",
                    ParametreDeRefus.texte("manquantes", String.join(", ", manquantes)));
        }

        for (Map.Entry<String, String> entree : soumission.reponses().entrySet()) {
            Question question = version.question(entree.getKey()).orElseThrow(() ->
                    new RegleMetierViolee("refus.domaine.questionnaire.question-inconnue-questionnaire",
                            "Question inconnue dans ce questionnaire : {{entree}}.",
                            ParametreDeRefus.texte("entree", String.valueOf(entree.getKey()))));
            if (!question.accepte(entree.getValue())) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.reponse-non-recevable",
                        "Réponse non recevable pour « {{question}} ».",
                        ParametreDeRefus.texte("question", String.valueOf(question.libelle())));
            }
            // Répondre à une question que le parcours n'a pas posée contredit le parcours lui-même.
            // Conserver une telle réponse produirait un dossier où l'usager déclare un symptôme
            // qu'on ne lui a jamais demandé — et une analyse qui compte des réponses obtenues de
            // personnes à qui la question n'a pas été posée.
            if (!codesPosees.contains(entree.getKey())) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.etait-posee-parcours",
                        "« {{question}} » n'était pas posée dans ce parcours : {{description}}.",
                        ParametreDeRefus.texte("question", String.valueOf(question.libelle())),
                        ParametreDeRefus.texte("description", String.valueOf(question.conditionEventuelle()
                                                .map(ConditionAffichage::description)
                                                .orElse("elle ne devait pas être présentée"))));
            }
        }
    }

    /**
     * Données d'une soumission, regroupées pour ne pas étaler sept paramètres.
     *
     * @param jour date du jour au calendrier de l'établissement, lue par {@code aujourdhui()} dans les
     *             expressions d'un formulaire enrichi
     */
    public record Soumission(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                             Instant repondueA, String auteur, ModeCollecte modeCollecte,
                             Map<String, String> reponses, LocalDate jour) {

        public Soumission {
            reponses = reponses == null ? Map.of() : Map.copyOf(reponses);
            if (jour == null && repondueA != null) {
                jour = LocalDate.ofInstant(repondueA, ZoneOffset.UTC);
            }
        }

        /** Soumission d'un questionnaire du moteur d'origine, qui ne lit pas la date du jour. */
        public Soumission(IdentifiantUsager usager, IdentifiantEtablissement etablissement, Instant repondueA,
                          String auteur, ModeCollecte modeCollecte, Map<String, String> reponses) {
            this(usager, etablissement, repondueA, auteur, modeCollecte, reponses, null);
        }
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    public java.util.Optional<String> reponseA(String codeQuestion) {
        return java.util.Optional.ofNullable(reponses.get(codeQuestion));
    }
}
