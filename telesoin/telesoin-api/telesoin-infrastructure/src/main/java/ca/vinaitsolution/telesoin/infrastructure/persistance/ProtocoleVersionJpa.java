package ca.vinaitsolution.telesoin.infrastructure.persistance;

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

/** Version publiée : immuable. Aucune opération de mise à jour n'est exposée. */
@Entity
@Table(name = "protocole_version")
public class ProtocoleVersionJpa {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "code", nullable = false, updatable = false, length = 64)
    private String code;

    @Column(name = "numero_version", nullable = false, updatable = false)
    private int numeroVersion;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "libelle", nullable = false, updatable = false, length = 256)
    private String libelle;

    @Column(name = "publiee_a", nullable = false, updatable = false)
    private Instant publieeA;

    @Column(name = "publiee_par", nullable = false, updatable = false, length = 128)
    private String publieePar;

    @OneToMany(mappedBy = "version", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<ParametreJpa> parametres = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "protocole_version_questionnaire",
            joinColumns = @JoinColumn(name = "version_id"))
    @Column(name = "code_questionnaire", length = 64)
    private List<String> questionnaires = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public int getNumeroVersion() { return numeroVersion; }
    public void setNumeroVersion(int numeroVersion) { this.numeroVersion = numeroVersion; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public Instant getPublieeA() { return publieeA; }
    public void setPublieeA(Instant publieeA) { this.publieeA = publieeA; }
    public String getPublieePar() { return publieePar; }
    public void setPublieePar(String publieePar) { this.publieePar = publieePar; }
    public List<ParametreJpa> getParametres() { return parametres; }
    public void setParametres(List<ParametreJpa> parametres) { this.parametres = parametres; }
    public List<String> getQuestionnaires() { return questionnaires; }
    public void setQuestionnaires(List<String> questionnaires) { this.questionnaires = questionnaires; }

    @Entity
    @Table(name = "protocole_version_parametre")
    public static class ParametreJpa {

        @Id
        @GeneratedValue
        private UUID id;

        @ManyToOne
        @JoinColumn(name = "version_id", nullable = false)
        private ProtocoleVersionJpa version;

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
        public ProtocoleVersionJpa getVersion() { return version; }
        public void setVersion(ProtocoleVersionJpa version) { this.version = version; }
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
}
