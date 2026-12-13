package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Adresse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un message d'un fil d'échanges (ADR-0182, Liquibase 224), en ajout seul : son texte est dans ses versions
 * ({@link VersionDeMessageDEchangeJpa}), sa suppression s'inscrit à part ({@link SuppressionDeMessageDEchangeJpa}).
 */
@Entity
@Immutable
@Table(name = "message_d_echange")
public class MessageDEchangeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "fil_id", nullable = false)
    private UUID fil;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "prive_a", length = 128)
    private String priveA;

    @Column(name = "repond_a")
    private UUID repondA;

    @Column(name = "envoye_le", nullable = false)
    private Instant envoyeLe;

    protected MessageDEchangeJpa() {
    }

    static MessageDEchangeJpa de(MessageDEchange message) {
        MessageDEchangeJpa ligne = new MessageDEchangeJpa();
        ligne.identifiant = message.identifiant();
        ligne.etablissement = message.etablissement().code();
        ligne.fil = message.fil();
        ligne.auteur = message.auteur();
        ligne.priveA = message.adresse().priveA().orElse(null);
        ligne.repondA = message.adresse().repondA().orElse(null);
        ligne.envoyeLe = message.envoyeLe();
        return ligne;
    }

    MessageDEchange.Identite identite() {
        return new MessageDEchange.Identite(identifiant, fil, new IdentifiantEtablissement(etablissement), auteur,
                envoyeLe);
    }

    Adresse adresse() {
        return new Adresse(Optional.ofNullable(priveA), Optional.ofNullable(repondA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
