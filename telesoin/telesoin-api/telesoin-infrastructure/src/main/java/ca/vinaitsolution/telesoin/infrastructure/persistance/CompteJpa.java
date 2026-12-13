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
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Compte d'accès.
 *
 * <p>L'empreinte du mot de passe y figure ; le mot de passe, jamais. Les rôles sont chargés
 * <strong>avec</strong> le compte : ils sont lus à chaque authentification, et une lecture
 * différée produirait une seconde requête à chaque ouverture de session.
 */
@Entity
@Table(name = "compte_utilisateur")
public class CompteJpa {

    @Id
    @Column(name = "identifiant", length = 128)
    private String identifiant;

    /** Identité sous laquelle le compte agit ; égale à l'identifiant de connexion pour un
     *  professionnel, égale à l'UUID de sa fiche pour un usager. */
    @Column(name = "identifiant_metier", nullable = false, length = 128)
    private String identifiantMetier;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "nom_affichage", nullable = false, length = 180)
    private String nomAffichage;

    @Column(name = "empreinte_mot_de_passe", nullable = false, length = 120)
    private String empreinteMotDePasse;

    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    @Column(name = "echecs_consecutifs", nullable = false)
    private int echecsConsecutifs;

    @Column(name = "verrouille_jusqua")
    private Instant verrouilleJusqua;

    @Column(name = "derniere_connexion")
    private Instant derniereConnexion;

    @Column(name = "mot_de_passe_a_changer", nullable = false)
    private boolean motDePasseAChanger;

    @Column(name = "creee_a", nullable = false)
    private Instant creeeA;

    /**
     * Langue de l'interface retenue au profil (Liquibase 162, ADR-0120) : lue et écrite par
     * {@link PreferencesDeLangueRepository} seul. Ni insérée ni mise à jour avec le compte, pour que son
     * enregistrement n'écrase jamais un choix posé entre-temps.
     */
    @Column(name = "langue_preferee", length = 2, insertable = false, updatable = false)
    private String languePreferee;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "compte_role", joinColumns = @JoinColumn(name = "compte"))
    @Column(name = "role", nullable = false, length = 64)
    private Set<String> roles = new LinkedHashSet<>();

    public String getIdentifiant() { return identifiant; }
    public void setIdentifiant(String identifiant) { this.identifiant = identifiant; }
    public String getIdentifiantMetier() { return identifiantMetier; }
    public void setIdentifiantMetier(String valeur) { this.identifiantMetier = valeur; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getNomAffichage() { return nomAffichage; }
    public void setNomAffichage(String nomAffichage) { this.nomAffichage = nomAffichage; }
    public String getEmpreinteMotDePasse() { return empreinteMotDePasse; }
    public void setEmpreinteMotDePasse(String empreinte) { this.empreinteMotDePasse = empreinte; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public int getEchecsConsecutifs() { return echecsConsecutifs; }
    public void setEchecsConsecutifs(int echecs) { this.echecsConsecutifs = echecs; }
    public Instant getVerrouilleJusqua() { return verrouilleJusqua; }
    public void setVerrouilleJusqua(Instant valeur) { this.verrouilleJusqua = valeur; }
    public Instant getDerniereConnexion() { return derniereConnexion; }
    public void setDerniereConnexion(Instant valeur) { this.derniereConnexion = valeur; }
    public boolean isMotDePasseAChanger() { return motDePasseAChanger; }
    public void setMotDePasseAChanger(boolean valeur) { this.motDePasseAChanger = valeur; }
    public Instant getCreeeA() { return creeeA; }
    public void setCreeeA(Instant creeeA) { this.creeeA = creeeA; }
    public Set<String> getRoles() { return roles; }
    public void setRoles(Set<String> roles) { this.roles = roles; }
}
