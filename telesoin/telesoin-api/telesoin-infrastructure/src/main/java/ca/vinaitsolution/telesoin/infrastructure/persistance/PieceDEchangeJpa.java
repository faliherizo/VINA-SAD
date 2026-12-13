package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.FormatDePiece;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PieceDEchange;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une pièce jointe à un message d'échange, analysée (ADR-0182, Liquibase 224), en ajout seul. */
@Entity
@Immutable
@Table(name = "piece_d_echange")
public class PieceDEchangeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "message_id", nullable = false)
    private UUID message;

    @Column(name = "nom", length = 200, nullable = false)
    private String nom;

    @Column(name = "format", length = 16, nullable = false)
    private String format;

    @Column(name = "taille", nullable = false)
    private long taille;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "verdict_antivirus", length = 16, nullable = false)
    private String verdictAntivirus;

    protected PieceDEchangeJpa() {
    }

    static PieceDEchangeJpa de(MessageDEchange message, PieceDEchange piece) {
        PieceDEchangeJpa ligne = new PieceDEchangeJpa();
        ligne.identifiant = piece.identifiant();
        ligne.etablissement = message.etablissement().code();
        ligne.message = message.identifiant();
        ligne.nom = piece.nom();
        ligne.format = piece.format().name();
        ligne.taille = piece.taille();
        ligne.empreinte = piece.empreinte();
        ligne.verdictAntivirus = piece.analyse().name();
        return ligne;
    }

    UUID message() {
        return message;
    }

    PieceDEchange versDomaine() {
        return new PieceDEchange(identifiant, nom, FormatDePiece.valueOf(format), taille, empreinte,
                EtatDAnalyse.valueOf(verdictAntivirus));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
