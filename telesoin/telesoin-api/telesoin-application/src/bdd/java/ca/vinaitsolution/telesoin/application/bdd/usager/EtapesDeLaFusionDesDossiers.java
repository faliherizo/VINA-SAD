package ca.vinaitsolution.telesoin.application.bdd.usager;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier;
import ca.vinaitsolution.telesoin.application.usager.PresentationDesFusionsParParametre;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Étapes de « Dossier fusionné : redirection ou vue regroupée » (US-637, CE-01 à CE-06). */
public class EtapesDeLaFusionDesDossiers {

    private static final ContexteAutorisation INSCRIPTION = new ContexteAutorisation("agent.inscription", ICI,
            Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION));

    private final DossierChronologiqueDEssai essai = new DossierChronologiqueDEssai();
    private final InterfacesEnMemoire.Doublons doublons = new InterfacesEnMemoire.Doublons();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(essai.banc.usagers,
            new FicheUsagerEnMemoire.Historique());
    private final ParametresDEssai parametres = new ParametresDEssai(Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private final ConsulterLaFusionDuDossier fusion = new ConsulterLaFusionDuDossier(
            new ConsulterLaFusionDuDossier.Sources(doublons, essai.banc.usagers, fiches,
                    essai.banc.referentiels.consultation()),
            new PresentationDesFusionsParParametre(new ParametresDEtablissement(CatalogueDesModules.constituer(List.of(
                    DescripteurDeModule.declarer(PresentationDesFusionsParParametre.MODULE, "1", Set.of(),
                            Set.of("usager"), false).avecParametres(PresentationDesFusionsParParametre.champ()))),
                    parametres, Clock.fixed(MAINTENANT, ZoneOffset.UTC))),
            essai.dossier);
    /** A : le dossier conservé; B : celui du banc, qui porte les notes. */
    private final Map<String, IdentifiantUsager> dossiers;
    private DoublonDUsagers fusionDeBDansA;
    private ConsulterLaFusionDuDossier.VueFusion vue;
    private Page<ConsulterLaFusionDuDossier.VueElementRegroupe> regroupee;
    private RuntimeException refus;

    public EtapesDeLaFusionDesDossiers() {
        Usager a = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Tremblay",
                "Rita M.", LocalDate.of(1948, 5, 31), null, null), SourceUsager.INDEX_PATIENT,
                MAINTENANT.minus(Duration.ofDays(5)), "inscription");
        essai.banc.usagers.enregistrer(a);
        dossiers = Map.of("A", a.identifiant(), "B", essai.rita);
    }

    private void verser(IdentifiantUsager conserve, IdentifiantUsager verse) {
        fusionDeBDansA = new DoublonDUsagers(UUID.randomUUID(), ICI, conserve, verse,
                DoublonDUsagers.Origine.FUSION_A40, Optional.empty(), MAINTENANT, List.of())
                .fusionner("Même personne à l'index", "pilote.essai", MAINTENANT);
        doublons.signaler(fusionDeBDansA);
    }

    private <T> T tenter(Supplier<T> lecture) {
        try {
            return lecture.get();
        } catch (RuntimeException leRefus) {
            refus = leRefus;
            return null;
        }
    }

    @Etantdonné("l'établissement qui retient la présentation {string}")
    public void retenir(String presentation) {
        parametres.avec(ICI, PresentationDesFusionsParParametre.MODULE, PresentationDesFusionsParParametre.PARAMETRE,
                presentation);
    }

    @Etantdonné("le dossier B versé dans le dossier A")
    public void verseDansA() {
        verser(dossiers.get("A"), dossiers.get("B"));
    }

    @Etantdonné("le dossier B versé dans un dossier que la personne ne peut pas lire")
    public void verseDansUnIllisible() {
        verser(new IdentifiantUsager(UUID.randomUUID()), dossiers.get("B"));
    }

    @Etantdonné("la fusion de B dans A annulée")
    public void annulee() {
        doublons.decider(fusionDeBDansA.annuler("Deux personnes : jumeaux", "pilote.essai", MAINTENANT));
    }

    @Etantdonné("le dossier B qui porte l'identifiant I-CLSC {string} et une note")
    public void identifiantEtNote(String valeur) {
        IdentifiantValeur iclsc = new IdentifiantValeur(essai.banc.referentiels.valeur(ICI,
                ReferentielsDeLaFiche.SYSTEME_SOURCE, "ICLSC"));
        fiches.contenu.put(essai.rita, new FicheUsager(essai.rita, ICI, 1, new ContenuDeLaFiche(Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(), List.of(), List.of(new IdentifiantSource(iclsc, valeur)))));
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(2)));
    }

    @Quand("l'inscription ouvre le dossier fusionné {string}")
    public void ouvrir(String dossier) {
        vue = tenter(() -> fusion.fusion(INSCRIPTION, dossiers.get(dossier)));
    }

    @Quand("le pilotage demande la vue regroupée du dossier {string}")
    public void regrouperPourLePilotage(String dossier) {
        regroupee = tenter(() -> fusion.vueRegroupee(essai.pilote, dossiers.get(dossier), Pagination.premiere()));
    }

    @Quand("l'inscription demande la vue regroupée du dossier {string}")
    public void regrouperPourLInscription(String dossier) {
        regroupee = tenter(() -> fusion.vueRegroupee(INSCRIPTION, dossiers.get(dossier), Pagination.premiere()));
    }

    @Alors("la présentation des dossiers fusionnés est {string}")
    public void presentation(String attendue) {
        assertThat(vue.presentation()).isEqualTo(attendue);
    }

    @Alors("le dossier ouvert mène au dossier conservé {string}")
    public void meneAuConserve(String dossier) {
        assertThat(vue.demandeEstVerse()).isTrue();
        assertThat(vue.conserve().identifiant()).isEqualTo(dossiers.get(dossier).toString());
    }

    @Alors("le dossier ouvert n'est versé dans aucun dossier")
    public void versDansAucun() {
        assertThat(vue.demandeEstVerse()).isFalse();
        assertThat(vue.conserve().identifiant()).isEqualTo(vue.demande());
    }

    @Alors("la fusion est refusée : {string}")
    public void refusee(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }

    @Alors("la fusion est refusée faute de droit")
    public void refuseeFauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("la vue regroupée montre {int} élément du dossier {string}, en lecture seule")
    public void montre(int nombre, String dossier) {
        assertThat(regroupee.elements()).filteredOn(element -> element.dossierSource().identifiant()
                .equals(dossiers.get(dossier).toString())).hasSize(nombre)
                .allSatisfy(element -> assertThat(element.enLectureSeule()).isTrue());
    }

    @Alors("chaque élément du dossier {string} est étiqueté {string} {string}")
    public void etiquete(String dossier, String systeme, String valeur) {
        assertThat(regroupee.elements()).filteredOn(element -> element.dossierSource().identifiant()
                .equals(dossiers.get(dossier).toString())).isNotEmpty().allSatisfy(element ->
                assertThat(element.dossierSource().identifiantsSources()).containsExactly(
                        new ConsulterLaFusionDuDossier.VueIdentifiantSource(systeme, valeur)));
    }
}
