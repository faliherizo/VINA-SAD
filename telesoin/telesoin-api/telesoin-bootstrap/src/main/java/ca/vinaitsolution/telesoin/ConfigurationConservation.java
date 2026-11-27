package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.application.conservation.ArchivageDesDossiers;
import ca.vinaitsolution.telesoin.application.conservation.CategoriesDeConservation;
import ca.vinaitsolution.telesoin.application.conservation.ConsulterLesArchives;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation;
import ca.vinaitsolution.telesoin.application.conservation.GardeDesDossiersArchives;
import ca.vinaitsolution.telesoin.application.conservation.GererLesGelsDeConservation;
import ca.vinaitsolution.telesoin.application.conservation.PortesDeLaConservation;
import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.EntrepotDesArchives;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ReglesDArchivage;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffreurDArchive;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.infrastructure.conservation.EntrepotDesArchivesParLesDocuments;
import ca.vinaitsolution.telesoin.infrastructure.conservation.NomsDesUsagersParLeRegistre;
import ca.vinaitsolution.telesoin.infrastructure.conservation.ProducteurDuPaquetDArchiveParLExport;
import java.time.Clock;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Conservation, gel et épuration (critère 16.19 du Devis, ADR-0036).
 *
 * <p>Comme pour la destruction, les ports sont réunis dans un enregistrement construit ici, non en
 * bean : la garde des modules s'applique à la couche application, et un enregistrement ne se prête pas
 * au mandataire qu'elle exigerait. Les catégories se lisent dans le référentiel de l'établissement,
 * semé à la première lecture.
 *
 * <p>L'archivage (ADR-0092) scelle le paquet d'un dossier par l'export du dossier, le chiffre pour la clé du
 * destinataire comme l'export de l'établissement, et le range à l'entrepôt des pièces jointes.
 */
@Configuration
public class ConfigurationConservation {

    static final String MODULE = "conservation";

    private final PortesDeLaConservation portes;

    public ConfigurationConservation(DepotCalendrierDeConservation calendrier, DepotGelsDeConservation gels,
                                     DepotEpurations epurations, FaitsDeConservation faits,
                                     ConsulterLesReferentiels referentiels, Clock horloge,
                                     CalendrierDesEtablissements calendrierDesEtablissements,
                                     DepotArchives archives, ParametresDEtablissement parametres) {
        CategoriesDeConservation categories = etablissement -> referentiels
                .referentiel(etablissement, CategorieDeConservation.REFERENTIEL).valeurs().stream()
                .map(CategorieDeConservation::depuis).toList();
        this.portes = new PortesDeLaConservation(calendrier, gels, epurations, faits, categories,
                new Horodatage(horloge, UUID::randomUUID, calendrierDesEtablissements), archives,
                etablissement -> reglesDArchivage(parametres, etablissement));
    }

    /** ADR-0138 : la durée et le lieu de l'archive, paramètres du module « conservation » de l'établissement. */
    static ReglesDArchivage reglesDArchivage(ParametresDEtablissement parametres,
                                             IdentifiantEtablissement etablissement) {
        ConfigurationDeModule configuration = parametres.enVigueur(etablissement, MODULE);
        return ReglesDArchivage.depuis(configuration::valeur);
    }

    @Bean
    public GererLeCalendrierDeConservation gererLeCalendrierDeConservation() {
        return new GererLeCalendrierDeConservation(portes);
    }

    @Bean
    public GererLesGelsDeConservation gererLesGelsDeConservation() {
        return new GererLesGelsDeConservation(portes);
    }

    /**
     * ADR-0092 : le paquet d'archive d'un dossier est l'export du dossier, au format que fixe
     * {@code telesoin.conservation.archivage.format} (ARCHIVE, le ZIP lisible, par défaut; FHIR_R4) — le format
     * attendu par l'organisme pour le versement n'étant pas confirmé (Q-16.19), il reste une donnée de configuration.
     * Il est rangé à l'entrepôt des pièces jointes, chiffré au repos.
     */
    @Bean
    public ArchivageDesDossiers archivageDesDossiers(ExporterLeDossier export, DepotClesDuDestinataire cles,
                                                     ChiffreurDArchive chiffreur, EntrepotDesArchives entrepot,
                                                     @Value("${telesoin.conservation.archivage.format:ARCHIVE}")
                                                     FormatDuPaquetDArchive format) {
        return new ArchivageDesDossiers(new ProducteurDuPaquetDArchiveParLExport(export, format),
                new ArchivageDesDossiers.Scellement(cles, chiffreur),
                new ArchivageDesDossiers.Rangement(entrepot, portes.archives(), portes.archivage()),
                portes.horodatage());
    }

    @Bean
    public EntrepotDesArchives entrepotDesArchives(EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement) {
        return new EntrepotDesArchivesParLesDocuments(entrepot, chiffrement);
    }

    @Bean
    public EpurerSelonLeCalendrier epurerSelonLeCalendrier(DetruireLesDonnees destruction, EpurateurDuJournal epurateur,
                                                           ArchivageDesDossiers archivage,
                                                           DepotEtablissements etablissements) {
        return new EpurerSelonLeCalendrier(portes,
                new EpurerSelonLeCalendrier.Executants(destruction, epurateur, archivage), etablissements);
    }

    @Bean
    public ConsulterLesArchives consulterLesArchives(DepotUsagers usagers, EntrepotDesArchives entrepot) {
        return new ConsulterLesArchives(portes.archives(), new NomsDesUsagersParLeRegistre(usagers), entrepot);
    }

    /** ADR-0092 : la lecture seule des dossiers archivés, que l'aspect de l'infrastructure applique. */
    @Bean
    public GardeDesDossiersArchives gardeDesDossiersArchives() {
        return new GardeDesDossiersArchives(portes.archives());
    }
}
