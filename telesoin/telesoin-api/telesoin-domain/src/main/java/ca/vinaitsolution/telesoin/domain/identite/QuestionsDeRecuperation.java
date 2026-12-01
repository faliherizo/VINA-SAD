package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Questions de récupération, rédigées par la personne elle-même.
 *
 * <p><strong>Ce n'est pas un facteur d'authentification, et cela ne doit jamais le devenir.</strong>
 * Une connaissance partagée se devine, se trouve, ou se connaît : en santé, un proche aidant ou un
 * collègue de longue date répondrait souvent juste. Les organismes de normalisation ont d'ailleurs
 * cessé de les admettre comme moyen de récupération pour les accès de niveau élevé.
 *
 * <p>Elles servent donc à une seule chose : <strong>gager une demande que l'administration
 * achève</strong>. Répondre juste ne déverrouille rien — cela atteste seulement, auprès de la
 * personne qui traitera la demande, que le demandeur savait ce qu'il prétendait savoir.
 *
 * <p>Trois précautions en découlent, et chacune corrige un défaut connu de ce mécanisme :
 *
 * <ol>
 *   <li><strong>Les questions sont écrites par l'intéressé.</strong> Une liste imposée pousse vers
 *       « nom de jeune fille de votre mère », dont la réponse figure dans un acte d'état civil ;</li>
 *   <li><strong>Les réponses sont empreintes</strong>, comme un mot de passe. Conservées en clair,
 *       elles seraient lisibles par qui accède à la base — et souvent réutilisées ailleurs ;</li>
 *   <li><strong>Les tentatives sont comptées.</strong> Trois questions à réponse courte se
 *       devinent par force, et sans verrou le mécanisme serait plus faible que le mot de passe
 *       qu'il sert à retrouver.</li>
 * </ol>
 */
public final class QuestionsDeRecuperation {

    /** En deçà, une seule bonne réponse suffirait à gager une demande. */
    public static final int MINIMUM = 3;

    public static final int MAXIMUM = 5;

    /** Assez court pour être écrit, assez long pour ne pas être une devinette. */
    public static final int LONGUEUR_MINIMALE_DE_REPONSE = 3;

    public static final int ECHECS_AVANT_VERROUILLAGE = CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE;
    public static final Duration DUREE_DE_VERROUILLAGE = Duration.ofHours(1);

    /** Une question et l'empreinte de sa réponse. La réponse elle-même n'est jamais conservée. */
    public record Question(String enonce, String empreinteDeLaReponse) {

        public Question {
            if (enonce == null || enonce.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.identite.question-recuperation-porte-enonce",
                        "Une question de récupération porte un énoncé.");
            }
            enonce = enonce.trim();
            if (empreinteDeLaReponse == null || empreinteDeLaReponse.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.identite.question-sans-reponse-gage-rien",
                        "Une question sans réponse ne gage rien.");
            }
        }
    }

    private final String identifiantCompte;
    private final List<Question> questions;
    private int echecsConsecutifs;
    private Instant verrouilleJusqua;

    private QuestionsDeRecuperation(String identifiantCompte, List<Question> questions) {
        this.identifiantCompte = identifiantCompte;
        this.questions = new ArrayList<>(questions);
    }

    /** Ce qu'une personne soumet : son énoncé, et sa réponse en clair. */
    public record Redaction(String enonce, String reponse) {
    }

    public static QuestionsDeRecuperation definir(String identifiantCompte,
                                                  List<Redaction> redactions,
                                                  EmpreinteMotDePasse empreintes) {
        if (identifiantCompte == null || identifiantCompte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.questions-rattachent-compte",
                    "Ces questions se rattachent à un compte.");
        }
        List<Redaction> proposees = redactions == null ? List.of() : redactions;
        if (proposees.size() < MINIMUM || proposees.size() > MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.identite.redigez-entre-questions",
                    "Rédigez entre {{minimum}} et {{maximum}} questions.",
                    ParametreDeRefus.texte("minimum", String.valueOf(MINIMUM)),
                    ParametreDeRefus.texte("maximum", String.valueOf(MAXIMUM)));
        }

        List<Question> retenues = new ArrayList<>();
        List<String> enonces = new ArrayList<>();
        for (Redaction redaction : proposees) {
            String reponse = normaliser(redaction.reponse());
            if (reponse.length() < LONGUEUR_MINIMALE_DE_REPONSE) {
                throw new RegleMetierViolee("refus.domaine.identite.reponse-moins-caracteres-sinon-devine",
                        "Une réponse d'au moins {{longueurMinimaleDeReponse}} caractères, sinon elle se devine.",
                        ParametreDeRefus.texte("longueurMinimaleDeReponse", String.valueOf(LONGUEUR_MINIMALE_DE_REPONSE)));
            }
            String enonce = redaction.enonce() == null ? "" : redaction.enonce().trim();
            if (enonces.contains(enonce.toLowerCase(Locale.FRENCH))) {
                // Deux fois la même question ne compte que pour une : on croirait avoir trois
                // gages là où l'on en a deux.
                throw new RegleMetierViolee("refus.domaine.identite.deux-questions-identiques-valent-mieux",
                        "Deux questions identiques ne valent pas mieux qu'une.");
            }
            enonces.add(enonce.toLowerCase(Locale.FRENCH));
            retenues.add(new Question(enonce, empreintes.calculer(reponse)));
        }
        return new QuestionsDeRecuperation(identifiantCompte, retenues);
    }

    public static QuestionsDeRecuperation reconstituer(String identifiantCompte,
                                                       List<Question> questions,
                                                       int echecsConsecutifs,
                                                       Instant verrouilleJusqua) {
        QuestionsDeRecuperation relues = new QuestionsDeRecuperation(identifiantCompte,
                questions == null ? List.of() : questions);
        relues.echecsConsecutifs = echecsConsecutifs;
        relues.verrouilleJusqua = verrouilleJusqua;
        return relues;
    }

    public String identifiantCompte() {
        return identifiantCompte;
    }

    public List<Question> questions() {
        return List.copyOf(questions);
    }

    /** Les énoncés seuls : c'est tout ce qu'on montre à qui demande une récupération. */
    public List<String> enonces() {
        return questions.stream().map(Question::enonce).toList();
    }

    public int echecsConsecutifs() {
        return echecsConsecutifs;
    }

    public Instant verrouilleJusqua() {
        return verrouilleJusqua;
    }

    public boolean estVerrouilleA(Instant maintenant) {
        return verrouilleJusqua != null && maintenant.isBefore(verrouilleJusqua);
    }

    /**
     * Toutes les réponses concordent-elles ?
     *
     * <p>Toutes, et non une majorité : le mécanisme ne prétend pas mesurer une vraisemblance, il
     * atteste d'une connaissance. Accepter deux sur trois reviendrait à retirer une question à qui
     * cherche à deviner.
     *
     * <p>Le résultat ne déverrouille rien — il gage une demande que l'administration achèvera.
     */
    public boolean concordent(List<String> reponses, EmpreinteMotDePasse empreintes,
                              Instant maintenant) {
        if (estVerrouilleA(maintenant)) {
            throw new RegleMetierViolee(
                    "refus.domaine.identite.trop-tentatives-adressez-vous-directement-votre", "Trop de tentatives. Adressez-vous directement à votre administration.");
        }
        if (reponses == null || reponses.size() != questions.size()) {
            constaterUnEchec(maintenant);
            return false;
        }

        boolean toutes = true;
        for (int rang = 0; rang < questions.size(); rang++) {
            // Toutes les comparaisons sont faites, même après un premier écart : s'arrêter à la
            // première ferait varier le temps de réponse selon le nombre de bonnes réponses, et
            // permettrait de les trouver une à une.
            if (!empreintes.correspond(normaliser(reponses.get(rang)),
                    questions.get(rang).empreinteDeLaReponse())) {
                toutes = false;
            }
        }

        if (!toutes) {
            constaterUnEchec(maintenant);
            return false;
        }
        echecsConsecutifs = 0;
        verrouilleJusqua = null;
        return true;
    }

    private void constaterUnEchec(Instant maintenant) {
        echecsConsecutifs++;
        if (echecsConsecutifs >= ECHECS_AVANT_VERROUILLAGE) {
            verrouilleJusqua = maintenant.plus(DUREE_DE_VERROUILLAGE);
            echecsConsecutifs = 0;
        }
    }

    /**
     * Met la réponse à plat : minuscules, sans accents, espaces réduits.
     *
     * <p>« Saint-Élie » et « saint elie » désignent le même village. Exiger la casse et les accents
     * ferait échouer des réponses justes — et les gens réessaient alors avec des variantes, ce qui
     * consomme les tentatives que le verrou compte.
     */
    private static String normaliser(String reponse) {
        String propre = reponse == null ? "" : reponse.trim().toLowerCase(Locale.FRENCH);
        return Normalizer.normalize(propre, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("[\\s-]+", " ");
    }
}
