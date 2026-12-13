package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une entente conclue avec un partenaire (critère 8.2; ADR-0047, Liquibase 092), en ajout seul. */
@Entity
@Immutable
@Table(name = "entente_partenaire")
public class EntenteDePartenariatJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "reference", length = 100, nullable = false)
    private String reference;

    @Column(name = "debut", nullable = false)
    private LocalDate debut;

    @Column(name = "fin")
    private LocalDate fin;

    @Column(name = "inscrite_par", length = 128, nullable = false)
    private String inscritePar;

    @Column(name = "inscrite_le", nullable = false)
    private Instant inscriteLe;

    protected EntenteDePartenariatJpa() {
    }

    static EntenteDePartenariatJpa de(EntenteDePartenariat entente) {
        EntenteDePartenariatJpa ligne = new EntenteDePartenariatJpa();
        ligne.identifiant = entente.identifiant();
        ligne.partenaire = entente.partenaire();
        ligne.etablissement = entente.etablissement().code();
        ligne.reference = entente.reference();
        ligne.debut = entente.debut();
        ligne.fin = entente.fin().orElse(null);
        ligne.inscritePar = entente.inscritePar();
        ligne.inscriteLe = entente.inscriteLe();
        return ligne;
    }

    EntenteDePartenariat versDomaine(Set<IdentifiantValeur> services) {
        return new EntenteDePartenariat(identifiant, partenaire, new IdentifiantEtablissement(etablissement),
                reference, services, debut, Optional.ofNullable(fin), inscritePar, inscriteLe);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
