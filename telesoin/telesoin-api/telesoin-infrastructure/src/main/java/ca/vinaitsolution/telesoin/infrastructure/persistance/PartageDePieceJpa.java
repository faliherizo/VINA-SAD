package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une pièce jointe ouverte à un partenaire sous un mandat (critères 8.2 et 8.4; ADR-0080, Liquibase 121), en ajout
 * seul : son retrait s'inscrit à part ({@link RetraitDePartageDePieceJpa}).
 */
@Entity
@Immutable
@Table(name = "partage_piece_partenaire")
public class PartageDePieceJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "mandat_id", nullable = false)
    private UUID mandat;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "piece_id", nullable = false)
    private UUID piece;

    @Column(name = "partage_par", length = 128, nullable = false)
    private String partagePar;

    @Column(name = "partage_le", nullable = false)
    private Instant partageLe;

    protected PartageDePieceJpa() {
    }

    static PartageDePieceJpa de(PartageDePiece partage) {
        PartageDePieceJpa ligne = new PartageDePieceJpa();
        ligne.identifiant = partage.identifiant();
        ligne.etablissement = partage.etablissement().code();
        ligne.mandat = partage.mandat();
        ligne.partenaire = partage.partenaire();
        ligne.usager = partage.usager().valeur();
        ligne.piece = partage.piece();
        ligne.partagePar = partage.par();
        ligne.partageLe = partage.le();
        return ligne;
    }

    /** Le partage relu, avec son retrait s'il en a un. */
    PartageDePiece versDomaine(RetraitDePartageDePieceJpa retrait) {
        return new PartageDePiece(identifiant, new IdentifiantEtablissement(etablissement), mandat, partenaire,
                new IdentifiantUsager(usager), piece, partagePar, partageLe,
                Optional.ofNullable(retrait).map(RetraitDePartageDePieceJpa::versDomaine));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
