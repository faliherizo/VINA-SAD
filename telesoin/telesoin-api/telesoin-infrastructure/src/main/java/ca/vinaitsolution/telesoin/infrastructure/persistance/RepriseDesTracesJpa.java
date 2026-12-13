package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le bilan d'un passage de la reprise des tracés (critère 6.3; ADR-0144, Liquibase 196), en ajout seul. */
@Entity
@Immutable
@Table(name = "reprise_des_traces")
public class RepriseDesTracesJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "declencheur", length = 16, nullable = false)
    private BilanDeReprise.Declencheur declencheur;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "debut", nullable = false)
    private Instant debut;

    @Column(name = "fin", nullable = false)
    private Instant fin;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 20, nullable = false)
    private BilanDeReprise.Statut statut;

    @Column(name = "reconstituees", nullable = false)
    private int reconstituees;

    @Column(name = "sans_chemin", nullable = false)
    private int sansChemin;

    @Column(name = "lieux_inconnus", nullable = false)
    private int lieuxInconnus;

    protected RepriseDesTracesJpa() {
    }

    static RepriseDesTracesJpa de(BilanDeReprise bilan) {
        RepriseDesTracesJpa ligne = new RepriseDesTracesJpa();
        ligne.identifiant = bilan.identifiant();
        ligne.etablissement = bilan.etablissement().code();
        ligne.declencheur = bilan.declencheur();
        ligne.par = bilan.par();
        ligne.debut = bilan.debut();
        ligne.fin = bilan.fin();
        ligne.statut = bilan.statut();
        ligne.reconstituees = bilan.compte().reconstituees();
        ligne.sansChemin = bilan.compte().sansChemin();
        ligne.lieuxInconnus = bilan.compte().lieuxInconnus();
        return ligne;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
