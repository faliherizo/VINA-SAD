package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Les totaux d'un relevé mensuel clos (US-630, Liquibase 386 / 387) : figés, jamais mis à jour. Les colonnes
 * {@code ct_} et {@code lt_} portent le court terme (item 12) et le long terme (item 11).
 */
@Entity
@Immutable
@Table(name = "releve_mensuel_clos")
public class ReleveMensuelClosJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "mois", length = 7, nullable = false)
    private String mois;

    @Column(name = "modele", length = 16, nullable = false)
    private String modele;

    @Column(name = "annee_du_contrat", nullable = false)
    private int anneeDuContrat;

    @Column(name = "version_de_la_grille", nullable = false)
    private int versionDeLaGrille;

    @Column(name = "actifs_au_debut", nullable = false)
    private int actifsAuDebut;

    @Column(name = "nouveaux", nullable = false)
    private int nouveaux;

    @Column(name = "termines", nullable = false)
    private int termines;

    @Column(name = "actifs_a_la_fin", nullable = false)
    private int actifsALaFin;

    @Column(name = "bascules_en_long_terme", nullable = false)
    private int basculesEnLongTerme;

    @Column(name = "ct_facturables", nullable = false)
    private int facturablesCt;

    @Column(name = "ct_cout_unitaire_annuel", precision = 14, scale = 2, nullable = false)
    private BigDecimal coutUnitaireAnnuelCt;

    @Column(name = "ct_montant", precision = 14, scale = 2, nullable = false)
    private BigDecimal montantCt;

    @Column(name = "ct_cumul_usagers_mois", nullable = false)
    private long cumulUsagersMoisCt;

    @Column(name = "ct_volume_annuel")
    private Long volumeAnnuelCt;

    @Column(name = "ct_consommation")
    private Long consommationCt;

    @Column(name = "ct_ecart_au_prorata")
    private Long ecartAuProrataCt;

    @Column(name = "ct_alerte", nullable = false)
    private boolean alerteCt;

    @Column(name = "lt_facturables", nullable = false)
    private int facturablesLt;

    @Column(name = "lt_cout_unitaire_annuel", precision = 14, scale = 2, nullable = false)
    private BigDecimal coutUnitaireAnnuelLt;

    @Column(name = "lt_montant", precision = 14, scale = 2, nullable = false)
    private BigDecimal montantLt;

    @Column(name = "lt_cumul_usagers_mois", nullable = false)
    private long cumulUsagersMoisLt;

    @Column(name = "lt_volume_annuel")
    private Long volumeAnnuelLt;

    @Column(name = "lt_consommation")
    private Long consommationLt;

    @Column(name = "lt_ecart_au_prorata")
    private Long ecartAuProrataLt;

    @Column(name = "lt_alerte", nullable = false)
    private boolean alerteLt;

    @Column(name = "montant_total", precision = 14, scale = 2, nullable = false)
    private BigDecimal montantTotal;

    @Column(name = "version_du_sel", nullable = false)
    private int versionDuSel;

    @Column(name = "empreinte", length = 64, nullable = false)
    private String empreinte;

    @Column(name = "clos_le", nullable = false)
    private Instant closLe;

    @Column(name = "clos_par", length = 128, nullable = false)
    private String closPar;

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID valeur) { this.identifiant = valeur; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String valeur) { this.etablissement = valeur; }
    public String getMois() { return mois; }
    public void setMois(String valeur) { this.mois = valeur; }
    public String getModele() { return modele; }
    public void setModele(String valeur) { this.modele = valeur; }
    public int getAnneeDuContrat() { return anneeDuContrat; }
    public void setAnneeDuContrat(int valeur) { this.anneeDuContrat = valeur; }
    public int getVersionDeLaGrille() { return versionDeLaGrille; }
    public void setVersionDeLaGrille(int valeur) { this.versionDeLaGrille = valeur; }
    public int getActifsAuDebut() { return actifsAuDebut; }
    public void setActifsAuDebut(int valeur) { this.actifsAuDebut = valeur; }
    public int getNouveaux() { return nouveaux; }
    public void setNouveaux(int valeur) { this.nouveaux = valeur; }
    public int getTermines() { return termines; }
    public void setTermines(int valeur) { this.termines = valeur; }
    public int getActifsALaFin() { return actifsALaFin; }
    public void setActifsALaFin(int valeur) { this.actifsALaFin = valeur; }
    public int getBasculesEnLongTerme() { return basculesEnLongTerme; }
    public void setBasculesEnLongTerme(int valeur) { this.basculesEnLongTerme = valeur; }
    public int getFacturablesCt() { return facturablesCt; }
    public void setFacturablesCt(int valeur) { this.facturablesCt = valeur; }
    public BigDecimal getCoutUnitaireAnnuelCt() { return coutUnitaireAnnuelCt; }
    public void setCoutUnitaireAnnuelCt(BigDecimal valeur) { this.coutUnitaireAnnuelCt = valeur; }
    public BigDecimal getMontantCt() { return montantCt; }
    public void setMontantCt(BigDecimal valeur) { this.montantCt = valeur; }
    public long getCumulUsagersMoisCt() { return cumulUsagersMoisCt; }
    public void setCumulUsagersMoisCt(long valeur) { this.cumulUsagersMoisCt = valeur; }
    public Long getVolumeAnnuelCt() { return volumeAnnuelCt; }
    public void setVolumeAnnuelCt(Long valeur) { this.volumeAnnuelCt = valeur; }
    public Long getConsommationCt() { return consommationCt; }
    public void setConsommationCt(Long valeur) { this.consommationCt = valeur; }
    public Long getEcartAuProrataCt() { return ecartAuProrataCt; }
    public void setEcartAuProrataCt(Long valeur) { this.ecartAuProrataCt = valeur; }
    public boolean isAlerteCt() { return alerteCt; }
    public void setAlerteCt(boolean valeur) { this.alerteCt = valeur; }
    public int getFacturablesLt() { return facturablesLt; }
    public void setFacturablesLt(int valeur) { this.facturablesLt = valeur; }
    public BigDecimal getCoutUnitaireAnnuelLt() { return coutUnitaireAnnuelLt; }
    public void setCoutUnitaireAnnuelLt(BigDecimal valeur) { this.coutUnitaireAnnuelLt = valeur; }
    public BigDecimal getMontantLt() { return montantLt; }
    public void setMontantLt(BigDecimal valeur) { this.montantLt = valeur; }
    public long getCumulUsagersMoisLt() { return cumulUsagersMoisLt; }
    public void setCumulUsagersMoisLt(long valeur) { this.cumulUsagersMoisLt = valeur; }
    public Long getVolumeAnnuelLt() { return volumeAnnuelLt; }
    public void setVolumeAnnuelLt(Long valeur) { this.volumeAnnuelLt = valeur; }
    public Long getConsommationLt() { return consommationLt; }
    public void setConsommationLt(Long valeur) { this.consommationLt = valeur; }
    public Long getEcartAuProrataLt() { return ecartAuProrataLt; }
    public void setEcartAuProrataLt(Long valeur) { this.ecartAuProrataLt = valeur; }
    public boolean isAlerteLt() { return alerteLt; }
    public void setAlerteLt(boolean valeur) { this.alerteLt = valeur; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public void setMontantTotal(BigDecimal valeur) { this.montantTotal = valeur; }
    public int getVersionDuSel() { return versionDuSel; }
    public void setVersionDuSel(int valeur) { this.versionDuSel = valeur; }
    public String getEmpreinte() { return empreinte; }
    public void setEmpreinte(String valeur) { this.empreinte = valeur; }
    public Instant getClosLe() { return closLe; }
    public void setClosLe(Instant valeur) { this.closLe = valeur; }
    public String getClosPar() { return closPar; }
    public void setClosPar(String valeur) { this.closPar = valeur; }
}
