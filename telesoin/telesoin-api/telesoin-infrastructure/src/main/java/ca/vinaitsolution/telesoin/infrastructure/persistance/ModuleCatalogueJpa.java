package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;

/** Ligne du catalogue des modules (US-103). Écrite au démarrage seulement, jamais supprimée. */
@Entity
@Table(name = "module_catalogue")
public class ModuleCatalogueJpa {

    @Id
    @Column(name = "cle", nullable = false, updatable = false, length = 41)
    private String cle;

    @Column(name = "version", nullable = false, length = 32)
    private String version;

    @Column(name = "cle_libelle", nullable = false, length = 120)
    private String cleLibelle;

    @Column(name = "socle", nullable = false)
    private boolean socle;

    @Column(name = "declare_a", nullable = false, updatable = false)
    private Instant declareA;

    @Column(name = "retire_a")
    private Instant retireA;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "module_dependance", joinColumns = @JoinColumn(name = "module_cle"))
    @Column(name = "requiert_cle", length = 41)
    private Set<String> dependances = new TreeSet<>();

    protected ModuleCatalogueJpa() {
    }

    ModuleCatalogueJpa(String cle, Instant declareA) {
        this.cle = cle;
        this.declareA = declareA;
    }

    void decrire(String version, String cleLibelle, boolean socle, Set<String> dependances,
                 Instant retireA) {
        this.version = version;
        this.cleLibelle = cleLibelle;
        this.socle = socle;
        this.dependances.clear();
        this.dependances.addAll(dependances);
        this.retireA = retireA;
    }

    String cle() { return cle; }
    String version() { return version; }
    String cleLibelle() { return cleLibelle; }
    boolean socle() { return socle; }
    Instant declareA() { return declareA; }
    Instant retireA() { return retireA; }
    Set<String> dependances() { return dependances; }
}
