package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.Message;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Message de la messagerie interne. Fait en écriture seule, hormis l'horodatage de lecture. */
@Entity
@Table(name = "message")
public class MessageJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Column(name = "auteur", nullable = false, updatable = false, length = 128)
    private String auteur;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_auteur", nullable = false, updatable = false, length = 32)
    private Message.RoleAuteur roleAuteur;

    @Column(name = "contenu", nullable = false, updatable = false, length = 4000)
    private String contenu;

    @Column(name = "envoye_a", nullable = false, updatable = false)
    private Instant envoyeA;

    @Column(name = "lu_a")
    private Instant luA;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getAuteur() { return auteur; }
    public void setAuteur(String auteur) { this.auteur = auteur; }
    public Message.RoleAuteur getRoleAuteur() { return roleAuteur; }
    public void setRoleAuteur(Message.RoleAuteur roleAuteur) { this.roleAuteur = roleAuteur; }
    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }
    public Instant getEnvoyeA() { return envoyeA; }
    public void setEnvoyeA(Instant envoyeA) { this.envoyeA = envoyeA; }
    public Instant getLuA() { return luA; }
    public void setLuA(Instant luA) { this.luA = luA; }
}
