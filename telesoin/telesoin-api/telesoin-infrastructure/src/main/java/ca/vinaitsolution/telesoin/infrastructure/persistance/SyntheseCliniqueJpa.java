package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Synthèse d'aide à l'interprétation persistée.
 *
 * <p>Les quatre colonnes de revue sont les <strong>seules</strong> à être mises à jour, et une seule
 * fois : le contenu rédigé n'est jamais réécrit. Le domaine l'interdit déjà ; le schéma le rend
 * visible à qui lit la table sans lire le code.
 */
@Entity
@Table(name = "synthese_clinique")
public class SyntheseCliniqueJpa {

    @Id
    private UUID identifiant;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "etablissement", nullable = false, updatable = false, length = 32)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "declencheur", nullable = false, updatable = false, length = 32)
    private SyntheseClinique.Declencheur declencheur;

    @Column(name = "redigee_a", nullable = false, updatable = false)
    private Instant redigeeA;

    @Column(name = "fenetre_debut", nullable = false, updatable = false)
    private Instant fenetreDebut;

    @Column(name = "fenetre_fin", nullable = false, updatable = false)
    private Instant fenetreFin;

    @Column(name = "sources_lues", nullable = false, updatable = false)
    private int sourcesLues;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", nullable = false, updatable = false, length = 32)
    private NiveauDePreoccupation niveau;

    @Column(name = "resume", nullable = false, updatable = false, length = 1200)
    private String resume;

    /** Le même constat, écrit pour la personne suivie. Voir SyntheseClinique. */
    @Column(name = "resume_usager", nullable = false, updatable = false, length = 400)
    private String resumeUsager;

    @Column(name = "signature", nullable = false, updatable = false, length = 256)
    private String signature;

    @Column(name = "revue_auteur", length = 128)
    private String revueAuteur;

    @Enumerated(EnumType.STRING)
    @Column(name = "revue_statut", length = 16)
    private RevueProfessionnelle.Statut revueStatut;

    @Column(name = "revue_commentaire", length = 2000)
    private String revueCommentaire;

    @Column(name = "revue_faite_a")
    private Instant revueFaiteA;

    /*
     * Éléments produits par la rédaction, en ajout seul (FONC-T02) : relus ici, écrits une fois par
     * le dépôt, jamais par cascade — aucune ligne n'est réécrite ni effacée (Liquibase 062).
     */
    @OneToMany(mappedBy = "synthese", fetch = FetchType.EAGER)
    @OrderBy("rang asc")
    private List<ObservationJpa> observations = new ArrayList<>();

    @OneToMany(mappedBy = "synthese", fetch = FetchType.EAGER)
    @OrderBy("rang asc")
    private List<PisteJpa> pistes = new ArrayList<>();

    @OneToMany(mappedBy = "synthese", fetch = FetchType.EAGER)
    @OrderBy("rang asc")
    private List<RecommandationJpa> recommandations = new ArrayList<>();

    public UUID getIdentifiant() { return identifiant; }
    public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
    public UUID getUsagerId() { return usagerId; }
    public void setUsagerId(UUID usagerId) { this.usagerId = usagerId; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public SyntheseClinique.Declencheur getDeclencheur() { return declencheur; }
    public void setDeclencheur(SyntheseClinique.Declencheur declencheur) { this.declencheur = declencheur; }
    public Instant getRedigeeA() { return redigeeA; }
    public void setRedigeeA(Instant redigeeA) { this.redigeeA = redigeeA; }
    public Instant getFenetreDebut() { return fenetreDebut; }
    public void setFenetreDebut(Instant fenetreDebut) { this.fenetreDebut = fenetreDebut; }
    public Instant getFenetreFin() { return fenetreFin; }
    public void setFenetreFin(Instant fenetreFin) { this.fenetreFin = fenetreFin; }
    public int getSourcesLues() { return sourcesLues; }
    public void setSourcesLues(int sourcesLues) { this.sourcesLues = sourcesLues; }
    public NiveauDePreoccupation getNiveau() { return niveau; }
    public void setNiveau(NiveauDePreoccupation niveau) { this.niveau = niveau; }
    public String getResume() { return resume; }
    public void setResume(String resume) { this.resume = resume; }

    public String getResumeUsager() { return resumeUsager; }
    public void setResumeUsager(String resumeUsager) { this.resumeUsager = resumeUsager; }
    public String getSignature() { return signature; }
    public void setSignature(String signature) { this.signature = signature; }
    public String getRevueAuteur() { return revueAuteur; }
    public void setRevueAuteur(String revueAuteur) { this.revueAuteur = revueAuteur; }
    public RevueProfessionnelle.Statut getRevueStatut() { return revueStatut; }
    public void setRevueStatut(RevueProfessionnelle.Statut revueStatut) { this.revueStatut = revueStatut; }
    public String getRevueCommentaire() { return revueCommentaire; }
    public void setRevueCommentaire(String revueCommentaire) { this.revueCommentaire = revueCommentaire; }
    public Instant getRevueFaiteA() { return revueFaiteA; }
    public void setRevueFaiteA(Instant revueFaiteA) { this.revueFaiteA = revueFaiteA; }
    public List<ObservationJpa> getObservations() { return observations; }
    public void setObservations(List<ObservationJpa> observations) { this.observations = observations; }
    public List<PisteJpa> getPistes() { return pistes; }
    public void setPistes(List<PisteJpa> pistes) { this.pistes = pistes; }
    public List<RecommandationJpa> getRecommandations() { return recommandations; }
    public void setRecommandations(List<RecommandationJpa> recommandations) { this.recommandations = recommandations; }

    @Entity
    @Immutable
    @Table(name = "synthese_observation")
    public static class ObservationJpa {

        @Id
        private UUID identifiant;

        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "synthese_id", nullable = false, updatable = false)
        private SyntheseCliniqueJpa synthese;

        @Column(name = "rang", nullable = false, updatable = false)
        private int rang;

        @Column(name = "sujet", nullable = false, updatable = false, length = 160)
        private String sujet;

        @Column(name = "constat", nullable = false, updatable = false, length = 512)
        private String constat;

        @Column(name = "appui", nullable = false, updatable = false, length = 1024)
        private String appui;

        public UUID getIdentifiant() { return identifiant; }
        public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
        public SyntheseCliniqueJpa getSynthese() { return synthese; }
        public void setSynthese(SyntheseCliniqueJpa synthese) { this.synthese = synthese; }
        public int getRang() { return rang; }
        public void setRang(int rang) { this.rang = rang; }
        public String getSujet() { return sujet; }
        public void setSujet(String sujet) { this.sujet = sujet; }
        public String getConstat() { return constat; }
        public void setConstat(String constat) { this.constat = constat; }
        public String getAppui() { return appui; }
        public void setAppui(String appui) { this.appui = appui; }
    }

    @Entity
    @Immutable
    @Table(name = "synthese_piste")
    public static class PisteJpa {

        @Id
        private UUID identifiant;

        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "synthese_id", nullable = false, updatable = false)
        private SyntheseCliniqueJpa synthese;

        @Column(name = "rang", nullable = false, updatable = false)
        private int rang;

        @Column(name = "intitule", nullable = false, updatable = false, length = 200)
        private String intitule;

        @Column(name = "raisonnement", nullable = false, updatable = false, length = 1024)
        private String raisonnement;

        @Enumerated(EnumType.STRING)
        @Column(name = "certitude", nullable = false, updatable = false, length = 16)
        private PisteClinique.Certitude certitude;

        @ElementCollection(fetch = FetchType.EAGER)
        @CollectionTable(name = "synthese_piste_element",
                joinColumns = @JoinColumn(name = "piste_id"))
        @OrderColumn(name = "rang")
        @Column(name = "element", length = 256)
        private List<String> elementsAVerifier = new ArrayList<>();

        public UUID getIdentifiant() { return identifiant; }
        public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
        public SyntheseCliniqueJpa getSynthese() { return synthese; }
        public void setSynthese(SyntheseCliniqueJpa synthese) { this.synthese = synthese; }
        public int getRang() { return rang; }
        public void setRang(int rang) { this.rang = rang; }
        public String getIntitule() { return intitule; }
        public void setIntitule(String intitule) { this.intitule = intitule; }
        public String getRaisonnement() { return raisonnement; }
        public void setRaisonnement(String raisonnement) { this.raisonnement = raisonnement; }
        public PisteClinique.Certitude getCertitude() { return certitude; }
        public void setCertitude(PisteClinique.Certitude certitude) { this.certitude = certitude; }
        public List<String> getElementsAVerifier() { return elementsAVerifier; }
        public void setElementsAVerifier(List<String> elementsAVerifier) { this.elementsAVerifier = elementsAVerifier; }
    }

    @Entity
    @Immutable
    @Table(name = "synthese_recommandation")
    public static class RecommandationJpa {

        @Id
        private UUID identifiant;

        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "synthese_id", nullable = false, updatable = false)
        private SyntheseCliniqueJpa synthese;

        @Column(name = "rang", nullable = false, updatable = false)
        private int rang;

        @Column(name = "libelle", nullable = false, updatable = false, length = 256)
        private String libelle;

        @Column(name = "delai_heures", nullable = false, updatable = false)
        private int delaiHeures;

        @Column(name = "justification", nullable = false, updatable = false, length = 512)
        private String justification;

        public UUID getIdentifiant() { return identifiant; }
        public void setIdentifiant(UUID identifiant) { this.identifiant = identifiant; }
        public SyntheseCliniqueJpa getSynthese() { return synthese; }
        public void setSynthese(SyntheseCliniqueJpa synthese) { this.synthese = synthese; }
        public int getRang() { return rang; }
        public void setRang(int rang) { this.rang = rang; }
        public String getLibelle() { return libelle; }
        public void setLibelle(String libelle) { this.libelle = libelle; }
        public int getDelaiHeures() { return delaiHeures; }
        public void setDelaiHeures(int delaiHeures) { this.delaiHeures = delaiHeures; }
        public String getJustification() { return justification; }
        public void setJustification(String justification) { this.justification = justification; }
    }
}
