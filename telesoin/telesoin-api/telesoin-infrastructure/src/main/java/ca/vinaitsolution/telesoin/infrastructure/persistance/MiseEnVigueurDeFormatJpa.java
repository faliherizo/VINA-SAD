package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.MiseEnVigueurDeFormat;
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
 * La mise en vigueur d'un format d'import — ou son retrait, sans format — pour un prestataire ou pour tout
 * l'établissement (critère 9.1; ADR-0110, Liquibase 146), en ajout seul. Le rang, attribué par la base à l'insertion
 * ({@code bigserial} / {@code identity}), départage deux mises en vigueur du même instant; l'application ne l'écrit
 * jamais.
 */
@Entity
@Immutable
@Table(name = "mise_en_vigueur_de_format")
public class MiseEnVigueurDeFormatJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "rang", nullable = false, insertable = false, updatable = false)
    private Long rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "partenaire_id")
    private UUID partenaire;

    @Column(name = "format_id")
    private UUID format;

    @Column(name = "motif", length = 300, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected MiseEnVigueurDeFormatJpa() {
    }

    static MiseEnVigueurDeFormatJpa de(IdentifiantEtablissement etablissement, MiseEnVigueurDeFormat miseEnVigueur) {
        MiseEnVigueurDeFormatJpa ligne = new MiseEnVigueurDeFormatJpa();
        ligne.identifiant = miseEnVigueur.identifiant();
        ligne.etablissement = etablissement.code();
        ligne.partenaire = miseEnVigueur.prestataire().orElse(null);
        ligne.format = miseEnVigueur.format().orElse(null);
        ligne.motif = miseEnVigueur.motif();
        ligne.par = miseEnVigueur.par();
        ligne.le = miseEnVigueur.le();
        return ligne;
    }

    MiseEnVigueurDeFormat versDomaine() {
        return new MiseEnVigueurDeFormat(identifiant, Optional.ofNullable(partenaire), Optional.ofNullable(format),
                motif, par, le);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
