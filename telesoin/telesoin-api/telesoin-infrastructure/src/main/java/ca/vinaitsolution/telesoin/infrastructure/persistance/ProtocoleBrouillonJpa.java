package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Brouillon de protocole : librement modifiable, jamais référencé par un suivi (AD-15). */
@Entity
@Table(name = "protocole_brouillon")
public class ProtocoleBrouillonJpa {

    @Id
    @Column(name = "code", length = 64)
    private String code;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "libelle", nullable = false, length = 256)
    private String libelle;

    @Column(name = "modifie_par", nullable = false, length = 128)
    private String modifiePar;

    @Column(name = "modifie_a", nullable = false)
    private Instant modifieA;

    @OneToMany(mappedBy = "protocole", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.EAGER)
    private List<ParametreJpa> parametres = new ArrayList<>();

    @OneToMany(mappedBy = "protocole", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.EAGER)
    private List<RegleJpa> regles = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "protocole_brouillon_questionnaire",
            joinColumns = @JoinColumn(name = "code_protocole"))
    @Column(name = "code_questionnaire", length = 64)
    private List<String> questionnaires = new ArrayList<>();

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public String getModifiePar() { return modifiePar; }
    public void setModifiePar(String modifiePar) { this.modifiePar = modifiePar; }
    public Instant getModifieA() { return modifieA; }
    public void setModifieA(Instant modifieA) { this.modifieA = modifieA; }
    public List<ParametreJpa> getParametres() { return parametres; }
    public void setParametres(List<ParametreJpa> parametres) { this.parametres = parametres; }
    public List<RegleJpa> getRegles() { return regles; }
    public void setRegles(List<RegleJpa> regles) { this.regles = regles; }
    public List<String> getQuestionnaires() { return questionnaires; }
    public void setQuestionnaires(List<String> questionnaires) { this.questionnaires = questionnaires; }

    @Entity
    @Table(name = "protocole_brouillon_parametre")
    public static class ParametreJpa {

        @Id
        @GeneratedValue
        private UUID id;

        @ManyToOne
        @JoinColumn(name = "code_protocole", nullable = false)
        private ProtocoleBrouillonJpa protocole;

        @Enumerated(EnumType.STRING)
        @Column(name = "parametre", nullable = false, length = 48)
        private Parametre parametre;

        @Column(name = "frequence_secondes", nullable = false)
        private long frequenceSecondes;

        @Column(name = "tolerance_secondes", nullable = false)
        private long toleranceSecondes;

        @Column(name = "seuil_inferieur", precision = 12, scale = 3)
        private BigDecimal seuilInferieur;

        @Column(name = "seuil_superieur", precision = 12, scale = 3)
        private BigDecimal seuilSuperieur;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public ProtocoleBrouillonJpa getProtocole() { return protocole; }
        public void setProtocole(ProtocoleBrouillonJpa protocole) { this.protocole = protocole; }
        public Parametre getParametre() { return parametre; }
        public void setParametre(Parametre parametre) { this.parametre = parametre; }
        public long getFrequenceSecondes() { return frequenceSecondes; }
        public void setFrequenceSecondes(long valeur) { this.frequenceSecondes = valeur; }
        public long getToleranceSecondes() { return toleranceSecondes; }
        public void setToleranceSecondes(long valeur) { this.toleranceSecondes = valeur; }
        public BigDecimal getSeuilInferieur() { return seuilInferieur; }
        public void setSeuilInferieur(BigDecimal valeur) { this.seuilInferieur = valeur; }
        public BigDecimal getSeuilSuperieur() { return seuilSuperieur; }
        public void setSeuilSuperieur(BigDecimal valeur) { this.seuilSuperieur = valeur; }
    }

    @Entity
    @Table(name = "protocole_brouillon_regle")
    public static class RegleJpa {

        @Id
        @GeneratedValue
        private UUID id;

        @ManyToOne
        @JoinColumn(name = "code_protocole", nullable = false)
        private ProtocoleBrouillonJpa protocole;

        @Column(name = "code", nullable = false, length = 64)
        private String code;

        @Enumerated(EnumType.STRING)
        @Column(name = "type_regle", nullable = false, length = 32)
        private RegleAlerteJpa.TypeRegle typeRegle;

        @Enumerated(EnumType.STRING)
        @Column(name = "parametre", nullable = false, length = 48)
        private Parametre parametre;

        @Enumerated(EnumType.STRING)
        @Column(name = "niveau", nullable = false, length = 24)
        private NiveauAlerte niveau;

        @Column(name = "delta_declencheur", precision = 12, scale = 3)
        private BigDecimal deltaDeclencheur;

        /** Questionnaire observé, pour une règle « sur réponse » (section 10.2). */
        @Column(name = "code_questionnaire", length = 64)
        private String codeQuestionnaire;

        @Column(name = "code_question", length = 64)
        private String codeQuestion;

        @Column(name = "reponses_declenchantes", length = 512)
        private String reponsesDeclenchantes;

        @Column(name = "exige_mesure_hors_seuil")
        private Boolean exigeMesureHorsSeuil;

        @Column(name = "fenetre_secondes")
        private Long fenetreSecondes;

        @Column(name = "occurrences_consecutives")
        private Integer occurrencesConsecutives;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public ProtocoleBrouillonJpa getProtocole() { return protocole; }
        public void setProtocole(ProtocoleBrouillonJpa protocole) { this.protocole = protocole; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public RegleAlerteJpa.TypeRegle getTypeRegle() { return typeRegle; }
        public void setTypeRegle(RegleAlerteJpa.TypeRegle typeRegle) { this.typeRegle = typeRegle; }
        public Parametre getParametre() { return parametre; }
        public void setParametre(Parametre parametre) { this.parametre = parametre; }
        public NiveauAlerte getNiveau() { return niveau; }
        public void setNiveau(NiveauAlerte niveau) { this.niveau = niveau; }
        public BigDecimal getDeltaDeclencheur() { return deltaDeclencheur; }
        public void setDeltaDeclencheur(BigDecimal valeur) { this.deltaDeclencheur = valeur; }
        public String getCodeQuestionnaire() { return codeQuestionnaire; }
        public void setCodeQuestionnaire(String valeur) { this.codeQuestionnaire = valeur; }
        public String getCodeQuestion() { return codeQuestion; }
        public void setCodeQuestion(String valeur) { this.codeQuestion = valeur; }
        public String getReponsesDeclenchantes() { return reponsesDeclenchantes; }
        public void setReponsesDeclenchantes(String valeur) { this.reponsesDeclenchantes = valeur; }
        public Boolean getExigeMesureHorsSeuil() { return exigeMesureHorsSeuil; }
        public void setExigeMesureHorsSeuil(Boolean valeur) { this.exigeMesureHorsSeuil = valeur; }
        public Long getFenetreSecondes() { return fenetreSecondes; }
        public void setFenetreSecondes(Long valeur) { this.fenetreSecondes = valeur; }
        public Integer getOccurrencesConsecutives() { return occurrencesConsecutives; }
        public void setOccurrencesConsecutives(Integer valeur) { this.occurrencesConsecutives = valeur; }
    }
}
