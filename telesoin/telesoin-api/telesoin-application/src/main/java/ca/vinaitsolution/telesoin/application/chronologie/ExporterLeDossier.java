package ca.vinaitsolution.telesoin.application.chronologie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.ZonedDateTime;
import java.util.Optional;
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
 * <p><strong>Synchrone, en mémoire</strong>. Un dossier se borne aux plafonds de lecture de ses sources : il
 * tient en mémoire, et l'archive est entièrement produite avant d'être envoyée — un refus ou une panne reste
 * alors une réponse d'erreur lisible, non une archive tronquée. Aucune copie n'est conservée sur le serveur.
 */
public class ExporterLeDossier {

    static final String EXPORTER = "usager.dossier.exporter";

    private final ConsulterLeDossierChronologique.Sources sources;
    private final ConsulterLeDossierChronologique.Acces acces;
    private final ProducteurDuPaquetDuDossier producteur;

    public ExporterLeDossier(ConsulterLeDossierChronologique.Sources sources,
                             ConsulterLeDossierChronologique.Acces acces, ProducteurDuPaquetDuDossier producteur) {
        this.sources = sources;
        this.acces = acces;
        this.producteur = producteur;
    }

    @Journalise(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER)
    public PaquetDuDossier exporter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(EXPORTER, Role.ROLE_TS_PILOTAGE);
        Usager lu = acces.usagers().parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("Usager introuvable."));
        acces.portee().exiger(contexte, EXPORTER, usager);
        Lecture lecture = new Lecture(contexte, usager, acces.modulesOfferts().apply(contexte),
                DossierExporte.assembler(entete(contexte, lu)));
        sources.chronologie().forEach(lecture::chronologie);
        sources.historique().forEach(lecture::historique);
        return producteur.produire(lecture.assemblage().dossier());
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
                    () -> assemblage.chronologieLue(source.rubriques(), source.elements(contexte, usager)));
        }

        void historique(SourceDeLHistorique source) {
            exclusion(source.module(), () -> source.estLisible(contexte, usager)).ifPresentOrElse(
                    raison -> assemblage.exclure(source.rubriques(), raison),
                    () -> assemblage.historiqueLu(source.rubriques(), source.modifications(contexte, usager)));
        }

        private Optional<RaisonDExclusion> exclusion(CleDeModule module, BooleanSupplier lisible) {
            if (!offerts.test(module)) {
                return Optional.of(RaisonDExclusion.MODULE_INACTIF);
            }
            return lisible.getAsBoolean() ? Optional.empty() : Optional.of(RaisonDExclusion.DROIT_MANQUANT);
        }
    }
}
