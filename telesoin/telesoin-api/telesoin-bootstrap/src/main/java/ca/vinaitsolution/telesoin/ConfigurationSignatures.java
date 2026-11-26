package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.plan.VersionsDePlanSignables;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.signature.ConfigurerLesSignatures;
import ca.vinaitsolution.telesoin.application.signature.FichesDeFormulaireSignables;
import ca.vinaitsolution.telesoin.application.signature.NotesDInterventionSignables;
import ca.vinaitsolution.telesoin.application.signature.FileDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.PortesDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.QualitesDesIntervenants;
import ca.vinaitsolution.telesoin.application.signature.ScellementDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.SignerLesDocuments;
import ca.vinaitsolution.telesoin.application.signature.SourcesDeDocuments;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Signature, cosignature et approbation des documents cliniques (lot A4 : critère 4.8 du Devis, ADR-0041).
 *
 * <p>Le registre des types signables se déclare ici : une version de plan d'intervention et une fiche de
 * formulaire clinique. Un type de plus s'ajoute en ajoutant sa source à cette liste, sans toucher aux cas
 * d'utilisation. Comme pour les plans, les ports sont réunis dans un enregistrement construit ici, non en
 * bean.
 */
@Configuration
public class ConfigurationSignatures {

    private final PortesDesSignatures portes;

    public ConfigurationSignatures(DepotDossiersDeSignature dossiers, DepotReglesDeSignature regles,
                                   DepotPlansDIntervention plans, DepotQuestionnaires questionnaires,
                                   DepotInterventions interventions,
                                   ChargementDesRoles roles, DepotAttributionsDeRoles attributions,
                                   DepotProfils profils, ConsulterLesReferentiels referentiels, DepotUsagers usagers,
                                   PorteeDuDossier portee, CalendrierDesEtablissements calendrier, Clock horloge) {
        this.portes = new PortesDesSignatures(dossiers, regles,
                new SourcesDeDocuments(List.of(new VersionsDePlanSignables(plans),
                        new FichesDeFormulaireSignables(questionnaires),
                        // Critères 4.6 et 4.8 : la note d'intervention et chacun de ses addenda se signent.
                        NotesDInterventionSignables.notes(interventions),
                        NotesDInterventionSignables.addenda(interventions))),
                new QualitesDesIntervenants(roles, attributions, profils, referentiels), usagers, portee,
                new Horodatage(horloge, UUID::randomUUID, calendrier));
    }

    /** Chaque acte accordé est scellé par le fournisseur de l'établissement (ADR-0093). */
    @Bean
    public SignerLesDocuments signerLesDocuments(ScellementDesSignatures scellement) {
        return new SignerLesDocuments(portes, scellement);
    }

    /** La signature personnelle chez le fournisseur, quand l'établissement l'exige (ADR-0126). */
    @Bean
    public ca.vinaitsolution.telesoin.application.signature.SignerEnPersonne signerEnPersonne(
            SignerLesDocuments signer, ca.vinaitsolution.telesoin.application.signature.SignaturesPersonnelles personnelles,
            ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles depot,
            ScellementDesSignatures scellement) {
        return new ca.vinaitsolution.telesoin.application.signature.SignerEnPersonne(signer, personnelles, depot,
                scellement, portes);
    }

    @Bean
    public FileDesSignatures fileDesSignatures() {
        return new FileDesSignatures(portes);
    }

    @Bean
    public ConfigurerLesSignatures configurerLesSignatures() {
        return new ConfigurerLesSignatures(portes);
    }
}
