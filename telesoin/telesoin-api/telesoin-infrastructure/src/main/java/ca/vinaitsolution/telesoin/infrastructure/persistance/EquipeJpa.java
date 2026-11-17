package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Équipe clinique. Les membres sont une collection d'éléments : ils n'ont pas de vie propre. */
@Entity
@Table(name = "equipe")
public class EquipeJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "code_point_de_service", nullable = false, length = 64)
    private String codePointDeService;

    @Column(name = "libelle", nullable = false, length = 256)
    private String libelle;

    @Column(name = "active", nullable = false)
    private boolean active;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "equipe_membre", joinColumns = @JoinColumn(name = "equipe_id"))
    @Column(name = "identifiant_utilisateur", length = 128)
    private Set<String> membres = new LinkedHashSet<>();

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getCodePointDeService() { return codePointDeService; }
    public void setCodePointDeService(String code) { this.codePointDeService = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Set<String> getMembres() { return membres; }
    public void setMembres(Set<String> membres) { this.membres = membres; }
}
