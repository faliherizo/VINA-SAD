package ca.vinaitsolution.telesoin.application.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte.ARCHIVE;
import static ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte.FHIR_R4;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.conservation.ArchivageApprouve;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 3.8 du Devis (ADR-0054) — l'export complet d'un dossier réunit, par les sources de la chronologie,
 * chaque rubrique que la personne peut lire, et nomme celles qu'il exclut avec leur raison.
 */
@DisplayName("Export complet du dossier d'un usager (critère 3.8)")
class ExporterLeDossierTest {

    private static final String EMPREINTE = "cd".repeat(32);

    private final DossierChronologiqueDEssai essai = new DossierChronologiqueDEssai();
    private DossierExporte produit;
    private final ExporterLeDossier export = essai.exporter(dossier -> {
        produit = dossier;
        return new PaquetDuDossier("dossier.zip", new byte[] {1}, EMPREINTE);
    });

    private static ContexteAutorisation avec(String qui, String... permissions) {
        return new ContexteAutorisation(qui, ICI, Set.of(), Set.of(), Set.of(permissions));
    }

    private static List<RubriqueDuDossier> incluses(DossierExporte dossier) {
        return dossier.incluses().stream().map(DossierExporte.RubriqueExportee::rubrique).toList();
    }

    private static RaisonDExclusion raison(DossierExporte dossier, RubriqueDuDossier rubrique) {
        return dossier.exclues().stream().filter(exclue -> exclue.code().equals(rubrique.name())).findFirst()
                .map(RubriqueExclue::raison).orElse(null);
    }

    @Test
    @DisplayName("le pilotage exporte chaque rubrique qu'il peut lire, et l'archive est celle du producteur")
    void pilotage() {
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(3)));
        essai.plan(LocalDate.of(2026, 11, 1), "Chute récente");
        essai.probleme("Plaie de pression au talon", MAINTENANT.minus(Duration.ofDays(15)));
        essai.ficheModifiee(MAINTENANT.minus(Duration.ofDays(9)));

        DossierProduit produitParLExport = export.exporter(essai.pilote, essai.rita, ARCHIVE);

        assertThat(produitParLExport.paquet().empreinte()).isEqualTo(EMPREINTE);
        assertThat(produitParLExport.format()).isEqualTo(ARCHIVE);
        assertThat(produit.entete().usager().identifiant()).isEqualTo(essai.rita);
        assertThat(produit.entete().usager().nom()).isEqualTo(essai.banc.rita.nom());
        assertThat(produit.entete().auteur()).isEqualTo("pilote.essai");
        assertThat(produit.entete().etablissement()).isEqualTo(ICI);
        assertThat(produit.entete().produitLe().toInstant()).isEqualTo(MAINTENANT);
        assertThat(produit.entete().produitLe().getZone()).isEqualTo(DossierChronologiqueDEssai.TORONTO);
        assertThat(incluses(produit)).contains(RubriqueDuDossier.NOTE_D_INTERVENTION,
                RubriqueDuDossier.PLAN_D_INTERVENTION, RubriqueDuDossier.PROBLEME_DE_SANTE,
                RubriqueDuDossier.FICHE_USAGER, RubriqueDuDossier.INTERVENTION_PLANIFIEE);
        DossierExporte.RubriqueExportee plans = produit.incluses().stream()
                .filter(incluse -> incluse.rubrique() == RubriqueDuDossier.PLAN_D_INTERVENTION).findFirst().orElseThrow();
        assertThat(plans.elements()).hasSize(2);
        assertThat(plans.modifications()).hasSize(2);
        // Le pilotage ne remplit pas de formulaires : la rubrique est exclue, et dite.
        assertThat(raison(produit, RubriqueDuDossier.FICHE_DE_FORMULAIRE)).isEqualTo(RaisonDExclusion.DROIT_MANQUANT);
        assertThat(produit.exclues()).contains(RubriqueExclue.PIECES_JOINTES);
    }

    @Test
    @DisplayName("une rubrique illisible est exclue pour droit manquant, sans refuser le reste")
    void droitManquant() {
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(3)));
        essai.plan(LocalDate.of(2026, 11, 1), null);

        export.exporter(avec("archiviste", ExporterLeDossier.EXPORTER, "dossier-sante.dossier.consulter"),
                essai.rita, ARCHIVE);

        assertThat(incluses(produit)).contains(RubriqueDuDossier.NOTE_D_INTERVENTION)
                .doesNotContain(RubriqueDuDossier.PLAN_D_INTERVENTION);
        assertThat(produit.incluses().getFirst().elements()).hasSize(1);
        assertThat(raison(produit, RubriqueDuDossier.PLAN_D_INTERVENTION)).isEqualTo(RaisonDExclusion.DROIT_MANQUANT);
        assertThat(raison(produit, RubriqueDuDossier.FICHE_USAGER)).isEqualTo(RaisonDExclusion.DROIT_MANQUANT);
    }

    @Test
    @DisplayName("un module inactif est exclu comme tel, chronologie et historique compris")
    void moduleInactif() {
        essai.demande(DossierChronologiqueDEssai.NORD, "Aide au bain");
        essai.modulesInactifs.add(new CleDeModule("demandes"));
        essai.modulesInactifs.add(new CleDeModule("usager"));

        export.exporter(essai.pilote, essai.rita, ARCHIVE);

        assertThat(incluses(produit)).doesNotContain(RubriqueDuDossier.DEMANDE_DE_SERVICES,
                RubriqueDuDossier.FICHE_USAGER);
        assertThat(raison(produit, RubriqueDuDossier.DEMANDE_DE_SERVICES)).isEqualTo(RaisonDExclusion.MODULE_INACTIF);
        assertThat(raison(produit, RubriqueDuDossier.FICHE_USAGER)).isEqualTo(RaisonDExclusion.MODULE_INACTIF);
    }

    @Test
    @DisplayName("refus par défaut : sans la permission d'exporter, rien n'est lu ni produit")
    void refusParDefaut() {
        ContexteAutorisation lectrice = avec("inf.essai", "usager.chronologie.consulter",
                "dossier-sante.dossier.consulter");
        assertThatThrownBy(() -> export.exporter(essai.infirmiere, essai.rita, ARCHIVE))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> export.exporter(lectrice, essai.rita, ARCHIVE)).isInstanceOf(AccesRefuse.class);
        assertThat(produit).isNull();
    }

    @Test
    @DisplayName("cloisonnement : l'usager d'un autre établissement, ou inconnu, est introuvable")
    void cloisonnement() {
        ContexteAutorisation ailleurs = new ContexteAutorisation("pilote.ailleurs",
                new IdentifiantEtablissement("SQ-AT"), Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
        IdentifiantUsager inconnu = new IdentifiantUsager(new UUID(1, 1));
        assertThatThrownBy(() -> export.exporter(ailleurs, essai.rita, ARCHIVE))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> export.exporter(essai.pilote, inconnu, ARCHIVE))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThat(produit).isNull();
    }

    @Test
    @DisplayName("portée d'équipe : limitée à ses équipes, la permission ne vaut pas pour un usager qu'elles ne suivent pas")
    void porteeDEquipe() {
        ContexteAutorisation limitee = new ContexteAutorisation("inf.sud", ICI, Set.of(), Set.of(),
                Set.of(ExporterLeDossier.EXPORTER)).avecPortee(Set.of(ExporterLeDossier.EXPORTER));
        assertThatThrownBy(() -> export.exporter(limitee, essai.rita, ARCHIVE)).isInstanceOf(AccesRefuse.class);
        assertThat(produit).isNull();
    }

    @Test
    @DisplayName("chaque export laisse sa trace au journal, l'usager nommé")
    void journalise() throws NoSuchMethodException {
        assertThat(ExporterLeDossier.class.getMethod("exporter", ContexteAutorisation.class, IdentifiantUsager.class,
                FormatDuDossierExporte.class).getAnnotation(Journalise.class).value())
                .isEqualTo(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER);
        assertThat(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER.estClinique()).isTrue();
    }
    @Test
    @DisplayName("le format choisi désigne son producteur, et le journal le précise")
    void formatChoisi() {
        essai.probleme("Plaie de pression au talon", MAINTENANT.minus(Duration.ofDays(15)));
        List<FormatDuDossierExporte> appeles = new ArrayList<>();
        ExporterLeDossier deuxFormats = essai.exporter(List.of(
                producteur(ARCHIVE, appeles, "dossier.zip"), producteur(FHIR_R4, appeles, "dossier.fhir.json")));

        DossierProduit fhir = deuxFormats.exporter(essai.pilote, essai.rita, FHIR_R4);

        assertThat(appeles).containsExactly(FHIR_R4);
        assertThat(fhir.format()).isEqualTo(FHIR_R4);
        assertThat(fhir.paquet().nomDeFichier()).isEqualTo("dossier.fhir.json");
        assertThat(incluses(produit)).contains(RubriqueDuDossier.PROBLEME_DE_SANTE);
        assertThat(fhir.precisionAuJournal()).isEqualTo("Format d'export : " + FHIR_R4.libelle());
        assertThat(deuxFormats.exporter(essai.pilote, essai.rita, ARCHIVE).precisionAuJournal())
                .isEqualTo("Format d'export : " + ARCHIVE.libelle());
        assertThat(appeles).containsExactly(FHIR_R4, ARCHIVE);
    }

    @Test
    @DisplayName("sans format choisi, rien n'est lu ni produit; le refus de permission passe avant")
    void sansFormat() {
        assertThatThrownBy(() -> export.exporter(essai.pilote, essai.rita, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("format");
        assertThatThrownBy(() -> export.exporter(essai.infirmiere, essai.rita, null)).isInstanceOf(AccesRefuse.class);
        assertThat(produit).isNull();
    }

    @Test
    @DisplayName("un producteur et un seul par format : un format manquant ou en double est refusé au démarrage")
    void unProducteurParFormat() {
        List<FormatDuDossierExporte> appeles = new ArrayList<>();
        ProducteurDuPaquetDuDossier archive = producteur(ARCHIVE, appeles, "dossier.zip");
        assertThatThrownBy(() -> essai.exporter(List.of(archive)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("son producteur");
        assertThatThrownBy(() -> essai.exporter(List.of(archive, archive, producteur(FHIR_R4, appeles, "f.json"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Deux producteurs pour le format ARCHIVE");
    }

    /** Une approbation d'archivage d'essai, qui désigne ce seul usager (ADR-0092). */
    private static ArchivageApprouve archivageDe(IdentifiantUsager designe, IdentifiantEtablissement etablissement) {
        return new ArchivageApprouve() {
            @Override
            public IdentifiantEtablissement etablissement() {
                return etablissement;
            }

            @Override
            public String approuveePar() {
                return "admin.b";
            }

            @Override
            public boolean archive(UUID usager) {
                return designe.valeur().equals(usager);
            }
        };
    }

    @Test
    @DisplayName("ADR-0092 : l'archivage approuvé emporte le dossier entier, sans personne connectée")
    void archiver() {
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(3)));
        essai.plan(LocalDate.of(2026, 11, 1), "Chute récente");
        essai.probleme("Plaie de pression au talon", MAINTENANT.minus(Duration.ofDays(15)));

        PaquetDuDossier paquet = export.archiver(archivageDe(essai.rita, ICI), essai.rita, FHIR_R4);

        assertThat(paquet.empreinte()).isEqualTo(EMPREINTE);
        assertThat(produit.entete().auteur()).isEqualTo("archivage:admin.b");
        assertThat(incluses(produit)).contains(RubriqueDuDossier.NOTE_D_INTERVENTION,
                RubriqueDuDossier.PLAN_D_INTERVENTION, RubriqueDuDossier.PROBLEME_DE_SANTE);
        assertThat(raison(produit, RubriqueDuDossier.FICHE_DE_FORMULAIRE)).as("tous les rôles : rien n'est exclu "
                + "faute de droit").isNull();
    }

    @Test
    @DisplayName("ADR-0113 : l'export emporte les notes entières, au-delà du plafond de la chronologie")
    void sansPlafond() {
        for (int rang = 0; rang < 205; rang++) {
            essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofMinutes(rang + 1)));
        }
        export.archiver(archivageDe(essai.rita, ICI), essai.rita, FHIR_R4);
        assertThat(produit.incluses().stream().filter(rubrique -> rubrique.rubrique()
                == RubriqueDuDossier.NOTE_D_INTERVENTION).findFirst().orElseThrow().elements()).hasSize(205);
    }

    @Test
    @DisplayName("ADR-0113 : le paquet de l'établissement reçoit le dossier entier d'un usager, rien d'un inconnu")
    void pourLePaquet() {
        essai.probleme("Plaie de pression au talon", MAINTENANT.minus(Duration.ofDays(15)));
        assertThat(export.bundlePourLePaquet(ExporterLeDossier.contexteDExport(ICI, "admin.b"), essai.rita)).hasValueSatisfying(bundle ->
                assertThat(bundle).containsExactly(1));
        assertThat(produit.entete().auteur()).isEqualTo("export:admin.b");
        assertThat(incluses(produit)).contains(RubriqueDuDossier.PROBLEME_DE_SANTE);
        assertThat(export.bundlePourLePaquet(ExporterLeDossier.contexteDExport(ICI, "admin.b"),
                new IdentifiantUsager(new UUID(1, 1)))).isEmpty();
    }

    @Test
    @DisplayName("ADR-0092 : sans approbation qui le désigne, ou hors de l'établissement, aucun paquet d'archive")
    void archiverRefuse() {
        IdentifiantUsager autre = new IdentifiantUsager(new UUID(1, 1));
        assertThatThrownBy(() -> export.archiver(archivageDe(autre, ICI), essai.rita, ARCHIVE))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> export.archiver(archivageDe(autre, ICI), autre, ARCHIVE))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> export.archiver(archivageDe(essai.rita, new IdentifiantEtablissement("SQ-AT")),
                essai.rita, ARCHIVE)).isInstanceOf(RessourceIntrouvable.class);
        assertThat(produit).isNull();
    }

    private ProducteurDuPaquetDuDossier producteur(FormatDuDossierExporte format, List<FormatDuDossierExporte> appeles,
                                                   String nom) {
        return new DossierChronologiqueDEssai.ProducteurDEssai(format, dossier -> {
            produit = dossier;
            appeles.add(format);
            return new PaquetDuDossier(nom, new byte[] {1}, EMPREINTE);
        });
    }
}
