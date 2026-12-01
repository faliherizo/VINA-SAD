package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;

/**
 * Règle de déclenchement d'alerte, exprimée de façon <strong>déclarative</strong>.
 *
 * <p>Décision d'architecture AD-07 : les règles sont des données, pas du code. Un pilote clinique
 * les crée et les modifie depuis l'interface, sans programmation ni déploiement (section 10.3 de
 * l'avis). L'interface est scellée pour que l'ajout d'un type de règle soit une décision explicite,
 * et pour que le moteur d'évaluation soit exhaustif par construction.
 */
public sealed interface RegleAlerte {

    /** Identifiant stable de la règle, recopié dans chaque alerte générée. */
    String code();

    /** Paramètre observé. */
    Parametre parametre();

    /** Niveau de l'alerte produite lorsque la règle se déclenche. */
    NiveauAlerte niveau();

    /** Libellé lisible, présenté à l'intervenant dans le motif de l'alerte. */
    String description();

    /**
     * Valeur hors des bornes du seuil applicable à l'usager.
     *
     * <p>Le seuil n'est pas porté par la règle : il vient du {@link JeuDeSeuils} de l'usager, ce qui
     * permet de personnaliser les bornes sans dupliquer la règle (section 10.2 : « personnaliser les
     * seuils par usager »).
     */
    record HorsSeuil(String code, Parametre parametre, NiveauAlerte niveau) implements RegleAlerte {

        public HorsSeuil {
            validerCodeEtParametre(code, parametre, niveau);
        }

        @Override
        public String description() {
            return parametre.libelle() + " hors des seuils personnalisés de l'usager";
        }
    }

    /**
     * Variation absolue d'un paramètre sur une fenêtre glissante — par exemple « + 2 kg en 3 jours »,
     * signal classique de décompensation d'une insuffisance cardiaque.
     */
    record VariationSurFenetre(String code, Parametre parametre, NiveauAlerte niveau,
                               BigDecimal deltaDeclencheur, Duration fenetre) implements RegleAlerte {

        public VariationSurFenetre {
            validerCodeEtParametre(code, parametre, niveau);
            if (deltaDeclencheur == null || deltaDeclencheur.signum() <= 0) {
                throw new RegleMetierViolee("refus.domaine.protocole.variation-declenchante-doit-etre-strictement-positive",
                        "La variation déclenchante doit être strictement positive.");
            }
            if (fenetre == null || fenetre.isZero() || fenetre.isNegative()) {
                throw new RegleMetierViolee("refus.domaine.protocole.fenetre-observation-doit-etre-strictement-positive",
                        "La fenêtre d'observation doit être strictement positive.");
            }
        }

        @Override
        public String description() {
            return "Variation de %s %s sur %d jour(s)".formatted(
                    deltaDeclencheur.toPlainString(), parametre.uniteCanonique().symbole(), fenetre.toDays());
        }
    }

    /**
     * Absence répétée de mesure — se déclenche sur les occurrences attendues échues sans donnée.
     * C'est la règle qui rend visible un problème d'adhésion ou de connectivité (question 12 de
     * l'avis) plutôt que de le laisser passer en silence.
     */
    record AbsenceDeMesure(String code, Parametre parametre, NiveauAlerte niveau,
                           int occurrencesConsecutives) implements RegleAlerte {

        public AbsenceDeMesure {
            validerCodeEtParametre(code, parametre, niveau);
            if (occurrencesConsecutives < 1) {
                throw new RegleMetierViolee("refus.domaine.protocole.nombre-occurrences-consecutives-doit-etre-moins-1",
                        "Le nombre d'occurrences consécutives doit être d'au moins 1.");
            }
        }

        @Override
        public String description() {
            return "%d mesure(s) de %s attendue(s) et non prise(s)".formatted(
                    occurrencesConsecutives, parametre.libelle().toLowerCase());
        }
    }

    /**
     * Réponse à un questionnaire, dans une fenêtre récente.
     *
     * <p>C'est la moitié manquante de « combiner des mesures physiologiques et des réponses à des
     * questionnaires » (section 10.2). Elle se place dans une {@link Conjonction} : « saturation
     * hors seuil <strong>ET</strong> essoufflement nettement accru depuis hier » n'est pas la même
     * chose que deux alertes séparées — c'est la conjonction qui distingue une décompensation d'une
     * simple mesure basse chez quelqu'un qui va bien.
     *
     * <p>Le <strong>paramètre</strong> qu'elle porte n'est pas ce qu'elle observe : c'est celui de
     * l'alerte composée, recopié pour que le signalement reste rattaché à une grandeur mesurée. Une
     * alerte sans paramètre serait inclassable dans une file où l'intervenante trie par nature de
     * problème.
     *
     * <p>La <strong>fenêtre</strong> est indispensable : sans elle, une réponse donnée trois
     * semaines plus tôt continuerait d'armer la règle indéfiniment, et l'alerte se déclencherait
     * sur une mesure sans rapport avec l'épisode qui l'avait motivée.
     */
    record ReponseAuQuestionnaire(String code, Parametre parametre, NiveauAlerte niveau,
                                  String codeQuestionnaire, String codeQuestion,
                                  Set<String> valeursDeclenchantes, Duration fenetre,
                                  boolean exigeMesureHorsSeuil)
            implements RegleAlerte {

        public ReponseAuQuestionnaire {
            validerCodeEtParametre(code, parametre, niveau);
            if (codeQuestionnaire == null || codeQuestionnaire.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.protocole.regle-designe-toujours-questionnaire",
                        "La règle désigne toujours son questionnaire.");
            }
            if (codeQuestion == null || codeQuestion.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.protocole.regle-designe-toujours-question",
                        "La règle désigne toujours sa question.");
            }
            codeQuestionnaire = codeQuestionnaire.trim();
            codeQuestion = codeQuestion.trim();
            valeursDeclenchantes = valeursDeclenchantes == null
                    ? Set.of()
                    : new LinkedHashSet<>(valeursDeclenchantes.stream().map(String::trim)
                            .filter(valeur -> !valeur.isEmpty()).toList());
            if (valeursDeclenchantes.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.protocole.regle-reponse-attend-moins-reponse-declenchante-sans",
                        "Une règle sur réponse attend au moins une réponse déclenchante : sans "
                                + "cela elle ne se déclencherait jamais, et l'auteur la croirait "
                                + "active.");
            }
            if (fenetre == null || fenetre.isZero() || fenetre.isNegative()) {
                throw new RegleMetierViolee("refus.domaine.protocole.fenetre-regle-reponse-strictement-positive-reponse-sans",
                        "La fenêtre d'une règle sur réponse est strictement positive : une réponse "
                                + "sans limite de fraîcheur armerait la règle indéfiniment.");
            }
            if (fenetre.compareTo(Duration.ofDays(30)) > 0) {
                throw new RegleMetierViolee("refus.domaine.protocole.fenetre-regle-reponse-excede-trente-jours",
                        "La fenêtre d'une règle sur réponse n'excède pas trente jours.");
            }
        }

        /** Alerte sur la seule réponse, sans condition sur la mesure. */
        public static ReponseAuQuestionnaire surLaSeuleReponse(String code, Parametre parametre,
                                                               NiveauAlerte niveau,
                                                               String codeQuestionnaire,
                                                               String codeQuestion,
                                                               Set<String> valeurs,
                                                               Duration fenetre) {
            return new ReponseAuQuestionnaire(code, parametre, niveau, codeQuestionnaire,
                    codeQuestion, valeurs, fenetre, false);
        }

        /** Alerte lorsque la mesure est hors des seuils de l'usager <em>et</em> que la réponse suit. */
        public static ReponseAuQuestionnaire combineeAvecLaMesure(String code, Parametre parametre,
                                                                  NiveauAlerte niveau,
                                                                  String codeQuestionnaire,
                                                                  String codeQuestion,
                                                                  Set<String> valeurs,
                                                                  Duration fenetre) {
            return new ReponseAuQuestionnaire(code, parametre, niveau, codeQuestionnaire,
                    codeQuestion, valeurs, fenetre, true);
        }

        @Override
        public String description() {
            String surLaReponse = "« %s » répondu %s dans les %d dernières heures".formatted(
                    codeQuestion, String.join(" ou ", valeursDeclenchantes), fenetre.toHours());
            return exigeMesureHorsSeuil
                    ? "%s hors des seuils de l'usager ET %s".formatted(parametre.libelle(),
                            surLaReponse)
                    : surLaReponse;
        }
    }

    /**
     * Conjonction de règles : toutes doivent se déclencher.
     *
     * <p>Forme générale, <strong>évaluable mais ni persistable ni éditable</strong> : sa
     * représentation demanderait une table d'arbre, et son édition un constructeur d'expressions
     * booléennes — que personne ne remplit correctement. La combinaison que la section 10.2 réclame
     * — une mesure physiologique et une réponse à un questionnaire — s'exprime en une seule ligne
     * par {@link ReponseAuQuestionnaire#combineeAvecLaMesure}, qui elle se saisit, se relit et se
     * publie.
     */
    record Conjonction(String code, Parametre parametre, NiveauAlerte niveau,
                       List<RegleAlerte> composantes) implements RegleAlerte {

        public Conjonction {
            validerCodeEtParametre(code, parametre, niveau);
            if (composantes == null || composantes.size() < 2) {
                throw new RegleMetierViolee("refus.domaine.protocole.conjonction-requiert-moins-deux-regles-composantes",
                        "Une conjonction requiert au moins deux règles composantes.");
            }
            composantes = List.copyOf(composantes);
        }

        @Override
        public String description() {
            return composantes.stream().map(RegleAlerte::description)
                    .reduce((gauche, droite) -> gauche + " ET " + droite).orElseThrow();
        }
    }

    private static void validerCodeEtParametre(String code, Parametre parametre, NiveauAlerte niveau) {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.code-regle-alerte-obligatoire",
                    "Le code d'une règle d'alerte est obligatoire.");
        }
        if (parametre == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.parametre-observe-regle-alerte-obligatoire",
                    "Le paramètre observé par une règle d'alerte est obligatoire.");
        }
        if (niveau == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.niveau-produit-regle-alerte-obligatoire",
                    "Le niveau produit par une règle d'alerte est obligatoire.");
        }
    }
}
