package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un traitement d'un message d'interface (critères 19.4 à 19.6, Liquibase 107 et 108), en ajout seul, à son rang : 1
 * pour la réception, puis un par reprise ou doublon. Le statut courant du message est celui du dernier traitement qui
 * n'est pas un doublon.
 */
@Entity
@Immutable
@Table(name = "traitement_de_message")
@IdClass(TraitementDeMessageJpa.Cle.class)
public class TraitementDeMessageJpa extends EntiteAIdentifiantAttribue<TraitementDeMessageJpa.Cle> {

    /** La clé d'un traitement : son message et son rang. */
    public record Cle(UUID messageId, int rang) implements Serializable {
    }

    @Id
    @Column(name = "message_id")
    private UUID messageId;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "statut", length = 16, nullable = false)
    private String statut;

    /* char(2) sous PostgreSQL, nchar(2) sous SQL Server : la définition sert à la seule validation (voir PieceJointeJpa). */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "accuse", length = 2, nullable = false, columnDefinition = "nchar(2)")
    private String accuse;

    @Column(name = "code_d_erreur", length = 8)
    private String codeDErreur;

    @Column(name = "segment", length = 8, nullable = false)
    private String segment;

    @Column(name = "description", length = 500, nullable = false)
    private String description;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected TraitementDeMessageJpa() {
    }

    /** Le traitement de ce rang du message, à partir de 1. */
    static TraitementDeMessageJpa de(MessageDInterface message, int rang) {
        MessageDInterface.Traitement traitement = message.traitements().get(rang - 1);
        TraitementDeMessageJpa ligne = new TraitementDeMessageJpa();
        ligne.messageId = message.identifiant();
        ligne.rang = rang;
        ligne.etablissement = message.etablissement().code();
        ligne.statut = traitement.statut().name();
        ligne.accuse = traitement.accuse().name();
        ligne.codeDErreur = traitement.code().map(CodeDErreurHl7::code).orElse(null);
        ligne.segment = traitement.segment();
        ligne.description = traitement.description();
        ligne.par = traitement.par();
        ligne.le = traitement.le();
        return ligne;
    }

    @Override
    public Cle getId() {
        return new Cle(messageId, rang);
    }

    UUID messageId() {
        return messageId;
    }

    /** Le traitement; un code d'erreur que la table HL7 0357 retenue ne connaît pas se relit absent. */
    MessageDInterface.Traitement versDomaine() {
        return new MessageDInterface.Traitement(StatutDeMessage.valueOf(statut), CodeDAccuse.valueOf(accuse),
                Arrays.stream(CodeDErreurHl7.values()).filter(connu -> connu.code().equals(codeDErreur)).findFirst(),
                segment, description, par, le);
    }
}
