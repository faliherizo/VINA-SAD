package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Rattachement d'un questionnaire à une version de protocole. Table de liaison plutôt que colonne
 * dans le questionnaire : un même questionnaire peut servir à plusieurs protocoles, et un protocole
 * en comporter plusieurs.
 */
@Entity
@Table(name = "questionnaire_protocole")
public class QuestionnaireProtocoleJpa {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "code_questionnaire", nullable = false, length = 64)
    private String codeQuestionnaire;

    @Column(name = "code_protocole", nullable = false, length = 64)
    private String codeProtocole;

    @Column(name = "version_protocole", nullable = false)
    private int versionProtocole;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCodeQuestionnaire() { return codeQuestionnaire; }
    public void setCodeQuestionnaire(String code) { this.codeQuestionnaire = code; }
    public String getCodeProtocole() { return codeProtocole; }
    public void setCodeProtocole(String code) { this.codeProtocole = code; }
    public int getVersionProtocole() { return versionProtocole; }
    public void setVersionProtocole(int version) { this.versionProtocole = version; }
}
