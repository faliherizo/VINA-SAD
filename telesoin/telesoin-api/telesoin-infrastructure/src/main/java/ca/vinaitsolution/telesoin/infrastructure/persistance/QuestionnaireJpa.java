package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Version datée d'un questionnaire. Régime versionné : une modification insère une nouvelle version,
 * les réponses déjà données demeurant rattachées à la formulation qu'elles ont reçue.
 */
@Entity
@Table(name = "questionnaire_version")
public class QuestionnaireJpa {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Column(name = "numero_version", nullable = false)
    private int numeroVersion;

    @Column(name = "titre", nullable = false, length = 256)
    private String titre;

    @Column(name = "entree_en_vigueur", nullable = false)
    private Instant entreeEnVigueur;

    /** Vide pour le catalogue commun semé avec la plateforme; sinon, l'établissement qui a publié. */
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "destination", nullable = false, length = 16)
    private Destination destination = Destination.USAGER;

    @OneToMany(mappedBy = "questionnaire", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.EAGER)
    @OrderColumn(name = "rang")
    private List<QuestionJpa> questions = new ArrayList<>();

    /**
     * Règles de suite : ce que l'équipe doit faire selon la réponse.
     *
     * <p>Rattachées à la <strong>version</strong>, non au questionnaire : elles référencent des
     * codes d'option que seule cette version définit, et une reformulation qui changerait les codes
     * doit emporter les règles avec elle.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "questionnaire_regle_reponse",
            joinColumns = @JoinColumn(name = "questionnaire_version_id"))
    @OrderColumn(name = "rang")
    private List<RegleReponseJpa> regles = new ArrayList<>();

    /** Définition enrichie (lot A3, ADR-0032), en JSON écrit par le code; NULL pour le moteur d'origine. */
    @Column(name = "enrichissement", columnDefinition = "text")
    private String enrichissement;

    public String getEnrichissement() { return enrichissement; }
    public void setEnrichissement(String enrichissement) { this.enrichissement = enrichissement; }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public int getNumeroVersion() { return numeroVersion; }
    public void setNumeroVersion(int numeroVersion) { this.numeroVersion = numeroVersion; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public Instant getEntreeEnVigueur() { return entreeEnVigueur; }
    public void setEntreeEnVigueur(Instant entreeEnVigueur) { this.entreeEnVigueur = entreeEnVigueur; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public Destination getDestination() { return destination; }
    public void setDestination(Destination destination) { this.destination = destination; }
    public List<QuestionJpa> getQuestions() { return questions; }
    public void setQuestions(List<QuestionJpa> questions) { this.questions = questions; }
    public List<RegleReponseJpa> getRegles() { return regles; }
    public void setRegles(List<RegleReponseJpa> regles) { this.regles = regles; }

    /** Règle de suite, telle qu'elle est conservée. */
    @Embeddable
    public static class RegleReponseJpa {

        @Column(name = "code", nullable = false, length = 64)
        private String code;

        @Column(name = "code_question", nullable = false, length = 64)
        private String codeQuestion;

        @Column(name = "valeurs", nullable = false, length = 512)
        private String valeurs;

        @Column(name = "consigne", nullable = false, length = 200)
        private String consigne;

        /** Délai en minutes : un entier se lit et se compare, contrairement à une durée sérialisée. */
        @Column(name = "delai_minutes", nullable = false)
        private long delaiMinutes;

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getCodeQuestion() { return codeQuestion; }
        public void setCodeQuestion(String codeQuestion) { this.codeQuestion = codeQuestion; }
        public String getValeurs() { return valeurs; }
        public void setValeurs(String valeurs) { this.valeurs = valeurs; }
        public String getConsigne() { return consigne; }
        public void setConsigne(String consigne) { this.consigne = consigne; }
        public long getDelaiMinutes() { return delaiMinutes; }
        public void setDelaiMinutes(long delaiMinutes) { this.delaiMinutes = delaiMinutes; }
    }

    /**
     * Option de réponse : le code part à l'extraction, le libellé s'adresse à l'usager. Les deux
     * sont conservés, faute de quoi une reformulation romprait la continuité des réponses.
     */
    @Embeddable
    public static class ChoixJpa {

        @Column(name = "code", length = 64)
        private String code;

        @Column(name = "libelle", length = 256)
        private String libelle;

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getLibelle() { return libelle; }
        public void setLibelle(String libelle) { this.libelle = libelle; }
    }

    @Entity
    @Table(name = "questionnaire_question")
    public static class QuestionJpa {

        @Id
        @GeneratedValue
        private UUID id;

        @ManyToOne
        @JoinColumn(name = "questionnaire_version_id", nullable = false)
        private QuestionnaireJpa questionnaire;

        @Column(name = "code", nullable = false, length = 64)
        private String code;

        @Column(name = "libelle", nullable = false, length = 512)
        private String libelle;

        @Enumerated(EnumType.STRING)
        @Column(name = "type_question", nullable = false, length = 32)
        private TypeQuestion type;

        @Column(name = "obligatoire", nullable = false)
        private boolean obligatoire;

        /** Texte d'aide facultatif, affiché sous la question. */
        @Column(name = "aide", length = 1024)
        private String aide;

        @ElementCollection(fetch = FetchType.EAGER)
        @CollectionTable(name = "questionnaire_question_choix",
                joinColumns = @JoinColumn(name = "question_id"))
        @OrderColumn(name = "rang")
        private List<ChoixJpa> choix = new ArrayList<>();

        /**
         * Question dont dépend l'affichage de celle-ci, et réponses qui l'appellent.
         *
         * <p>Deux colonnes plutôt qu'une table : une condition porte sur une seule question, et les
         * valeurs attendues sont des codes courts. Une table de plus pour au plus quelques codes
         * coûterait une jointure à chaque lecture de questionnaire, c'est-à-dire à chaque ouverture
         * de l'espace de l'usager.
         */
        @Column(name = "condition_question", length = 64)
        private String conditionQuestion;

        @Column(name = "condition_valeurs", length = 512)
        private String conditionValeurs;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public QuestionnaireJpa getQuestionnaire() { return questionnaire; }
        public void setQuestionnaire(QuestionnaireJpa questionnaire) { this.questionnaire = questionnaire; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getLibelle() { return libelle; }
        public void setLibelle(String libelle) { this.libelle = libelle; }
        public TypeQuestion getType() { return type; }
        public void setType(TypeQuestion type) { this.type = type; }
        public String getConditionQuestion() { return conditionQuestion; }
        public void setConditionQuestion(String valeur) { this.conditionQuestion = valeur; }
        public String getConditionValeurs() { return conditionValeurs; }
        public void setConditionValeurs(String valeur) { this.conditionValeurs = valeur; }
        public boolean isObligatoire() { return obligatoire; }
        public void setObligatoire(boolean obligatoire) { this.obligatoire = obligatoire; }
        public String getAide() { return aide; }
        public void setAide(String aide) { this.aide = aide; }
        public List<ChoixJpa> getChoix() { return choix; }
        public void setChoix(List<ChoixJpa> choix) { this.choix = choix; }
    }
}
