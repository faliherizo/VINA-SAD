package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Rapport d'une application de modèle (ADR-0009), jamais réécrit. */
@Entity
@Table(name = "rapport_application_modele")
public class RapportApplicationModeleJpa {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "modele", length = 60, nullable = false, updatable = false)
    private String modele;

    @Column(name = "applique_a", nullable = false, updatable = false)
    private Instant appliqueA;

    @Column(name = "contenu", nullable = false, updatable = false, columnDefinition = "text")
    private String contenu;

    protected RapportApplicationModeleJpa() {
    }

    RapportApplicationModeleJpa(UUID id, String etablissement, String modele, Instant appliqueA, String contenu) {
        this.id = id;
        this.etablissement = etablissement;
        this.modele = modele;
        this.appliqueA = appliqueA;
        this.contenu = contenu;
    }

    String contenu() { return contenu; }
}
