package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Un rôle d'établissement et ses permissions (DYN-04). */
@Entity
@Table(name = "role_etablissement")
public class RoleEtablissementJpa {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "code", length = 40, nullable = false, updatable = false)
    private String code;

    @Column(name = "libelle", length = 120, nullable = false)
    private String libelle;

    @Column(name = "actif", nullable = false)
    private boolean actif;

    @Column(name = "role_de_depart", length = 40, updatable = false)
    private String roleDeDepart;

    @Column(name = "consomme_licence", nullable = false)
    private boolean consommeLicence;

    @Column(name = "portee", length = 20, nullable = false)
    private String portee = "ETABLISSEMENT";

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "role_permission", joinColumns = @JoinColumn(name = "role_id"))
    @Column(name = "permission", length = 80, nullable = false)
    private Set<String> permissions = new HashSet<>();

    protected RoleEtablissementJpa() {
    }

    RoleEtablissementJpa(UUID id, String etablissement, String code, String roleDeDepart, boolean consommeLicence) {
        this.id = id;
        this.etablissement = etablissement;
        this.code = code;
        this.roleDeDepart = roleDeDepart;
        this.consommeLicence = consommeLicence;
    }

    UUID id() { return id; }
    String code() { return code; }
    String libelle() { return libelle; }
    boolean actif() { return actif; }
    String roleDeDepart() { return roleDeDepart; }
    boolean consommeLicence() { return consommeLicence; }
    Set<String> permissions() { return permissions; }
    String portee() { return portee; }

    void actualiser(String nouveauLibelle, boolean estActif, Set<String> nouvellesPermissions) {
        this.libelle = nouveauLibelle;
        this.actif = estActif;
        this.permissions.clear();
        this.permissions.addAll(nouvellesPermissions);
    }

    void porter(String nouvellePortee) {
        this.portee = nouvellePortee;
    }
}
