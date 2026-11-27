package ca.vinaitsolution.telesoin.application.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte.ARCHIVE;
import static ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte.FHIR_R4;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDesPiecesJointes;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import java.math.BigDecimal;
import java.util.Optional;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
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
    /** ADR-0138 : la durée et le lieu de l'archive, que le paquet inscrit. */
    private static final MentionDArchivage MENTION = new MentionDArchivage(Optional.of(120),
            Optional.of(LocalDate.of(2036, 11, 26)), "REMISE_HORS_PLATEFORME", "Remise hors de la plateforme",
            Optional.of("BAnQ — versement"), "Archive conservée 120 mois, jusqu'au 2036-11-26");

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
        assertThat(produit.exclues()).contains(RubriqueExclue.piecesJointes(RaisonDExclusion.NON_TENUE));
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
        assertThat(fhir.precisionAuJournal()).isEqualTo("Format d'export : " + FHIR_R4.libelle()
                + "; pièces jointes livrées : 0");
        assertThat(deuxFormats.exporter(essai.pilote, essai.rita, ARCHIVE).precisionAuJournal())
                .isEqualTo("Format d'export : " + ARCHIVE.libelle() + "; pièces jointes livrées : 0");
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

        PaquetDuDossier paquet = export.archiver(archivageDe(essai.rita, ICI), essai.rita, FHIR_R4, MENTION);

        assertThat(paquet.empreinte()).isEqualTo(EMPREINTE);
        assertThat(produit.entete().auteur()).isEqualTo("archivage:admin.b");
        assertThat(produit.archivage()).as("ADR-0138 : le paquet porte la durée et le lieu").contains(MENTION);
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
        export.archiver(archivageDe(essai.rita, ICI), essai.rita, FHIR_R4, MENTION);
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
        assertThat(produit.archivage()).as("ni archive, ni mention d'archivage").isEmpty();
        assertThat(incluses(produit)).contains(RubriqueDuDossier.PROBLEME_DE_SANTE);
        assertThat(export.bundlePourLePaquet(ExporterLeDossier.contexteDExport(ICI, "admin.b"),
                new IdentifiantUsager(new UUID(1, 1)))).isEmpty();
    }

    @Test
    @DisplayName("ADR-0092 : sans approbation qui le désigne, ou hors de l'établissement, aucun paquet d'archive")
    void archiverRefuse() {
        IdentifiantUsager autre = new IdentifiantUsager(new UUID(1, 1));
        assertThatThrownBy(() -> export.archiver(archivageDe(autre, ICI), essai.rita, ARCHIVE, MENTION))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> export.archiver(archivageDe(autre, ICI), autre, ARCHIVE, MENTION))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> export.archiver(archivageDe(essai.rita, new IdentifiantEtablissement("SQ-AT")),
                essai.rita, ARCHIVE, MENTION)).isInstanceOf(RessourceIntrouvable.class);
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

    /** Une source des pièces jointes d'essai : deux pièces, dont une retirée; garde et contenu comptés. */
    private static final class PiecesDEssai implements SourceDesPiecesJointes {

        final List<UUID> lues = new ArrayList<>();
        boolean lisible = true;
        final PieceDuDossier versee = new PieceDuDossier(new UUID(9, 1),
                new PieceDuDossier.Description("Photo clinique", "Plaie au talon"),
                new PieceDuDossier.Fichier("plaie.png", "image/png", 3, "ab".repeat(32)),
                new PieceDuDossier.Depot("inf.essai", MAINTENANT.minus(Duration.ofDays(2)), "SAIN"), Optional.empty());
        final PieceDuDossier retiree = new PieceDuDossier(new UUID(9, 2),
                new PieceDuDossier.Description("Document clinique", "Résumé d'un autre usager"),
                new PieceDuDossier.Fichier("resume.pdf", "application/pdf", 4, "ef".repeat(32)),
                new PieceDuDossier.Depot("inf.essai", MAINTENANT.minus(Duration.ofDays(1)), "NON_ANALYSE"),
                Optional.of(new PieceDuDossier.Retrait("inf.essai", MAINTENANT, "Mauvais usager")));

        @Override
        public CleDeModule module() {
            return new CleDeModule("dossier-sante");
        }

        @Override
        public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return lisible;
        }

        @Override
        public List<PieceDuDossier> pieces(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return List.of(retiree, versee);
        }

        @Override
        public byte[] contenu(ContexteAutorisation contexte, IdentifiantUsager usager, PieceDuDossier piece) {
            lues.add(piece.identifiant());
            return new byte[] {1, 2, 3};
        }
    }

    private ExporterLeDossier avecPieces(PiecesDEssai pieces) {
        essai.piecesJointes.add(pieces);
        return essai.exporter(dossier -> {
            produit = dossier;
            dossier.piecesJointes().ifPresent(joint -> joint.livrees().forEach(joint::contenu));
            return new PaquetDuDossier("dossier.zip", new byte[] {1}, EMPREINTE);
        });
    }

    @Test
    @DisplayName("ADR-0130 : les pièces jointes lisibles entrent au dossier; seules les versées sont livrées, une à une")
    void piecesJointes() {
        PiecesDEssai pieces = new PiecesDEssai();

        DossierProduit produitParLExport = avecPieces(pieces).exporter(essai.pilote, essai.rita, ARCHIVE);

        DossierExporte.PiecesJointes joint = produit.piecesJointes().orElseThrow();
        assertThat(joint.pieces()).containsExactly(pieces.versee, pieces.retiree);
        assertThat(joint.contenusJoints()).isTrue();
        assertThat(pieces.lues).as("le contenu de la pièce retirée n'est jamais lu").containsExactly(new UUID(9, 1));
        assertThat(produit.exclues()).extracting(RubriqueExclue::code).doesNotContain("PIECES_JOINTES");
        assertThat(produitParLExport.piecesLivrees()).isOne();
        assertThat(produitParLExport.precisionAuJournal()).endsWith("pièces jointes livrées : 1");
    }

    @Test
    @DisplayName("ADR-0130 : pièces illisibles exclues pour droit manquant; module inactif, pour module inactif")
    void piecesExclues() {
        PiecesDEssai pieces = new PiecesDEssai();
        pieces.lisible = false;
        ExporterLeDossier export = avecPieces(pieces);

        DossierProduit sansDroit = export.exporter(essai.pilote, essai.rita, ARCHIVE);
        assertThat(produit.exclues()).contains(RubriqueExclue.piecesJointes(RaisonDExclusion.DROIT_MANQUANT));
        assertThat(sansDroit.piecesLivrees()).isZero();

        essai.modulesInactifs.add(new CleDeModule("dossier-sante"));
        export.exporter(essai.pilote, essai.rita, ARCHIVE);
        assertThat(produit.exclues()).contains(RubriqueExclue.piecesJointes(RaisonDExclusion.MODULE_INACTIF));
        assertThat(pieces.lues).isEmpty();
    }

    @Test
    @DisplayName("ADR-0130 : au paquet de l'établissement, les pièces sont désignées, aucun contenu n'est lu")
    void piecesAuPaquet() {
        PiecesDEssai pieces = new PiecesDEssai();
        ExporterLeDossier export = avecPieces(pieces);

        assertThat(export.bundlePourLePaquet(ExporterLeDossier.contexteDExport(ICI, "admin.b"), essai.rita))
                .isPresent();
        assertThat(produit.piecesJointes().orElseThrow().contenusJoints()).isFalse();
        assertThat(produit.piecesJointes().orElseThrow().pieces()).hasSize(2);
        assertThat(pieces.lues).isEmpty();
    }

    @Test
    @DisplayName("ADR-0130 : les volets de santé sont exportés entiers, au-delà des plafonds de l'écran et d'une page")
    void santeSansPlafond() {
        for (int rang = 0; rang < 250; rang++) {
            essai.mesures.enregistrer(Mesure.automatique(essai.rita, ICI, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("95"), MAINTENANT.minus(Duration.ofMinutes(rang + 1L)), MAINTENANT, "OXY-1"));
        }
        for (int rang = 0; rang < 45; rang++) {
            essai.alertes.enregistrer(Alerte.generer(new SignalementAlerte(essai.rita, ICI, "REGLE-SPO2",
                    "saturation basse " + rang, NiveauAlerte.CRITIQUE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("85"), null, 1, UUID.randomUUID(), null), MAINTENANT.minus(Duration.ofHours(rang))));
            essai.consultations.enregistrer(Consultation.consigner(new Consultation.Ouverture(essai.rita, ICI,
                    new IdentifiantValeur(essai.banc.referentiels.valeur(ICI, Consultation.REFERENTIEL_DU_TYPE,
                            "TELECONSULTATION")), "suivi " + rang, MAINTENANT.minus(Duration.ofDays(rang + 1L)),
                    "inf.essai", null, null, null), MAINTENANT));
        }
        for (int rang = 0; rang < 15; rang++) {
            essai.syntheses.enregistrer(new SyntheseClinique(UUID.randomUUID(), essai.rita, ICI,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT.minus(Duration.ofDays(rang)),
                    MAINTENANT.minus(Duration.ofDays(rang + 3L)), MAINTENANT.minus(Duration.ofDays(rang)), 4,
                    NiveauDePreoccupation.A_SURVEILLER, "Saturation en baisse.", "Vos mesures sont à surveiller.",
                    List.of(new Observation("Saturation", "Baisse de 3 points", "4 mesures")), List.of(), List.of(),
                    "local-" + rang, null));
        }

        export.exporter(essai.pilote, essai.rita, FHIR_R4);

        assertThat(elements(RubriqueDuDossier.MESURE)).as("plafond d'écran 60, page de 200").isEqualTo(250);
        assertThat(elements(RubriqueDuDossier.ALERTE)).as("plafond d'écran 30").isEqualTo(45);
        assertThat(elements(RubriqueDuDossier.CONSULTATION)).as("plafond d'écran 30").isEqualTo(45);
        assertThat(elements(RubriqueDuDossier.AIDE_A_L_INTERPRETATION)).as("plafond d'écran 10").isEqualTo(15);
        assertThat(essai.sources.chronologie().stream()
                .filter(source -> source.rubriques().contains(RubriqueDuDossier.MESURE)).findFirst().orElseThrow()
                .elements(essai.pilote, essai.rita).stream()
                .filter(element -> element.rubrique() == RubriqueDuDossier.MESURE).count())
                .as("la chronologie à l'écran garde son plafond").isEqualTo(60);
    }

    private long elements(RubriqueDuDossier rubrique) {
        return produit.incluses().stream().filter(incluse -> incluse.rubrique() == rubrique).findFirst()
                .orElseThrow().elements().size();
    }
}
