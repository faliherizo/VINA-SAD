package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.FormatDePieceDeposee;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Fichier;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Trace;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Une pièce déposée par un partenaire sous un mandat (critère 8.4; ADR-0089, Liquibase 129), en ajout seul : la
 * décision qui l'accepte ou la refuse s'inscrit à part ({@link DecisionSurPieceDeposeeJpa}).
 */
@Entity
@Immutable
@Table(name = "piece_deposee_partenaire")
public class PieceDeposeeJpa extends EntiteAIdentifiantAttribue<UUID> {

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

    @Column(name = "titre", length = 200, nullable = false)
    private String titre;

    @Column(name = "nom_du_fichier", length = 255, nullable = false)
    private String nomDuFichier;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", length = 16, nullable = false)
    private FormatDePieceDeposee format;

    @Column(name = "taille", nullable = false)
    private long taille;

    /*
     * Une empreinte SHA-256 de longueur fixe : char(64) sous PostgreSQL, nchar(64) sous SQL Server. Le validateur
     * d'Hibernate admet la colonne si les codes JDBC concordent (CHAR sous PostgreSQL) ou si la définition déclarée
     * commence par le type trouvé (« nchar » sous SQL Server) : la définition sert à la seule validation, le schéma
     * restant celui des migrations Liquibase (comme PieceJointeJpa, US-609-h3).
     */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "empreinte", length = 64, nullable = false, columnDefinition = "nchar(64)")
    private String empreinte;

    @Enumerated(EnumType.STRING)
    @Column(name = "verdict_analyse", length = 16, nullable = false)
    private EtatDAnalyse verdictAnalyse;

    @Column(name = "detail_analyse", length = 500)
    private String detailAnalyse;

    @Column(name = "depose_par", length = 128, nullable = false)
    private String deposePar;

    @Column(name = "depose_le", nullable = false)
    private Instant deposeLe;

    protected PieceDeposeeJpa() {
    }

    static PieceDeposeeJpa de(PieceDeposeeParLePartenaire depot) {
        Fichier fichier = depot.fichier();
        PieceDeposeeJpa ligne = new PieceDeposeeJpa();
        ligne.identifiant = depot.identifiant();
        ligne.etablissement = depot.etablissement().code();
        ligne.mandat = depot.mandat();
        ligne.partenaire = depot.partenaire();
        ligne.usager = depot.usager().valeur();
        ligne.titre = fichier.titre();
        ligne.nomDuFichier = fichier.nom();
        ligne.format = fichier.format();
        ligne.taille = fichier.taille();
        ligne.empreinte = fichier.empreinte();
        ligne.verdictAnalyse = depot.analyse().etat();
        ligne.detailAnalyse = depot.analyse().detail();
        ligne.deposePar = depot.depot().par();
        ligne.deposeLe = depot.depot().le();
        return ligne;
    }

    /** La pièce relue, avec la décision prise sur elle s'il y en a une. */
    PieceDeposeeParLePartenaire versDomaine(DecisionSurPieceDeposeeJpa decision) {
        return new PieceDeposeeParLePartenaire(identifiant, new IdentifiantEtablissement(etablissement), mandat,
                partenaire, new IdentifiantUsager(usager), new Fichier(titre, nomDuFichier, format, taille, empreinte),
                new Analyse(verdictAnalyse, detailAnalyse), new Trace(deposePar, deposeLe),
                Optional.ofNullable(decision).map(DecisionSurPieceDeposeeJpa::versDomaine));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
