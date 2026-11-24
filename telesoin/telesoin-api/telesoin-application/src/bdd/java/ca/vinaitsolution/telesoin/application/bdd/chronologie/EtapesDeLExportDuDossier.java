package ca.vinaitsolution.telesoin.application.bdd.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Set;

/**
 * Étapes de « Export complet du dossier d'un usager selon les droits de chaque rubrique » (US-419, CE-01 à
 * CE-06), sur le banc {@link DossierChronologiqueDEssai}; le producteur de l'archive retient le dossier reçu.
 */
public class EtapesDeLExportDuDossier {

    private DossierChronologiqueDEssai essai;
    private ExporterLeDossier export;
    private DossierExporte produit;
    private RuntimeException refus;

    @Etantdonné("le dossier à exporter de Rita Tremblay, usagère suivie")
    public void dossier() {
        essai = new DossierChronologiqueDEssai();
        export = essai.exporter(dossier -> {
            produit = dossier;
            return new PaquetDuDossier("dossier.zip", new byte[] {1}, "ef".repeat(32));
        });
    }

    @Etantdonné("au dossier exporté une note, une version de plan et un problème de santé")
    public void peupler() {
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(3)));
        essai.plan(LocalDate.of(2026, 11, 1), null);
        essai.probleme("Plaie de pression au talon", MAINTENANT.minus(Duration.ofDays(15)));
    }

    @Etantdonné("au dossier exporté une demande de services")
    public void demande() {
        essai.demande(DossierChronologiqueDEssai.NORD, "Aide au bain");
    }

    @Etantdonné("le module {string} inactif pour l'établissement exportateur")
    public void moduleInactif(String module) {
        essai.modulesInactifs.add(new CleDeModule(module));
    }

    @Quand("le pilotage exporte le dossier")
    public void pilotage() {
        exporter(essai.pilote, essai.rita);
    }

    @Quand("une intervenante sans la permission d'exporter exporte le dossier")
    public void intervenante() {
        exporter(essai.infirmiere, essai.rita);
    }

    @Quand("le pilotage d'un autre établissement exporte le dossier")
    public void ailleurs() {
        exporter(new ContexteAutorisation("pilote.ailleurs", new IdentifiantEtablissement("SQ-AT"), Set.of(),
                Set.of(Role.ROLE_TS_PILOTAGE)), essai.rita);
    }

    @Quand("une personne dont l'export est limité à ses équipes exporte le dossier")
    public void limitee() {
        exporter(new ContexteAutorisation("inf.sud", ICI, Set.of(), Set.of(), Set.of("usager.dossier.exporter"))
                .avecPortee(Set.of("usager.dossier.exporter")), essai.rita);
    }

    private void exporter(ContexteAutorisation qui, IdentifiantUsager usager) {
        try {
            export.exporter(qui, usager, FormatDuDossierExporte.ARCHIVE);
        } catch (AccesRefuse | RessourceIntrouvable echec) {
            refus = echec;
        }
    }

    @Alors("l'export inclut {string}")
    public void inclut(String rubriques) {
        assertThat(produit.incluses()).extracting(incluse -> incluse.rubrique().name())
                .contains(rubriques.split(",\\s*"));
    }

    @Alors("l'export exclut {string} pour {string}")
    public void exclut(String code, String raison) {
        assertThat(produit.exclues()).filteredOn(exclue -> exclue.code().equals(code))
                .extracting(exclue -> exclue.raison().name()).containsExactly(raison);
        assertThat(produit.incluses()).extracting(incluse -> incluse.rubrique().name()).doesNotContain(code);
        assertThat(produit.exclues()).extracting(RubriqueExclue::libelle).doesNotContainNull();
    }

    @Alors("l'export est refusé")
    public void refuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("l'usagère est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("aucune archive n'est produite")
    public void aucuneArchive() {
        assertThat(produit).isNull();
    }

    @Alors("l'export du dossier laisse la trace {string}, acte clinique")
    public void journalise(String acte) throws NoSuchMethodException {
        ActeJournalise trace = ExporterLeDossier.class.getMethod("exporter", ContexteAutorisation.class,
                IdentifiantUsager.class, FormatDuDossierExporte.class).getAnnotation(Journalise.class).value();
        assertThat(trace.name()).isEqualTo(acte);
        assertThat(trace.estClinique()).isTrue();
    }
}
