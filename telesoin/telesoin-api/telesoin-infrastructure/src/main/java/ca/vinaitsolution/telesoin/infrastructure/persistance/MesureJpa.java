package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Unite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Fait clinique en écriture seule (décision d'architecture AD-03). */
@Entity
@Table(name = "mesure")
public class MesureJpa {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "parametre", nullable = false, length = 48)
    private Parametre parametre;

    @Column(name = "valeur", nullable = false, precision = 12, scale = 3)
    private BigDecimal valeur;

    @Enumerated(EnumType.STRING)
    @Column(name = "unite", nullable = false, length = 32)
    private Unite unite;

    /** Heure réelle de la prise de mesure — distincte de la réception. */
    @Column(name = "prise_a", nullable = false)
    private Instant priseA;

    /** Heure d'arrivée sur la plateforme. L'écart mesure la connectivité du domicile. */
    @Column(name = "recue_a", nullable = false)
    private Instant recueA;

    @Column(name = "numero_serie_appareil", length = 64)
    private String numeroSerieAppareil;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_collecte", nullable = false, length = 32)
    private ModeCollecte modeCollecte;

    @Column(name = "mesure_corrigee")
    private UUID mesureCorrigee;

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

    public String getEtablissement() {
        return etablissement;
    }

    public void setEtablissement(String etablissement) {
        this.etablissement = etablissement;
    }

    public Parametre getParametre() {
        return parametre;
    }

    public void setParametre(Parametre parametre) {
        this.parametre = parametre;
    }

    public BigDecimal getValeur() {
        return valeur;
    }

    public void setValeur(BigDecimal valeur) {
        this.valeur = valeur;
    }

    public Unite getUnite() {
        return unite;
    }

    public void setUnite(Unite unite) {
        this.unite = unite;
    }

    public Instant getPriseA() {
        return priseA;
    }

    public void setPriseA(Instant priseA) {
        this.priseA = priseA;
    }

    public Instant getRecueA() {
        return recueA;
    }

    public void setRecueA(Instant recueA) {
        this.recueA = recueA;
    }

    public String getNumeroSerieAppareil() {
        return numeroSerieAppareil;
    }

    public void setNumeroSerieAppareil(String numeroSerieAppareil) {
        this.numeroSerieAppareil = numeroSerieAppareil;
    }

    public ModeCollecte getModeCollecte() {
        return modeCollecte;
    }

    public void setModeCollecte(ModeCollecte modeCollecte) {
        this.modeCollecte = modeCollecte;
    }

    public UUID getMesureCorrigee() {
        return mesureCorrigee;
    }

    public void setMesureCorrigee(UUID mesureCorrigee) {
        this.mesureCorrigee = mesureCorrigee;
    }
}
