package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Profil d'utilisateur : ce qu'une personne montre d'elle aux autres. */
@Entity
@Table(name = "profil_utilisateur")
public class ProfilUtilisateurJpa {

    @Id
    @Column(name = "identifiant_utilisateur", length = 128)
    private String identifiantUtilisateur;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "nom_affichage", nullable = false, length = 120)
    private String nomAffichage;

    /**
     * Valeur du référentiel des métiers (Liquibase 061, ex-énumération); vide tant que la personne
     * n'a rien déclaré — le profil montre alors la valeur générique de l'établissement.
     */
    @Column(name = "profession_valeur_id")
    private UUID profession;

    @Column(name = "precision_profession", length = 120)
    private String precisionProfession;

    /**
     * Photo ré-encodée par l'adaptateur, jamais les octets reçus.
     *
     * <p>Conservée en base plutôt que sur un stockage d'objets : quelques centaines de kilo-octets
     * par personne, sur un pilote de quatre cents usagers, tiennent sans difficulté. Introduire un
     * service de stockage ajouterait un composant à exploiter, à sauvegarder et à sécuriser pour un
     * volume que la base absorbe sans le sentir.
     */
    // Pas de « @Lob » : il impose une sémantique de gros objet que les deux moteurs
    // n'implémentent pas de la même façon, et la validation de schéma échoue sur l'un
    // ou l'autre. Une longueur explicite suffit — une photo normalisée fait
    // quelques dizaines de kilo-octets.
    @Column(name = "photo", length = 1024 * 1024)
    private byte[] photo;

    @Column(name = "photo_type", length = 32)
    private String photoType;

    @Column(name = "photo_deposee_a")
    private Instant photoDeposeeA;

    @Column(name = "modifie_a")
    private Instant modifieA;

    public String getIdentifiantUtilisateur() { return identifiantUtilisateur; }
    public void setIdentifiantUtilisateur(String valeur) { this.identifiantUtilisateur = valeur; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String valeur) { this.etablissement = valeur; }
    public String getNomAffichage() { return nomAffichage; }
    public void setNomAffichage(String valeur) { this.nomAffichage = valeur; }
    public UUID getProfession() { return profession; }
    public void setProfession(UUID valeur) { this.profession = valeur; }
    public String getPrecisionProfession() { return precisionProfession; }
    public void setPrecisionProfession(String valeur) { this.precisionProfession = valeur; }
    public byte[] getPhoto() { return photo; }
    public void setPhoto(byte[] valeur) { this.photo = valeur; }
    public String getPhotoType() { return photoType; }
    public void setPhotoType(String valeur) { this.photoType = valeur; }
    public Instant getPhotoDeposeeA() { return photoDeposeeA; }
    public void setPhotoDeposeeA(Instant valeur) { this.photoDeposeeA = valeur; }
    public Instant getModifieA() { return modifieA; }
    public void setModifieA(Instant valeur) { this.modifieA = valeur; }
}
