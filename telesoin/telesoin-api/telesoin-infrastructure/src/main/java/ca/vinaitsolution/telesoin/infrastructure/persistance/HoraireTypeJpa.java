package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version d'horaire type (critère 5.1, Liquibase 080), en ajout seul : elle s'écrit d'un bloc avec ses quarts
 * ({@link QuartDHoraireTypeJpa}), leurs pauses ({@link PauseDHoraireTypeJpa}) et ses secteurs
 * ({@link SecteurDHoraireTypeJpa}), et ne se réécrit jamais.
 */
@Entity
@Immutable
@Table(name = "horaire_type")
public class HoraireTypeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "intervenant", length = 128, nullable = false)
    private String intervenant;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "date_effet", nullable = false)
    private LocalDate dateEffet;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "consigne_a", nullable = false)
    private Instant consigneA;

    protected HoraireTypeJpa() {
    }

    static HoraireTypeJpa de(HoraireType version) {
        HoraireTypeJpa ligne = new HoraireTypeJpa();
        ligne.identifiant = version.identifiant();
        ligne.etablissement = version.etablissement().code();
        ligne.intervenant = version.intervenant();
        ligne.version = version.version();
        ligne.dateEffet = version.dateEffet();
        ligne.auteur = version.auteur();
        ligne.consigneA = version.consigneA();
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    HoraireType versDomaine(List<Quart> quarts, List<String> secteurs) {
        return new HoraireType(identifiant, new IdentifiantEtablissement(etablissement), intervenant, version,
                dateEffet, quarts, secteurs, auteur, consigneA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
