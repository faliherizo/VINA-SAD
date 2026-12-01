package ca.vinaitsolution.telesoin.application.chronologie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDesPiecesJointes;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.conservation.ArchivageApprouve;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.ZonedDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Export complet du dossier d'un usager (critère 3.8 du Devis, ADR-0054) : une archive qui réunit chaque
 * rubrique que la personne a le droit de lire, et dit chacune de celles qu'elle ne contient pas.
 *
 * <p><strong>Les sources de la chronologie, non les tables</strong>. Chaque rubrique est lue par la source
 * que son module fournit déjà à la chronologie et à l'historique (ADR-0042), sous sa propre permission et sa
 * propre portée d'équipe : l'export ne lit aucune table d'un autre module et ne peut montrer plus que les
 * vues séparées. Une rubrique dont le module n'est pas offert, ou que la personne ne peut pas lire, est
 * exclue et nommée avec sa raison au manifeste — jamais tue.
 *
 * <p><strong>Accès</strong>. Une permission propre, {@value #EXPORTER}, refusée par défaut; l'usager dans
 * l'établissement de la personne (sinon « introuvable »); la portée d'équipe de cette permission. Une trace au
 * journal par export, l'usager nommé, réussi ou refusé (ADR-0031).
 *
 * <p><strong>Complet, en mémoire bornée</strong> (ADR-0113, ADR-0130). Un dossier est lu entier, sans les plafonds
 * de la chronologie, chaque source page après page; ses <strong>pièces jointes</strong> y entrent selon leurs propres
 * droits ({@link SourceDesPiecesJointes}), leur contenu lu une pièce à la fois par le producteur. L'archive est
 * entièrement produite — dans un fichier temporaire chiffré par le producteur — avant d'être envoyée : un refus ou
 * une panne reste une réponse d'erreur lisible, non une archive tronquée; le fichier est effacé une fois remis.
 *
 * <p><strong>Format</strong> (ADR-0088). La personne choisit l'archive ZIP ou le Bundle FHIR R4; chaque format est
 * produit par la réalisation du port {@link ProducteurDuPaquetDuDossier} qui le déclare. Le contenu ne dépend
 * pas du format : les mêmes rubriques, sous les mêmes droits. L'entrée au journal est précisée du format.
 *
 * <p><strong>Archivage</strong> (ADR-0092). Le paquet d'archive d'un dossier échu se produit par le même chemin,
 * sans personne connectée mais sur l'approbation de l'épuration : {@link #archiver} exige un
 * {@link ArchivageApprouve} qui désigne ce dossier, et lit chaque rubrique avec un contexte d'archivage qui tient
 * tous les rôles de l'établissement — le paquet emporte le dossier entier, non ce qu'une personne en voit.
 */
public class ExporterLeDossier {

    static final String EXPORTER = "usager.dossier.exporter";

    private final ConsulterLeDossierChronologique.Sources sources;
    private final ConsulterLeDossierChronologique.Acces acces;
    private final List<SourceDesPiecesJointes> pieces;
    private final Map<FormatDuDossierExporte, ProducteurDuPaquetDuDossier> producteurs;

    /**
     * @param pieces      les sources des pièces jointes; aucune : les pièces sont dites non tenues
     * @param producteurs un producteur et un seul par format : un format sans producteur serait offert à
     *                    l'écran et refusé au serveur, deux rendraient le choix arbitraire
     */
    public ExporterLeDossier(ConsulterLeDossierChronologique.Sources sources,
                             ConsulterLeDossierChronologique.Acces acces, List<SourceDesPiecesJointes> pieces,
                             List<ProducteurDuPaquetDuDossier> producteurs) {
        this.sources = sources;
        this.acces = acces;
        this.pieces = List.copyOf(pieces);
        this.producteurs = parFormat(producteurs);
    }

    private static Map<FormatDuDossierExporte, ProducteurDuPaquetDuDossier> parFormat(
            List<ProducteurDuPaquetDuDossier> producteurs) {
        Map<FormatDuDossierExporte, ProducteurDuPaquetDuDossier> parFormat =
                new EnumMap<>(FormatDuDossierExporte.class);
        producteurs.forEach(producteur -> parFormat.merge(producteur.format(), producteur, (premier, second) -> {
            throw new IllegalArgumentException("Deux producteurs pour le format " + premier.format() + ".");
        }));
        if (parFormat.size() != FormatDuDossierExporte.values().length) {
            throw new IllegalArgumentException("Chaque format d'export du dossier a son producteur.");
        }
        return parFormat;
    }

    @Journalise(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER)
    public DossierProduit exporter(ContexteAutorisation contexte, IdentifiantUsager usager,
                                   FormatDuDossierExporte format) {
        contexte.exigerPermission(EXPORTER, Role.ROLE_TS_PILOTAGE);
        if (format == null) {
            throw new RegleMetierViolee("refus.application.chronologie.format-export-choisir-archive-fhir-r4",
                    "Le format de l'export est à choisir : archive ou FHIR R4.");
        }
        Usager lu = acces.usagers().parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.chronologie.usager-introuvable",
                        "Usager introuvable."));
        acces.portee().exiger(contexte, EXPORTER, usager);
        DossierExporte dossier = assembler(contexte, usager, lu, true);
        return new DossierProduit(format, producteurs.get(format).produire(dossier),
                dossier.piecesJointes().map(joint -> joint.livrees().size()).orElse(0));
    }

    /**
     * Le paquet d'archive du dossier entier, pour l'épuration approuvée qui le désigne (ADR-0092). Ni permission
     * ni portée d'équipe : l'approbation par une autre personne en tient lieu; rien n'est journalisé ici, la
     * décision d'épuration l'étant, et l'archivage étant inscrit au rapport d'exécution.
     *
     * @param mention la durée et le lieu de conservation de l'archive (ADR-0138), que le manifeste inscrit
     * @throws AccesRefuse si l'approbation ne désigne pas ce dossier pour l'archivage
     */
    public PaquetDuDossier archiver(ArchivageApprouve approbation, IdentifiantUsager usager,
                                    FormatDuDossierExporte format, MentionDArchivage mention) {
        if (!approbation.archive(usager.valeur())) {
            throw new AccesRefuse("refus.application.chronologie.epuration-approuvee-designe-dossier-archivage",
                    "L'épuration approuvée ne désigne pas ce dossier pour l'archivage.");
        }
        ContexteAutorisation archivage = new ContexteAutorisation("archivage:" + approbation.approuveePar(),
                approbation.etablissement(), Set.of(), EnumSet.allOf(Role.class));
        Usager lu = acces.usagers().parIdentifiant(archivage, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.chronologie.usager-introuvable",
                        "Usager introuvable."));
        DossierExporte.Assemblage assemblage = assemblage(archivage, usager, lu, true);
        return producteurs.get(format).produire(assemblage.archivage(mention).dossier());
    }

    /**
     * Le dossier entier de cet usager en Bundle FHIR R4, pour le paquet de l'établissement (critère 22.2, ADR-0113) :
     * l'export de l'établissement, déjà autorisé et journalisé, en tient lieu — comme l'approbation pour l'archivage.
     * Chaque dossier ainsi emporté laisse sa trace au journal, sous l'auteur de l'export. Les pièces jointes y sont
     * désignées, non copiées : le paquet porte déjà chacune une fois (ADR-0130).
     *
     * @param export le contexte de {@link #contexteDExport}
     */
    @Journalise(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER)
    public java.util.Optional<byte[]> bundlePourLePaquet(ContexteAutorisation export, IdentifiantUsager usager) {
        return acces.usagers().parIdentifiant(export, usager).map(lu -> {
            PaquetDuDossier paquet = producteurs.get(FormatDuDossierExporte.FHIR_R4)
                    .produire(assembler(export, usager, lu, false));
            try {
                return paquet.octets();
            } finally {
                paquet.liberer();
            }
        });
    }

    /** Le contexte de l'export de l'établissement : son auteur, tous les rôles, comme l'archivage. */
    public static ContexteAutorisation contexteDExport(IdentifiantEtablissement etablissement, String auteur) {
        return new ContexteAutorisation("export:" + auteur, etablissement, Set.of(), EnumSet.allOf(Role.class));
    }

    /** @param contenusJoints faux : les contenus des pièces sont portés par un autre fichier du paquet */
    private DossierExporte assembler(ContexteAutorisation contexte, IdentifiantUsager usager, Usager lu,
                                     boolean contenusJoints) {
        return assemblage(contexte, usager, lu, contenusJoints).dossier();
    }

    private DossierExporte.Assemblage assemblage(ContexteAutorisation contexte, IdentifiantUsager usager, Usager lu,
                                                 boolean contenusJoints) {
        Lecture lecture = new Lecture(contexte, usager, acces.modulesOfferts().apply(contexte),
                DossierExporte.assembler(entete(contexte, lu)));
        sources.chronologie().forEach(lecture::chronologie);
        sources.historique().forEach(lecture::historique);
        pieces.forEach(lecture::pieces);
        if (!contenusJoints) {
            lecture.assemblage().contenusDesPiecesAilleurs();
        }
        return lecture.assemblage();
    }

    private DossierExporte.EnTete entete(ContexteAutorisation contexte, Usager usager) {
        return new DossierExporte.EnTete(new DossierExporte.UsagerExporte(usager.identifiant(), usager.nom(),
                usager.prenom(), usager.dateDeNaissance()), contexte.etablissement(), contexte.identifiantUtilisateur(),
                ZonedDateTime.now(acces.calendrier().horlogeDe(contexte.etablissement())));
    }

    /**
     * Une source à la fois : son module n'est pas offert, ou la personne ne peut pas la lire — ses rubriques
     * sont exclues avec la raison —, sinon ce qu'elle rend entre au dossier.
     */
    private record Lecture(ContexteAutorisation contexte, IdentifiantUsager usager, Predicate<CleDeModule> offerts,
                           DossierExporte.Assemblage assemblage) {

        void chronologie(SourceDeLaChronologie source) {
            exclusion(source.module(), () -> source.estLisible(contexte, usager)).ifPresentOrElse(
                    raison -> assemblage.exclure(source.rubriques(), raison),
                    () -> assemblage.chronologieLue(source.rubriques(), source.tousLesElements(contexte, usager)));
        }

        void historique(SourceDeLHistorique source) {
            exclusion(source.module(), () -> source.estLisible(contexte, usager)).ifPresentOrElse(
                    raison -> assemblage.exclure(source.rubriques(), raison),
                    () -> assemblage.historiqueLu(source.rubriques(), source.modifications(contexte, usager)));
        }

        void pieces(SourceDesPiecesJointes source) {
            exclusion(source.module(), () -> source.estLisible(contexte, usager)).ifPresentOrElse(
                    assemblage::piecesExclues,
                    () -> assemblage.piecesLues(source.pieces(contexte, usager),
                            piece -> source.contenu(contexte, usager, piece)));
        }

        private Optional<RaisonDExclusion> exclusion(CleDeModule module, BooleanSupplier lisible) {
            if (!offerts.test(module)) {
                return Optional.of(RaisonDExclusion.MODULE_INACTIF);
            }
            return lisible.getAsBoolean() ? Optional.empty() : Optional.of(RaisonDExclusion.DROIT_MANQUANT);
        }
    }
}
