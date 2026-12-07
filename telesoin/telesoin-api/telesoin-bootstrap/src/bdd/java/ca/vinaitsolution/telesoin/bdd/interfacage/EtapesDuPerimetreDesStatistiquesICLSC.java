package ca.vinaitsolution.telesoin.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.persistance.StatistiquesICLSCDEssai;
import ca.vinaitsolution.telesoin.persistance.StatistiquesICLSCDEssai.Intervention;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Étapes de « Périmètre des statistiques transmises à I-CLSC » (US-554, CE-01 à CE-08) : la vraie base, l'adaptateur
 * {@code SourcesICLSCJdbc} tel que l'application le câble.
 */
public class EtapesDuPerimetreDesStatistiquesICLSC {

    private static final int LIMITE = 100;

    private final JdbcTemplate jdbc;
    private final SourcesICLSC sources;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private StatistiquesICLSCDEssai dossier;
    private UUID louise;
    private UUID rendu;

    public EtapesDuPerimetreDesStatistiquesICLSC(JdbcTemplate jdbc, SourcesICLSC sources,
                                                 CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                                 DepotEtablissements registre) {
        this.jdbc = jdbc;
        this.sources = sources;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où Louise porte l'identifiant I-CLSC {string}")
    public void etablissement(String identifiant) {
        ici = etablissements.nouveau();
        dossier = new StatistiquesICLSCDEssai(jdbc, ici);
        louise = dossier.usager(identifiant);
    }

    @Etantdonné("une demande reçue pour Louise")
    public void demande() {
        dossier.demandeRecue(louise);
    }

    @Etantdonné("une intervention directe réalisée pour Louise par l'intervenant assigné {string}")
    public void directe(String intervenant) {
        rendu = dossier.intervention(louise, new Intervention(true, true, intervenant, "REALISE"));
    }

    @Etantdonné("une intervention indirecte réalisée pour Louise par l'intervenant assigné {string}")
    public void indirecte(String intervenant) {
        rendu = dossier.intervention(louise, new Intervention(true, true, intervenant, "REALISE").indirecte());
    }

    @Etantdonné("une intervention directe réalisée pour Louise sans intervenant assigné")
    public void sansAssigne() {
        dossier.intervention(louise, Intervention.realiseeParUnAssigne().sansAssigne());
    }

    @Etantdonné("une intervention directe réalisée pour Louise d'un service hors du SAD")
    public void horsSad() {
        dossier.intervention(louise, Intervention.realiseeParUnAssigne().horsSad());
    }

    @Etantdonné("une intervention non réalisée pour Louise")
    public void nonRealisee() {
        dossier.intervention(louise, Intervention.realiseeParUnAssigne().issue("NON_REALISE"));
    }

    @Etantdonné("ses corrections : une approuvée, une refusée, une à décider")
    public void corrections() {
        dossier.correction(rendu, 2, "REALISE", true);
        dossier.correction(rendu, 3, "PARTIELLEMENT_REALISE", false);
        dossier.correction(rendu, 4, "NON_REALISE", null);
    }

    @Etantdonné("une intervention directe réalisée pour un usager sans identifiant I-CLSC")
    public void sansIdentifiant() {
        dossier.intervention(dossier.usager(null), Intervention.realiseeParUnAssigne());
    }

    @Etantdonné("l'intervenant {string} assigné aussi à la visite")
    public void participant(String intervenant) {
        dossier.participant(rendu, intervenant);
    }

    @Etantdonné("l'intervenant {string} retiré de la visite et remplacé par {string}")
    public void retrait(String intervenant, String remplacant) {
        dossier.retrait(rendu, intervenant, remplacant);
    }

    @Alors("une statistique par intervenant attend : {string} et {string}, chacune avec la durée du service")
    public void parIntervenant(String premier, String second) {
        List<FaitICLSC> faits = sources.enAttente(ici, LIMITE);
        assertThat(faits).extracting(fait -> fait.prestation().intervenant()).containsExactlyInAnyOrder(premier, second);
        assertThat(faits).allSatisfy(fait -> {
            assertThat(fait.objet()).isEqualTo(rendu);
            assertThat(fait.nature().name()).isEqualTo("INTERVENTION");
            assertThat(fait.prestation().dureeMinutes()).isEqualTo(41);
        });
        assertThat(faits).extracting(FaitICLSC::cle).doesNotHaveDuplicates();
    }

    @Alors("la statistique de {string} garde la clé du service rendu")
    public void cleDuPremier(String intervenant) {
        List<FaitICLSC> faits = sources.enAttente(ici, LIMITE);
        assertThat(faits).filteredOn(fait -> fait.prestation().intervenant().equals(intervenant))
                .singleElement().satisfies(fait -> assertThat(fait.cle()).startsWith("SRV-VER:"));
        assertThat(faits).filteredOn(fait -> !fait.prestation().intervenant().equals(intervenant))
                .allSatisfy(fait -> assertThat(fait.cle()).startsWith("SRV-PAR:").hasSizeLessThanOrEqualTo(80));
    }

    @Alors("aucune statistique n'attend d'être transmise")
    public void aucune() {
        assertThat(sources.enAttente(ici, LIMITE)).isEmpty();
    }

    @Alors("une seule statistique {string} {string} par {string} attend sous {string}")
    public void une(String nature, String type, String intervenant, String identifiant) {
        assertThat(sources.enAttente(ici, LIMITE)).singleElement().satisfies(fait -> {
            assertThat(fait.nature().name()).isEqualTo(nature);
            assertThat(fait.prestation().type().name()).isEqualTo(type);
            assertThat(fait.prestation().intervenant()).isEqualTo(intervenant);
            assertThat(fait.identifiantICLSC()).isEqualTo(identifiant);
            assertThat(fait.objet()).isEqualTo(rendu);
            assertThat(fait.codeDeService()).isEqualTo("SOINS_INFIRMIERS");
            assertThat(fait.prestation().dureeMinutes()).isEqualTo(41);
            assertThat(fait.cle()).startsWith("SRV-VER:");
        });
    }

    @Alors("les statistiques en attente sont {string} puis {string}")
    public void suite(String premiere, String seconde) {
        List<FaitICLSC> faits = sources.enAttente(ici, LIMITE);
        assertThat(faits).extracting(fait -> fait.nature().name()).containsExactly(premiere, seconde);
        assertThat(faits).extracting(FaitICLSC::objet).containsOnly(rendu);
        assertThat(faits.getLast().prestation().issue()).isEqualTo("REALISE");
    }
}
