package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Un tableau de bord (critère 11.3, ADR-0139; Liquibase 188). Les tuiles sont rangées en JSON, que
 * {@link DepotTableauxDeBordJpa} écrit et relit : elles n'ont pas d'histoire propre, seul le tableau en a une. L'auteur
 * et la création ne changent jamais.
 */
@Entity
@Table(name = "tableau_de_bord")
public class TableauDeBordJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "proprietaire", length = 128, nullable = false, updatable = false)
    private String proprietaire;

    @Column(name = "nom", length = 120, nullable = false)
    private String nom;

    // varchar(60000) sur PostgreSQL, nvarchar(max) sur SQL Server : une longueur au-delà de 4000 ferait attendre à la
    // validation un gros objet que SQL Server n'a pas; « text » se valide sur les deux, comme VersionDeReglagesJpa.
    @Column(name = "tuiles", nullable = false, columnDefinition = "text")
    private String tuiles;

    @Column(name = "partage", length = 16, nullable = false)
    private String partage;

    @Column(name = "cree_a", nullable = false, updatable = false)
    private Instant creeA;

    @Column(name = "modifie_a", nullable = false)
    private Instant modifieA;

    protected TableauDeBordJpa() {
    }

    /** Une ligne neuve : son auteur, sa création, et ce qui se réécrit ensuite ({@link #reecrire}). */
    static TableauDeBordJpa nouveau(UUID identifiant, String etablissement, String proprietaire, Instant creeA,
                                    Contenu contenu) {
        TableauDeBordJpa ligne = new TableauDeBordJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = etablissement;
        ligne.proprietaire = proprietaire;
        ligne.creeA = creeA;
        ligne.reecrire(contenu);
        return ligne;
    }

    /** Le contenu réécrit à chaque enregistrement : nom, tuiles en JSON, partage, dernière modification. */
    void reecrire(Contenu contenu) {
        this.nom = contenu.nom();
        this.tuiles = contenu.tuiles();
        this.partage = contenu.partage();
        this.modifieA = contenu.modifieA();
    }

    Contenu contenu() {
        return new Contenu(nom, tuiles, partage, modifieA);
    }

    String etablissement() {
        return etablissement;
    }

    String proprietaire() {
        return proprietaire;
    }

    Instant creeA() {
        return creeA;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }

    /** Ce qui se réécrit, tuiles déjà rangées en JSON. */
    record Contenu(String nom, String tuiles, String partage, Instant modifieA) {
    }
}
