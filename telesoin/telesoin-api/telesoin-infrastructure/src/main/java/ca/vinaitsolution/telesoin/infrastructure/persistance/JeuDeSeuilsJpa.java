package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Version datée des seuils d'un usager. Régime versionné (décision d'architecture AD-03) : aucune
 * ligne n'est jamais mise à jour, chaque ajustement insère une nouvelle version.
 */
@Entity
@Table(name = "jeu_seuils")
public class JeuDeSeuilsJpa {

    @Id
    @jakarta.persistence.GeneratedValue
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "numero_version", nullable = false)
    private int numeroVersion;

    @Column(name = "entree_en_vigueur", nullable = false)
    private Instant entreeEnVigueur;

    @Column(name = "auteur", nullable = false, length = 128)
    private String auteur;

    @Column(name = "motif", length = 512)
    private String motif;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "jeu_seuils_ligne", joinColumns = @JoinColumn(name = "jeu_seuils_id"))
    private List<LigneSeuil> lignes = new ArrayList<>();

    @Embeddable
    public static class LigneSeuil {

        @Enumerated(EnumType.STRING)
        @Column(name = "parametre", nullable = false, length = 48)
        private Parametre parametre;

        @Column(name = "borne_inferieure", precision = 12, scale = 3)
        private BigDecimal borneInferieure;

        @Column(name = "borne_superieure", precision = 12, scale = 3)
        private BigDecimal borneSuperieure;

        public Parametre getParametre() {
            return parametre;
        }

        public void setParametre(Parametre parametre) {
            this.parametre = parametre;
        }

        public BigDecimal getBorneInferieure() {
            return borneInferieure;
        }

        public void setBorneInferieure(BigDecimal borneInferieure) {
            this.borneInferieure = borneInferieure;
        }

        public BigDecimal getBorneSuperieure() {
            return borneSuperieure;
        }

        public void setBorneSuperieure(BigDecimal borneSuperieure) {
            this.borneSuperieure = borneSuperieure;
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getUsagerId() {
        return usagerId;
    }

    public void setUsagerId(UUID usagerId) {
        this.usagerId = usagerId;
    }

    public int getNumeroVersion() {
        return numeroVersion;
    }

    public void setNumeroVersion(int numeroVersion) {
        this.numeroVersion = numeroVersion;
    }

    public Instant getEntreeEnVigueur() {
        return entreeEnVigueur;
    }

    public void setEntreeEnVigueur(Instant entreeEnVigueur) {
        this.entreeEnVigueur = entreeEnVigueur;
    }

    public String getAuteur() {
        return auteur;
    }

    public void setAuteur(String auteur) {
        this.auteur = auteur;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public List<LigneSeuil> getLignes() {
        return lignes;
    }

    public void setLignes(List<LigneSeuil> lignes) {
        this.lignes = lignes;
    }
}
