package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un commentaire échangé sur une orientation (critère 2.4, Liquibase 076), en ajout seul : la base refuse toute
 * réécriture hors destruction sur instruction.
 */
@Entity
@Immutable
@Table(name = "demande_orientation_commentaire")
public class CommentaireDOrientationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "orientation_id", nullable = false)
    private UUID orientationId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "ecrit_a", nullable = false)
    private Instant ecritA;

    @Column(name = "texte", length = 1000, nullable = false)
    private String texte;

    protected CommentaireDOrientationJpa() {
    }

    static CommentaireDOrientationJpa de(CommentaireDOrientation commentaire, String etablissement, UUID usager) {
        CommentaireDOrientationJpa ligne = new CommentaireDOrientationJpa();
        ligne.identifiant = commentaire.identifiant();
        ligne.orientationId = commentaire.orientation();
        ligne.etablissement = etablissement;
        ligne.usagerId = usager;
        ligne.auteur = commentaire.auteur();
        ligne.ecritA = commentaire.ecritA();
        ligne.texte = commentaire.texte();
        return ligne;
    }

    CommentaireDOrientation versDomaine() {
        return new CommentaireDOrientation(identifiant, orientationId, auteur, ecritA, texte);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
