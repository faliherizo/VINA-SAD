package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Question d'un brouillon de questionnaire.
 *
 * <p>Les choix sont sérialisés dans une seule colonne, séparés par le caractère d'unité U+001F :
 * ils n'ont aucun sens hors de leur question, ne sont jamais interrogés isolément, et une table de
 * plus n'apporterait ici que des jointures. Ce séparateur est retenu parce qu'il ne peut pas
 * apparaître dans un libellé saisi — contrairement à la virgule ou au point-virgule, qui finiraient
 * par couper un choix en deux le jour où un pilote en écrira un.
 */
@Entity
@Table(name = "questionnaire_brouillon_question")
public class QuestionBrouillonJpa {

    static final String SEPARATEUR = String.valueOf((char) 31);

    /** Sépare le code de son libellé dans une option sérialisée. */
    static final String SEPARATEUR_CODE = String.valueOf((char) 30);

    @Id
    @GeneratedValue
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Column(name = "libelle", nullable = false, length = 1024)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 32)
    private TypeQuestion type;

    /** Texte d'aide facultatif, affiché sous la question. */
    @Column(name = "aide", length = 1024)
    private String aide;

    @Column(name = "choix", length = 2048)
    private String choix;

    @Column(name = "obligatoire", nullable = false)
    private boolean obligatoire;

    /** Question dont dépend l'affichage de celle-ci, et codes de réponse qui l'appellent. */
    @Column(name = "condition_question", length = 64)
    private String conditionQuestion;

    @Column(name = "condition_valeurs", length = 512)
    private String conditionValeurs;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public TypeQuestion getType() { return type; }
    public void setType(TypeQuestion type) { this.type = type; }
    public String getAide() { return aide; }
    public void setAide(String aide) { this.aide = aide; }
    public String getChoix() { return choix; }
    public void setChoix(String choix) { this.choix = choix; }
    public String getConditionQuestion() { return conditionQuestion; }
    public void setConditionQuestion(String valeur) { this.conditionQuestion = valeur; }
    public String getConditionValeurs() { return conditionValeurs; }
    public void setConditionValeurs(String valeur) { this.conditionValeurs = valeur; }
    public boolean isObligatoire() { return obligatoire; }
    public void setObligatoire(boolean obligatoire) { this.obligatoire = obligatoire; }
}
