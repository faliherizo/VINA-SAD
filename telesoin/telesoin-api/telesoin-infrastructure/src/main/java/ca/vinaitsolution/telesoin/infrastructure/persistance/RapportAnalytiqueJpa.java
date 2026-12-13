package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Un rapport composé dans le constructeur (critère 11.3, ADR-0098; Liquibase 139). Colonnes et filtres sont rangés en
 * JSON, que {@link DepotRapportsAnalytiquesJpa} écrit et relit : ils n'ont pas d'histoire propre, seul le rapport en a
 * une. L'auteur et la création ne changent jamais.
 */
@Entity
@Table(name = "rapport_analytique")
public class RapportAnalytiqueJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "proprietaire", length = 128, nullable = false, updatable = false)
    private String proprietaire;

    @Column(name = "nom", length = 120, nullable = false)
    private String nom;

    @Column(name = "vue", length = 63, nullable = false)
    private String vue;

    @Column(name = "colonnes", length = 2000, nullable = false)
    private String colonnes;

    @Column(name = "filtres", length = 4000, nullable = false)
    private String filtres;

    @Column(name = "compter", nullable = false)
    private boolean compter;

    @Column(name = "partage", length = 16, nullable = false)
    private String partage;

    @Column(name = "cree_a", nullable = false, updatable = false)
    private Instant creeA;

    @Column(name = "modifie_a", nullable = false)
    private Instant modifieA;

    protected RapportAnalytiqueJpa() {
    }

    /** Une ligne neuve : son auteur, sa création, et ce qui se réécrit ensuite ({@link #reecrire}). */
    static RapportAnalytiqueJpa nouveau(UUID identifiant, String etablissement, String proprietaire, Instant creeA,
                                        Contenu contenu) {
        RapportAnalytiqueJpa ligne = new RapportAnalytiqueJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = etablissement;
        ligne.proprietaire = proprietaire;
        ligne.creeA = creeA;
        ligne.reecrire(contenu);
        return ligne;
    }

    /** Le contenu réécrit à chaque enregistrement : nom, définition en JSON, partage, dernière modification. */
    void reecrire(Contenu contenu) {
        this.nom = contenu.nom();
        this.vue = contenu.vue();
        this.colonnes = contenu.colonnes();
        this.filtres = contenu.filtres();
        this.compter = contenu.compter();
        this.partage = contenu.partage();
        this.modifieA = contenu.modifieA();
    }

    Contenu contenu() {
        return new Contenu(nom, vue, colonnes, filtres, compter, partage, modifieA);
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

    /** Ce qui se réécrit, colonnes et filtres déjà rangés en JSON. */
    record Contenu(String nom, String vue, String colonnes, String filtres, boolean compter, String partage,
                   Instant modifieA) {
    }
}
