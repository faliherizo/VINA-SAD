package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Brouillon de questionnaire. Même forme que le brouillon de protocole, par cohérence assumée. */
@Entity
@Table(name = "questionnaire_brouillon")
@IdClass(TerritoireJpa.Cle.class)
public class QuestionnaireBrouillonJpa {

    @Id
    @Column(name = "code", length = 64)
    private String code;

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "titre", nullable = false, length = 256)
    private String titre;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "destination", nullable = false, length = 16)
    private ca.vinaitsolution.telesoin.domain.questionnaire.Destination destination =
            ca.vinaitsolution.telesoin.domain.questionnaire.Destination.USAGER;

    @Column(name = "modifie_par", length = 128)
    private String modifiePar;

    @Column(name = "modifie_a")
    private Instant modifieA;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumns({
            @JoinColumn(name = "brouillon_code", referencedColumnName = "code"),
            @JoinColumn(name = "brouillon_etablissement", referencedColumnName = "etablissement")
    })
    @OrderColumn(name = "rang")
    private List<QuestionBrouillonJpa> questions = new ArrayList<>();

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public ca.vinaitsolution.telesoin.domain.questionnaire.Destination getDestination() { return destination; }
    public void setDestination(ca.vinaitsolution.telesoin.domain.questionnaire.Destination destination) {
        this.destination = destination;
    }
    public String getModifiePar() { return modifiePar; }
    public void setModifiePar(String modifiePar) { this.modifiePar = modifiePar; }
    public Instant getModifieA() { return modifieA; }
    public void setModifieA(Instant modifieA) { this.modifieA = modifieA; }
    public List<QuestionBrouillonJpa> getQuestions() { return questions; }
    public void setQuestions(List<QuestionBrouillonJpa> questions) { this.questions = questions; }

    /** Définition enrichie (lot A3, ADR-0032), en JSON écrit par le code; NULL pour le moteur d'origine. */
    @Column(name = "enrichissement", columnDefinition = "text")
    private String enrichissement;

    public String getEnrichissement() { return enrichissement; }
    public void setEnrichissement(String enrichissement) { this.enrichissement = enrichissement; }
}
