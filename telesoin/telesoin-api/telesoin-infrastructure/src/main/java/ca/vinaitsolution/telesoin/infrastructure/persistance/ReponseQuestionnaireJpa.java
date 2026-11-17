package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Réponses d'un usager à une version de questionnaire. Fait clinique en écriture seule. */
@Entity
@Table(name = "reponse_questionnaire")
public class ReponseQuestionnaireJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "code_questionnaire", nullable = false, length = 64)
    private String codeQuestionnaire;

    @Column(name = "numero_version", nullable = false)
    private int numeroVersion;

    @Column(name = "repondue_a", nullable = false)
    private Instant repondueA;

    @Column(name = "auteur", nullable = false, length = 128)
    private String auteur;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_collecte", nullable = false, length = 32)
    private ModeCollecte modeCollecte;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "reponse_questionnaire_ligne",
            joinColumns = @JoinColumn(name = "reponse_id"))
    @MapKeyColumn(name = "code_question", length = 64)
    @Column(name = "valeur", length = 1024)
    private Map<String, String> reponses = new HashMap<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCodeQuestionnaire() { return codeQuestionnaire; }
    public void setCodeQuestionnaire(String code) { this.codeQuestionnaire = code; }
    public int getNumeroVersion() { return numeroVersion; }
    public void setNumeroVersion(int numeroVersion) { this.numeroVersion = numeroVersion; }
    public Instant getRepondueA() { return repondueA; }
    public void setRepondueA(Instant repondueA) { this.repondueA = repondueA; }
    public String getAuteur() { return auteur; }
    public void setAuteur(String auteur) { this.auteur = auteur; }
    public ModeCollecte getModeCollecte() { return modeCollecte; }
    public void setModeCollecte(ModeCollecte modeCollecte) { this.modeCollecte = modeCollecte; }
    public Map<String, String> getReponses() { return reponses; }
    public void setReponses(Map<String, String> reponses) { this.reponses = reponses; }
}
