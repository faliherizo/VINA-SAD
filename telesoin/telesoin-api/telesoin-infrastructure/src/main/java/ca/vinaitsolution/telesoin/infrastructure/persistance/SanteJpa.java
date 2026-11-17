package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.sante.CategorieAllergie;
import ca.vinaitsolution.telesoin.domain.sante.Criticite;
import ca.vinaitsolution.telesoin.domain.sante.NiveauDUrgence;
import ca.vinaitsolution.telesoin.domain.sante.SourceDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import ca.vinaitsolution.telesoin.domain.sante.StatutConsultation;
import ca.vinaitsolution.telesoin.domain.sante.StatutProbleme;
import ca.vinaitsolution.telesoin.domain.sante.SystemeDeCodage;
import ca.vinaitsolution.telesoin.domain.sante.TypeDeConsultation;
import ca.vinaitsolution.telesoin.domain.sante.VoieDAdministration;
import ca.vinaitsolution.telesoin.domain.sante.VoieDeTemperature;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entités du dossier de santé.
 *
 * <p>Regroupées dans un même fichier parce qu'elles forment un tout : sept tables qui ne se lisent
 * qu'ensemble, et dont les colonnes doivent se répondre. Les éparpiller ferait qu'une évolution du
 * modèle en oublierait une.
 *
 * <p>Toutes portent {@code etablissement} — sauf {@link ProduitJpa}, référentiel public (AD-35).
 * C'est la seule exception du contexte, et elle est nommée à l'endroit où elle apparaît.
 */
public final class SanteJpa {

    private SanteJpa() {
    }

    @Entity
    @Table(name = "sante_probleme")
    public static class ProblemeJpa {

        @Id
        private UUID identifiant;

        @Column(name = "usager_id", nullable = false, updatable = false)
        private UUID usagerId;

        @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
        private String etablissement;

        @Column(name = "libelle", nullable = false, updatable = false, length = 200)
        private String libelle;

        @Enumerated(EnumType.STRING)
        @Column(name = "systeme_de_codage", updatable = false, length = 16)
        private SystemeDeCodage systemeDeCodage;

        @Column(name = "code", updatable = false, length = 32)
        private String code;

        @Column(name = "constate_a", nullable = false, updatable = false)
        private Instant constateA;

        @Column(name = "precision_clinique", updatable = false, length = 2000)
        private String precisionClinique;

        @Column(name = "consigne_a", nullable = false, updatable = false)
        private Instant consigneA;

        @Column(name = "consigne_par", nullable = false, updatable = false, length = 128)
        private String consignePar;

        @Enumerated(EnumType.STRING)
        @Column(name = "statut", nullable = false, length = 16)
        private StatutProbleme statut;

        @Column(name = "resolu_a")
        private Instant resoluA;

        @Column(name = "resolu_par", length = 128)
        private String resoluPar;

        @Column(name = "errone_motif", length = 500)
        private String erroneMotif;

        @Column(name = "errone_par", length = 128)
        private String erronePar;

        public UUID getIdentifiant() { return identifiant; }
        public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
        public UUID getUsagerId() { return usagerId; }
        public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
        public String getEtablissement() { return etablissement; }
        public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
        public String getLibelle() { return libelle; }
        public void setLibelle(String libelle) { this.libelle = libelle; }
        public SystemeDeCodage getSystemeDeCodage() { return systemeDeCodage; }
        public void setSystemeDeCodage(SystemeDeCodage systemeDeCodage) { this.systemeDeCodage = systemeDeCodage; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public Instant getConstateA() { return constateA; }
        public void setConstateA(Instant constateA) { this.constateA = constateA; }
        public String getPrecisionClinique() { return precisionClinique; }
        public void setPrecisionClinique(String precisionClinique) { this.precisionClinique = precisionClinique; }
        public Instant getConsigneA() { return consigneA; }
        public void setConsigneA(Instant consigneA) { this.consigneA = consigneA; }
        public String getConsignePar() { return consignePar; }
        public void setConsignePar(String consignePar) { this.consignePar = consignePar; }
        public StatutProbleme getStatut() { return statut; }
        public void setStatut(StatutProbleme statut) { this.statut = statut; }
        public Instant getResoluA() { return resoluA; }
        public void setResoluA(Instant resoluA) { this.resoluA = resoluA; }
        public String getResoluPar() { return resoluPar; }
        public void setResoluPar(String resoluPar) { this.resoluPar = resoluPar; }
        public String getErroneMotif() { return erroneMotif; }
        public void setErroneMotif(String erroneMotif) { this.erroneMotif = erroneMotif; }
        public String getErronePar() { return erronePar; }
        public void setErronePar(String erronePar) { this.erronePar = erronePar; }
    }

    @Entity
    @Table(name = "sante_allergie")
    public static class AllergieJpa {

        @Id
        private UUID identifiant;

        @Column(name = "usager_id", nullable = false, updatable = false)
        private UUID usagerId;

        @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
        private String etablissement;

        @Column(name = "substance", nullable = false, updatable = false, length = 160)
        private String substance;

        @Enumerated(EnumType.STRING)
        @Column(name = "categorie", nullable = false, updatable = false, length = 24)
        private CategorieAllergie categorie;

        @Enumerated(EnumType.STRING)
        @Column(name = "criticite", nullable = false, length = 32)
        private Criticite criticite;

        @Column(name = "reaction", length = 1000)
        private String reaction;

        @Column(name = "consignee_a", nullable = false, updatable = false)
        private Instant consigneeA;

        @Column(name = "consignee_par", nullable = false, updatable = false, length = 128)
        private String consigneePar;

        @Enumerated(EnumType.STRING)
        @Column(name = "statut", nullable = false, length = 16)
        private StatutAllergie statut;

        @Column(name = "revisee_a")
        private Instant reviseeA;

        @Column(name = "revisee_par", length = 128)
        private String reviseePar;

        @Column(name = "motif_de_revision", length = 500)
        private String motifDeRevision;

        public UUID getIdentifiant() { return identifiant; }
        public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
        public UUID getUsagerId() { return usagerId; }
        public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
        public String getEtablissement() { return etablissement; }
        public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
        public String getSubstance() { return substance; }
        public void setSubstance(String substance) { this.substance = substance; }
        public CategorieAllergie getCategorie() { return categorie; }
        public void setCategorie(CategorieAllergie categorie) { this.categorie = categorie; }
        public Criticite getCriticite() { return criticite; }
        public void setCriticite(Criticite criticite) { this.criticite = criticite; }
        public String getReaction() { return reaction; }
        public void setReaction(String reaction) { this.reaction = reaction; }
        public Instant getConsigneeA() { return consigneeA; }
        public void setConsigneeA(Instant consigneeA) { this.consigneeA = consigneeA; }
        public String getConsigneePar() { return consigneePar; }
        public void setConsigneePar(String consigneePar) { this.consigneePar = consigneePar; }
        public StatutAllergie getStatut() { return statut; }
        public void setStatut(StatutAllergie statut) { this.statut = statut; }
        public Instant getReviseeA() { return reviseeA; }
        public void setReviseeA(Instant reviseeA) { this.reviseeA = reviseeA; }
        public String getReviseePar() { return reviseePar; }
        public void setReviseePar(String reviseePar) { this.reviseePar = reviseePar; }
        public String getMotifDeRevision() { return motifDeRevision; }
        public void setMotifDeRevision(String motifDeRevision) { this.motifDeRevision = motifDeRevision; }
    }

    @Entity
    @Table(name = "sante_statut_allergique")
    public static class StatutAllergiqueJpa {

        @Id
        @Column(name = "usager_id")
        private UUID usagerId;

        @Column(name = "etablissement", nullable = false, length = 32)
        private String etablissement;

        @Enumerated(EnumType.STRING)
        @Column(name = "etat", nullable = false, length = 24)
        private StatutAllergiqueDuDossier.Etat etat;

        @Column(name = "declare_a")
        private Instant declareA;

        @Column(name = "declare_par", length = 128)
        private String declarePar;

        public UUID getUsagerId() { return usagerId; }
        public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
        public String getEtablissement() { return etablissement; }
        public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
        public StatutAllergiqueDuDossier.Etat getEtat() { return etat; }
        public void setEtat(StatutAllergiqueDuDossier.Etat etat) { this.etat = etat; }
        public Instant getDeclareA() { return declareA; }
        public void setDeclareA(Instant declareA) { this.declareA = declareA; }
        public String getDeclarePar() { return declarePar; }
        public void setDeclarePar(String declarePar) { this.declarePar = declarePar; }
    }

    @Entity
    @Table(name = "sante_medication")
    public static class MedicationJpa {

        @Id
        private UUID identifiant;

        @Column(name = "usager_id", nullable = false, updatable = false)
        private UUID usagerId;

        @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
        private String etablissement;

        // Sans clé étrangère vers sante_produit : un produit retiré du répertoire ne doit pas
        // rendre illisible le dossier d'une personne qui le prend encore (AD-35, règle M1).
        @Column(name = "produit_code", updatable = false, length = 32)
        private String produitCode;

        @Column(name = "denomination_saisie", nullable = false, updatable = false, length = 240)
        private String denominationSaisie;

        @Column(name = "posologie", nullable = false, updatable = false, length = 240)
        private String posologie;

        @Enumerated(EnumType.STRING)
        @Column(name = "voie", nullable = false, updatable = false, length = 24)
        private VoieDAdministration voie;

        @Enumerated(EnumType.STRING)
        @Column(name = "source", nullable = false, updatable = false, length = 24)
        private SourceDeLaMedication source;

        @Column(name = "prescripteur", updatable = false, length = 160)
        private String prescripteur;

        @Column(name = "debut_a", nullable = false, updatable = false)
        private Instant debutA;

        @Column(name = "consignee_a", nullable = false, updatable = false)
        private Instant consigneeA;

        @Column(name = "consignee_par", nullable = false, updatable = false, length = 128)
        private String consigneePar;

        @Column(name = "derogation_allergie", updatable = false, length = 500)
        private String derogationAllergie;

        @Column(name = "fin_a")
        private Instant finA;

        @Column(name = "motif_arret", length = 500)
        private String motifArret;

        @Column(name = "arretee_par", length = 128)
        private String arreteePar;

        public UUID getIdentifiant() { return identifiant; }
        public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
        public UUID getUsagerId() { return usagerId; }
        public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
        public String getEtablissement() { return etablissement; }
        public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
        public String getProduitCode() { return produitCode; }
        public void setProduitCode(String produitCode) { this.produitCode = produitCode; }
        public String getDenominationSaisie() { return denominationSaisie; }
        public void setDenominationSaisie(String denominationSaisie) { this.denominationSaisie = denominationSaisie; }
        public String getPosologie() { return posologie; }
        public void setPosologie(String posologie) { this.posologie = posologie; }
        public VoieDAdministration getVoie() { return voie; }
        public void setVoie(VoieDAdministration voie) { this.voie = voie; }
        public SourceDeLaMedication getSource() { return source; }
        public void setSource(SourceDeLaMedication source) { this.source = source; }
        public String getPrescripteur() { return prescripteur; }
        public void setPrescripteur(String prescripteur) { this.prescripteur = prescripteur; }
        public Instant getDebutA() { return debutA; }
        public void setDebutA(Instant debutA) { this.debutA = debutA; }
        public Instant getConsigneeA() { return consigneeA; }
        public void setConsigneeA(Instant consigneeA) { this.consigneeA = consigneeA; }
        public String getConsigneePar() { return consigneePar; }
        public void setConsigneePar(String consigneePar) { this.consigneePar = consigneePar; }
        public String getDerogationAllergie() { return derogationAllergie; }
        public void setDerogationAllergie(String derogationAllergie) { this.derogationAllergie = derogationAllergie; }
        public Instant getFinA() { return finA; }
        public void setFinA(Instant finA) { this.finA = finA; }
        public String getMotifArret() { return motifArret; }
        public void setMotifArret(String motifArret) { this.motifArret = motifArret; }
        public String getArreteePar() { return arreteePar; }
        public void setArreteePar(String arreteePar) { this.arreteePar = arreteePar; }
    }

    @Entity
    @Table(name = "sante_consultation")
    public static class ConsultationJpa {

        @Id
        private UUID identifiant;

        @Column(name = "usager_id", nullable = false, updatable = false)
        private UUID usagerId;

        @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
        private String etablissement;

        @Enumerated(EnumType.STRING)
        @Column(name = "type", nullable = false, updatable = false, length = 40)
        private TypeDeConsultation type;

        @Column(name = "motif", nullable = false, updatable = false, length = 500)
        private String motif;

        @Column(name = "realisee_a", nullable = false, updatable = false)
        private Instant realiseeA;

        @Column(name = "consignee_a", nullable = false, updatable = false)
        private Instant consigneeA;

        @Column(name = "auteur", nullable = false, updatable = false, length = 128)
        private String auteur;

        @Column(name = "referentiel_code", updatable = false, length = 64)
        private String referentielCode;

        @Column(name = "referentiel_titre", updatable = false, length = 256)
        private String referentielTitre;

        @Column(name = "referentiel_version", updatable = false)
        private Integer referentielVersion;

        @Column(name = "consultation_rectifiee", updatable = false)
        private UUID consultationRectifiee;

        // Signes vitaux : colonnes typées et non paires clé-valeur. Une température sans unité ni
        // voie est ininterprétable ; une colonne nommée l'exige, un sac clé-valeur l'oublie.
        @Column(name = "temperature", precision = 5, scale = 2, updatable = false)
        private BigDecimal temperature;

        @Enumerated(EnumType.STRING)
        @Column(name = "temperature_voie", length = 16, updatable = false)
        private VoieDeTemperature temperatureVoie;

        @Column(name = "tension_systolique", updatable = false)
        private Integer tensionSystolique;

        @Column(name = "tension_diastolique", updatable = false)
        private Integer tensionDiastolique;

        @Column(name = "frequence_cardiaque", updatable = false)
        private Integer frequenceCardiaque;

        @Column(name = "frequence_respiratoire", updatable = false)
        private Integer frequenceRespiratoire;

        @Column(name = "saturation", updatable = false)
        private Integer saturation;

        @Column(name = "glycemie", precision = 6, scale = 2, updatable = false)
        private BigDecimal glycemie;

        @Column(name = "poids", precision = 6, scale = 2, updatable = false)
        private BigDecimal poids;

        @Enumerated(EnumType.STRING)
        @Column(name = "statut", nullable = false, length = 16)
        private StatutConsultation statut;

        @Column(name = "constat", length = 4000)
        private String constat;

        @Enumerated(EnumType.STRING)
        @Column(name = "niveau_urgence", length = 32)
        private NiveauDUrgence niveauDUrgence;

        @Column(name = "suite", length = 1000)
        private String suite;

        @Column(name = "close_a")
        private Instant closeA;

        @Column(name = "rectifiee_par")
        private UUID rectifieePar;

        @ElementCollection(fetch = FetchType.EAGER)
        @CollectionTable(name = "sante_consultation_contexte_probleme",
                joinColumns = @JoinColumn(name = "consultation_id"))
        @OrderColumn(name = "rang")
        @Column(name = "libelle", length = 400)
        private List<String> problemesFiges = new ArrayList<>();

        @ElementCollection(fetch = FetchType.EAGER)
        @CollectionTable(name = "sante_consultation_contexte_medicament",
                joinColumns = @JoinColumn(name = "consultation_id"))
        @OrderColumn(name = "rang")
        @Column(name = "libelle", length = 400)
        private List<String> medicationFigee = new ArrayList<>();

        @ElementCollection(fetch = FetchType.EAGER)
        @CollectionTable(name = "sante_consultation_contexte_allergie",
                joinColumns = @JoinColumn(name = "consultation_id"))
        @OrderColumn(name = "rang")
        @Column(name = "libelle", length = 400)
        private List<String> allergiesFigees = new ArrayList<>();

        public UUID getIdentifiant() { return identifiant; }
        public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
        public UUID getUsagerId() { return usagerId; }
        public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
        public String getEtablissement() { return etablissement; }
        public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
        public TypeDeConsultation getType() { return type; }
        public void setType(TypeDeConsultation type) { this.type = type; }
        public String getMotif() { return motif; }
        public void setMotif(String motif) { this.motif = motif; }
        public Instant getRealiseeA() { return realiseeA; }
        public void setRealiseeA(Instant realiseeA) { this.realiseeA = realiseeA; }
        public Instant getConsigneeA() { return consigneeA; }
        public void setConsigneeA(Instant consigneeA) { this.consigneeA = consigneeA; }
        public String getAuteur() { return auteur; }
        public void setAuteur(String auteur) { this.auteur = auteur; }
        public String getReferentielCode() { return referentielCode; }
        public void setReferentielCode(String referentielCode) { this.referentielCode = referentielCode; }
        public String getReferentielTitre() { return referentielTitre; }
        public void setReferentielTitre(String referentielTitre) { this.referentielTitre = referentielTitre; }
        public Integer getReferentielVersion() { return referentielVersion; }
        public void setReferentielVersion(Integer referentielVersion) { this.referentielVersion = referentielVersion; }
        public UUID getConsultationRectifiee() { return consultationRectifiee; }
        public void setConsultationRectifiee(UUID consultationRectifiee) { this.consultationRectifiee = consultationRectifiee; }
        public BigDecimal getTemperature() { return temperature; }
        public void setTemperature(BigDecimal temperature) { this.temperature = temperature; }
        public VoieDeTemperature getTemperatureVoie() { return temperatureVoie; }
        public void setTemperatureVoie(VoieDeTemperature temperatureVoie) { this.temperatureVoie = temperatureVoie; }
        public Integer getTensionSystolique() { return tensionSystolique; }
        public void setTensionSystolique(Integer tensionSystolique) { this.tensionSystolique = tensionSystolique; }
        public Integer getTensionDiastolique() { return tensionDiastolique; }
        public void setTensionDiastolique(Integer tensionDiastolique) { this.tensionDiastolique = tensionDiastolique; }
        public Integer getFrequenceCardiaque() { return frequenceCardiaque; }
        public void setFrequenceCardiaque(Integer frequenceCardiaque) { this.frequenceCardiaque = frequenceCardiaque; }
        public Integer getFrequenceRespiratoire() { return frequenceRespiratoire; }
        public void setFrequenceRespiratoire(Integer frequenceRespiratoire) { this.frequenceRespiratoire = frequenceRespiratoire; }
        public Integer getSaturation() { return saturation; }
        public void setSaturation(Integer saturation) { this.saturation = saturation; }
        public BigDecimal getGlycemie() { return glycemie; }
        public void setGlycemie(BigDecimal glycemie) { this.glycemie = glycemie; }
        public BigDecimal getPoids() { return poids; }
        public void setPoids(BigDecimal poids) { this.poids = poids; }
        public StatutConsultation getStatut() { return statut; }
        public void setStatut(StatutConsultation statut) { this.statut = statut; }
        public String getConstat() { return constat; }
        public void setConstat(String constat) { this.constat = constat; }
        public NiveauDUrgence getNiveauDUrgence() { return niveauDUrgence; }
        public void setNiveauDUrgence(NiveauDUrgence niveauDUrgence) { this.niveauDUrgence = niveauDUrgence; }
        public String getSuite() { return suite; }
        public void setSuite(String suite) { this.suite = suite; }
        public Instant getCloseA() { return closeA; }
        public void setCloseA(Instant closeA) { this.closeA = closeA; }
        public UUID getRectifieePar() { return rectifieePar; }
        public void setRectifieePar(UUID rectifieePar) { this.rectifieePar = rectifieePar; }
        public List<String> getProblemesFiges() { return problemesFiges; }
        public void setProblemesFiges(List<String> problemesFiges) { this.problemesFiges = problemesFiges; }
        public List<String> getMedicationFigee() { return medicationFigee; }
        public void setMedicationFigee(List<String> medicationFigee) { this.medicationFigee = medicationFigee; }
        public List<String> getAllergiesFigees() { return allergiesFigees; }
        public void setAllergiesFigees(List<String> allergiesFigees) { this.allergiesFigees = allergiesFigees; }
    }

    /**
     * Répertoire des produits — la seule table du dossier de santé sans {@code etablissement}.
     *
     * <p>C'est un référentiel public, identique pour tous les locataires, et il ne contient aucun
     * renseignement de santé : seulement des noms de produits (AD-35).
     */
    @Entity
    @Table(name = "sante_produit")
    public static class ProduitJpa {

        @Id
        @Column(name = "code", length = 32)
        private String code;

        @Column(name = "denomination", nullable = false, length = 240)
        private String denomination;

        @Column(name = "nom_generique", length = 240)
        private String nomGenerique;

        @Column(name = "forme", length = 120)
        private String forme;

        @Column(name = "teneur", length = 120)
        private String teneur;

        @Column(name = "actif", nullable = false)
        private boolean actif;

        @Column(name = "importe_a", nullable = false)
        private Instant importeA;

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getDenomination() { return denomination; }
        public void setDenomination(String denomination) { this.denomination = denomination; }
        public String getNomGenerique() { return nomGenerique; }
        public void setNomGenerique(String nomGenerique) { this.nomGenerique = nomGenerique; }
        public String getForme() { return forme; }
        public void setForme(String forme) { this.forme = forme; }
        public String getTeneur() { return teneur; }
        public void setTeneur(String teneur) { this.teneur = teneur; }
        public boolean isActif() { return actif; }
        public void setActif(boolean actif) { this.actif = actif; }
        public Instant getImporteA() { return importeA; }
        public void setImporteA(Instant importeA) { this.importeA = importeA; }
    }
}
