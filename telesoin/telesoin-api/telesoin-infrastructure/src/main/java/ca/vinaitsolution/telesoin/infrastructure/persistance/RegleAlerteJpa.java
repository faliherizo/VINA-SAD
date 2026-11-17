package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Règle d'alerte stockée sous forme de <strong>données</strong> (décision d'architecture AD-07) :
 * un pilote clinique la crée et la modifie depuis l'interface, sans programmation ni déploiement.
 */
@Entity
@Table(name = "regle_alerte")
public class RegleAlerteJpa {

    /** Type de règle — correspond aux variantes de l'interface scellée du domaine. */
    public enum TypeRegle {
        HORS_SEUIL,
        VARIATION_SUR_FENETRE,
        ABSENCE_DE_MESURE,
        /** Réponse à un questionnaire, seule ou combinée à une mesure hors seuil (section 10.2). */
        SUR_REPONSE
    }

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "code_protocole", nullable = false, length = 64)
    private String codeProtocole;

    @Column(name = "version_protocole", nullable = false)
    private int versionProtocole;

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_regle", nullable = false, length = 32)
    private TypeRegle typeRegle;

    @Enumerated(EnumType.STRING)
    @Column(name = "parametre", nullable = false, length = 48)
    private Parametre parametre;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", nullable = false, length = 24)
    private NiveauAlerte niveau;

    @Column(name = "delta_declencheur", precision = 12, scale = 3)
    private BigDecimal deltaDeclencheur;

    @Column(name = "fenetre_secondes")
    private Long fenetreSecondes;

    @Column(name = "occurrences_consecutives")
    private Integer occurrencesConsecutives;

    /** Questionnaire et question observés, pour une règle « sur réponse ». */
    @Column(name = "code_questionnaire", length = 64)
    private String codeQuestionnaire;

    @Column(name = "code_question", length = 64)
    private String codeQuestion;

    /** Codes de réponse déclenchants, séparés par des virgules — ils n'en contiennent pas. */
    @Column(name = "reponses_declenchantes", length = 512)
    private String reponsesDeclenchantes;

    /**
     * La mesure reçue doit-elle en outre être hors des seuils de l'usager ?
     *
     * <p>C'est ce drapeau qui distingue « l'usager déclare un symptôme » de « il le déclare et sa
     * mesure est mauvaise » — la combinaison qu'exige la section 10.2, et la seule qui distingue
     * une décompensation d'une plainte sur une mesure normale.
     */
    @Column(name = "exige_mesure_hors_seuil")
    private Boolean exigeMesureHorsSeuil;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getCodeProtocole() {
        return codeProtocole;
    }

    public void setCodeProtocole(String codeProtocole) {
        this.codeProtocole = codeProtocole;
    }

    public int getVersionProtocole() {
        return versionProtocole;
    }

    public void setVersionProtocole(int versionProtocole) {
        this.versionProtocole = versionProtocole;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public TypeRegle getTypeRegle() {
        return typeRegle;
    }

    public void setTypeRegle(TypeRegle typeRegle) {
        this.typeRegle = typeRegle;
    }

    public Parametre getParametre() {
        return parametre;
    }

    public void setParametre(Parametre parametre) {
        this.parametre = parametre;
    }

    public NiveauAlerte getNiveau() {
        return niveau;
    }

    public void setNiveau(NiveauAlerte niveau) {
        this.niveau = niveau;
    }

    public BigDecimal getDeltaDeclencheur() {
        return deltaDeclencheur;
    }

    public void setDeltaDeclencheur(BigDecimal deltaDeclencheur) {
        this.deltaDeclencheur = deltaDeclencheur;
    }

    public Long getFenetreSecondes() {
        return fenetreSecondes;
    }

    public void setFenetreSecondes(Long fenetreSecondes) {
        this.fenetreSecondes = fenetreSecondes;
    }

    public Integer getOccurrencesConsecutives() {
        return occurrencesConsecutives;
    }

    public void setOccurrencesConsecutives(Integer occurrencesConsecutives) {
        this.occurrencesConsecutives = occurrencesConsecutives;
    }

    public String getCodeQuestionnaire() { return codeQuestionnaire; }
    public void setCodeQuestionnaire(String valeur) { this.codeQuestionnaire = valeur; }
    public String getCodeQuestion() { return codeQuestion; }
    public void setCodeQuestion(String valeur) { this.codeQuestion = valeur; }
    public String getReponsesDeclenchantes() { return reponsesDeclenchantes; }
    public void setReponsesDeclenchantes(String valeur) { this.reponsesDeclenchantes = valeur; }
    public Boolean getExigeMesureHorsSeuil() { return exigeMesureHorsSeuil; }
    public void setExigeMesureHorsSeuil(Boolean valeur) { this.exigeMesureHorsSeuil = valeur; }
}
