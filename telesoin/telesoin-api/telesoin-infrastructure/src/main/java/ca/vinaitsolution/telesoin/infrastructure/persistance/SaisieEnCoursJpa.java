package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.StatutDeSaisie;
import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Une saisie progressive de formulaire (critère 4.5, Liquibase 079). Les réponses et leurs provenances sont des
 * documents JSON écrits par ce code. Ce qui l'identifie ne se réécrit jamais; le reste se réécrit tant qu'elle est en
 * cours, et la base la fige une fois close.
 */
@Entity
@Table(name = "formulaire_saisie")
public class SaisieEnCoursJpa extends EntiteAIdentifiantAttribue<UUID> {

    private static final TypeReference<Map<String, String>> REPONSES = new TypeReference<>() {
    };
    private static final TypeReference<Map<String, OrigineLue>> ORIGINES = new TypeReference<>() {
    };

    /** Provenance telle que conservée : l'instant s'écrit en texte ISO 8601. */
    record OrigineLue(String source, String libelle, String valeurLue, String dateDeLaDonnee) {
    }

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "code_formulaire", length = 64, nullable = false, updatable = false)
    private String codeFormulaire;

    @Column(name = "numero_version", nullable = false, updatable = false)
    private int numeroVersion;

    @Column(name = "auteur", length = 128, nullable = false, updatable = false)
    private String auteur;

    @Column(name = "contexte_intervention", length = 64, updatable = false)
    private String contexteIntervention;

    @Column(name = "ouverte_a", nullable = false, updatable = false)
    private Instant ouverteA;

    @Column(name = "modifiee_a", nullable = false)
    private Instant modifieeA;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 16, nullable = false)
    private StatutDeSaisie statut;

    @Column(name = "reponses", nullable = false)
    private String reponses;

    @Column(name = "origines", nullable = false)
    private String origines;

    @Column(name = "fiche_id")
    private UUID ficheId;

    @Column(name = "close_a")
    private Instant closeA;

    protected SaisieEnCoursJpa() {
    }

    static SaisieEnCoursJpa de(SaisieEnCours saisie) {
        SaisieEnCoursJpa ligne = new SaisieEnCoursJpa();
        ligne.identifiant = saisie.identifiant();
        ligne.etablissement = saisie.etablissement().code();
        ligne.usagerId = saisie.usager().valeur();
        ligne.codeFormulaire = saisie.codeFormulaire();
        ligne.numeroVersion = saisie.numeroVersion();
        ligne.auteur = saisie.auteur();
        ligne.contexteIntervention = saisie.contexte().orElse(null);
        ligne.ouverteA = saisie.ouverteA();
        ligne.actualiser(saisie);
        return ligne;
    }

    /** Reporte ce qui change d'une saisie : son contenu et, si elle se clôt, sa clôture. */
    void actualiser(SaisieEnCours saisie) {
        Map<String, OrigineLue> lues = new LinkedHashMap<>();
        saisie.origines().forEach((code, origine) -> lues.put(code, new OrigineLue(origine.source(),
                origine.libelle(), origine.valeurLue(), origine.dateDeLaDonnee().toString())));
        modifieeA = saisie.modifieeA();
        statut = saisie.statut();
        reponses = DocumentsJson.ecrire(saisie.reponses());
        origines = DocumentsJson.ecrire(lues);
        ficheId = saisie.fiche().orElse(null);
        closeA = saisie.closeA().orElse(null);
    }

    SaisieEnCours versDomaine() {
        Map<String, OrigineDuPreremplissage> provenances = new LinkedHashMap<>();
        DocumentsJson.lire(origines, ORIGINES).forEach((code, origine) -> provenances.put(code,
                new OrigineDuPreremplissage(origine.source(), origine.libelle(), origine.valeurLue(),
                        Instant.parse(origine.dateDeLaDonnee()))));
        return SaisieEnCours.reconstituer(new SaisieEnCours.Etat(identifiant,
                new IdentifiantEtablissement(etablissement), new IdentifiantUsager(usagerId), codeFormulaire,
                numeroVersion, auteur, contexteIntervention, ouverteA, modifieeA,
                DocumentsJson.lire(reponses, REPONSES), provenances, statut, ficheId, closeA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
