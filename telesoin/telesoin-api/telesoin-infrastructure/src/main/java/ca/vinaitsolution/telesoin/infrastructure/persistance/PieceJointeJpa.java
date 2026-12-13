package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.FormatDeFichier;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Une pièce jointe au dossier (critère 3.7, ADR-0061, Liquibase 105), en ajout seul, avec le verdict de l'analyse
 * antivirus à la réception (ADR-0094, Liquibase 135). Son retrait s'ajoute à part ({@link RetraitDePieceJointeJpa}). Le
 * dépôt et le retrait se rangent à la milliseconde, comme avant le portage en JPA : les pièces déjà rangées et les
 * nouvelles se lisent à la même précision.
 */
@Entity
@Immutable
@Table(name = "piece_jointe")
public class PieceJointeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "categorie_valeur_id", nullable = false)
    private UUID categorie;

    @Column(name = "titre", length = 200, nullable = false)
    private String titre;

    @Column(name = "nom_du_fichier", length = 255, nullable = false)
    private String nomDuFichier;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", length = 8, nullable = false)
    private FormatDeFichier format;

    @Column(name = "taille", nullable = false)
    private long taille;

    /*
     * Une empreinte SHA-256 de longueur fixe : char(64) sous PostgreSQL, nchar(64) sous SQL Server. Le validateur
     * d'Hibernate admet la colonne si les codes JDBC concordent (CHAR sous PostgreSQL) ou si la définition déclarée
     * commence par le type trouvé (« nchar » sous SQL Server) : la définition sert à la seule validation, le schéma
     * restant celui des migrations Liquibase.
     */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "empreinte", length = 64, nullable = false, columnDefinition = "nchar(64)")
    private String empreinte;

    @Column(name = "deposee_par", length = 128, nullable = false)
    private String deposeePar;

    @Column(name = "deposee_le", nullable = false)
    private Instant deposeeLe;

    @Enumerated(EnumType.STRING)
    @Column(name = "verdict_analyse", length = 16, nullable = false)
    private EtatDAnalyse verdictAnalyse;

    @Column(name = "detail_analyse", length = 500)
    private String detailAnalyse;

    protected PieceJointeJpa() {
    }

    static PieceJointeJpa de(PieceJointe piece) {
        PieceJointe.Fichier fichier = piece.fichier();
        PieceJointe.Depot depot = piece.depot();
        PieceJointeJpa ligne = new PieceJointeJpa();
        ligne.identifiant = piece.identifiant();
        ligne.etablissement = piece.etablissement().code();
        ligne.usagerId = piece.usager().valeur();
        ligne.categorie = piece.description().categorie().valeur();
        ligne.titre = piece.description().titre();
        ligne.nomDuFichier = fichier.nom();
        ligne.format = fichier.format();
        ligne.taille = fichier.taille();
        ligne.empreinte = fichier.empreinte();
        ligne.deposeePar = depot.par();
        ligne.deposeeLe = depot.le().truncatedTo(ChronoUnit.MILLIS);
        ligne.verdictAnalyse = depot.analyse().etat();
        ligne.detailAnalyse = depot.analyse().detail();
        return ligne;
    }

    PieceJointe versDomaine(Optional<PieceJointe.Retrait> retrait) {
        return new PieceJointe(identifiant, new IdentifiantEtablissement(etablissement), new IdentifiantUsager(usagerId),
                new PieceJointe.Description(new IdentifiantValeur(categorie), titre),
                new PieceJointe.Fichier(nomDuFichier, format, taille, empreinte),
                new PieceJointe.Depot(deposeePar, deposeeLe, new Analyse(verdictAnalyse, detailAnalyse)), retrait);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
