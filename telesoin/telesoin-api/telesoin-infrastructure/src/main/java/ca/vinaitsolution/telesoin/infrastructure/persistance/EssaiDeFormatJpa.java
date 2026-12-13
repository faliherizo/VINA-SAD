package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.EssaiDeFormat;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un essai d'un format d'import sur un fichier de factures (critère 9.1; ADR-0110, Liquibase 146), en ajout seul. */
@Entity
@Immutable
@Table(name = "essai_de_format_de_facture")
public class EssaiDeFormatJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "format_id", nullable = false)
    private UUID format;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "lignes_lues", nullable = false)
    private int lignesLues;

    @Column(name = "erreurs", nullable = false)
    private int erreurs;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected EssaiDeFormatJpa() {
    }

    static EssaiDeFormatJpa de(IdentifiantEtablissement etablissement, EssaiDeFormat essai) {
        EssaiDeFormatJpa ligne = new EssaiDeFormatJpa();
        ligne.identifiant = essai.identifiant();
        ligne.etablissement = etablissement.code();
        ligne.format = essai.format();
        ligne.empreinte = essai.empreinte();
        ligne.lignesLues = essai.lignesLues();
        ligne.erreurs = essai.erreurs();
        ligne.par = essai.par();
        ligne.le = essai.le();
        return ligne;
    }

    EssaiDeFormat versDomaine() {
        return new EssaiDeFormat(identifiant, format, empreinte, lignesLues, erreurs, par, le);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
