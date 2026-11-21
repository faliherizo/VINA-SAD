package ca.vinaitsolution.telesoin.application.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.time.Duration;
import java.time.LocalDate;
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

        PaquetDuDossier paquet = export.exporter(essai.pilote, essai.rita);

        assertThat(paquet.empreinte()).isEqualTo(EMPREINTE);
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
                essai.rita);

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

        export.exporter(essai.pilote, essai.rita);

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
        assertThatThrownBy(() -> export.exporter(essai.infirmiere, essai.rita)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> export.exporter(lectrice, essai.rita)).isInstanceOf(AccesRefuse.class);
        assertThat(produit).isNull();
    }

    @Test
    @DisplayName("cloisonnement : l'usager d'un autre établissement, ou inconnu, est introuvable")
    void cloisonnement() {
        ContexteAutorisation ailleurs = new ContexteAutorisation("pilote.ailleurs",
                new IdentifiantEtablissement("SQ-AT"), Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
        IdentifiantUsager inconnu = new IdentifiantUsager(new UUID(1, 1));
        assertThatThrownBy(() -> export.exporter(ailleurs, essai.rita)).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> export.exporter(essai.pilote, inconnu)).isInstanceOf(RessourceIntrouvable.class);
        assertThat(produit).isNull();
    }

    @Test
    @DisplayName("portée d'équipe : limitée à ses équipes, la permission ne vaut pas pour un usager qu'elles ne suivent pas")
    void porteeDEquipe() {
        ContexteAutorisation limitee = new ContexteAutorisation("inf.sud", ICI, Set.of(), Set.of(),
                Set.of(ExporterLeDossier.EXPORTER)).avecPortee(Set.of(ExporterLeDossier.EXPORTER));
        assertThatThrownBy(() -> export.exporter(limitee, essai.rita)).isInstanceOf(AccesRefuse.class);
        assertThat(produit).isNull();
    }

    @Test
    @DisplayName("chaque export laisse sa trace au journal, l'usager nommé")
    void journalise() throws NoSuchMethodException {
        assertThat(ExporterLeDossier.class.getMethod("exporter", ContexteAutorisation.class, IdentifiantUsager.class)
                .getAnnotation(Journalise.class).value()).isEqualTo(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER);
        assertThat(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER.estClinique()).isTrue();
    }
}
