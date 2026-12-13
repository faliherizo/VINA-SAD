package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.ConditionsDeLArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un dossier archivé au registre (Liquibase 132 et 186; ADR-0092, ADR-0138), en ajout seul : la base refuse toute
 * modification ou suppression hors des destructions consignées. Un dossier ne s'archive qu'une fois par établissement
 * (unicité établissement, usager). L'identifiant est celui du paquet scellé.
 */
@Entity
@Immutable
@Table(name = "element_archive")
public class DossierArchiveJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "proposition", nullable = false)
    private UUID proposition;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "nom_du_fichier", length = 255, nullable = false)
    private String nomDuFichier;

    @Column(name = "format", length = 16, nullable = false)
    private String format;

    @Column(name = "taille", nullable = false)
    private long taille;

    /* char(64) sous PostgreSQL, nchar(64) sous SQL Server : la définition sert à la seule validation (voir PieceJointeJpa). */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "empreinte", length = 64, nullable = false, columnDefinition = "nchar(64)")
    private String empreinte;

    @Column(name = "chiffre_pour", length = 128)
    private String chiffrePour;

    @Column(name = "archive_par", length = 128, nullable = false)
    private String archivePar;

    @Column(name = "archive_le", nullable = false)
    private Instant archiveLe;

    @Column(name = "duree_mois")
    private Integer dureeMois;

    @Column(name = "permanente")
    private Boolean permanente;

    @Column(name = "conserver_jusqu_au")
    private LocalDate conserverJusquAu;

    @Column(name = "lieu", length = 32)
    private String lieu;

    @Column(name = "destination", length = 500)
    private String destination;

    protected DossierArchiveJpa() {
    }

    static DossierArchiveJpa de(DossierArchive archive) {
        Consignation consignation = archive.consignation();
        PaquetScelle paquet = archive.paquet();
        DossierArchiveJpa ligne = new DossierArchiveJpa();
        ligne.identifiant = paquet.identifiant();
        ligne.etablissement = consignation.etablissement().code();
        ligne.usagerId = archive.usager();
        ligne.proposition = archive.proposition();
        ligne.rang = archive.rang();
        ligne.nomDuFichier = paquet.nomDuFichier();
        ligne.format = paquet.format();
        ligne.taille = paquet.taille();
        ligne.empreinte = paquet.empreinte();
        ligne.chiffrePour = paquet.chiffrePour().orElse(null);
        ligne.archivePar = consignation.par();
        ligne.archiveLe = consignation.a();
        archive.conditions().ifPresent(conditions -> {
            ligne.dureeMois = conditions.duree().mois();
            ligne.permanente = conditions.duree().permanente();
            ligne.conserverJusquAu = conditions.conserverJusquAu().orElse(null);
            ligne.lieu = conditions.lieu().name();
            ligne.destination = conditions.destination().orElse(null);
        });
        return ligne;
    }

    PaquetScelle paquet() {
        return new PaquetScelle(identifiant, nomDuFichier, format, taille, empreinte, Optional.ofNullable(chiffrePour));
    }

    DossierArchive versDomaine() {
        return new DossierArchive(new Consignation(identifiant, new IdentifiantEtablissement(etablissement), archivePar,
                archiveLe), usagerId, proposition, rang, paquet(), conditions());
    }

    /** Les conditions de l'archive; absentes pour une archive scellée avant le réglage (Liquibase 186). */
    private Optional<ConditionsDeLArchive> conditions() {
        if (lieu == null) {
            return Optional.empty();
        }
        DureeDeConservation duree = dureeMois == null ? DureeDeConservation.conservationPermanente()
                : DureeDeConservation.enMois(dureeMois);
        return Optional.of(new ConditionsDeLArchive(duree, Optional.ofNullable(conserverJusquAu),
                LieuDArchivage.valueOf(lieu), Optional.ofNullable(destination)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
