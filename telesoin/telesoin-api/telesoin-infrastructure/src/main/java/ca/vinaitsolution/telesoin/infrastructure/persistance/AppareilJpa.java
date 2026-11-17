package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Appareil du parc. Le numéro de série sert de clé : c'est l'identifiant du monde physique. */
@Entity
@Table(name = "appareil")
public class AppareilJpa {

    @Id
    @Column(name = "numero_de_serie", length = 64)
    private String numeroDeSerie;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "famille", nullable = false, length = 32)
    private FamilleAppareil famille;

    @Column(name = "modele", length = 128)
    private String modele;

    @Column(name = "entre_en_parc_a", nullable = false)
    private Instant entreEnParcA;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 32)
    private EtatAppareil etat;

    @Column(name = "usager_courant")
    private UUID usagerCourant;

    @Column(name = "attribue_a")
    private Instant attribueA;

    @Column(name = "motif", length = 512)
    private String motif;

    @Column(name = "reattributions", nullable = false)
    private int reattributions;

    public String getNumeroDeSerie() { return numeroDeSerie; }
    public void setNumeroDeSerie(String numeroDeSerie) { this.numeroDeSerie = numeroDeSerie; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public FamilleAppareil getFamille() { return famille; }
    public void setFamille(FamilleAppareil famille) { this.famille = famille; }
    public String getModele() { return modele; }
    public void setModele(String modele) { this.modele = modele; }
    public Instant getEntreEnParcA() { return entreEnParcA; }
    public void setEntreEnParcA(Instant entreEnParcA) { this.entreEnParcA = entreEnParcA; }
    public EtatAppareil getEtat() { return etat; }
    public void setEtat(EtatAppareil etat) { this.etat = etat; }
    public UUID getUsagerCourant() { return usagerCourant; }
    public void setUsagerCourant(UUID usagerCourant) { this.usagerCourant = usagerCourant; }
    public Instant getAttribueA() { return attribueA; }
    public void setAttribueA(Instant attribueA) { this.attribueA = attribueA; }
    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
    public int getReattributions() { return reattributions; }
    public void setReattributions(int reattributions) { this.reattributions = reattributions; }
}
