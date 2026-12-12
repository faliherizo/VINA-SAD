package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier.VueElementRegroupe;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier.VueFusion;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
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
import ca.vinaitsolution.telesoin.domain.usager.VueRegroupeeNonRetenue;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 19.7, US-637 (ADR-0243) — à l'ouverture d'un dossier fusionné, la redirection mène au dossier conservé; la
 * vue regroupée montre au dossier conservé le contenu des versés, étiqueté de sa source, sous les droits de chacun.
 */
@DisplayName("Fusion d'un dossier : redirection ou vue regroupée (US-637)")
class ConsulterLaFusionDuDossierTest {

    private final DossierChronologiqueDEssai essai = new DossierChronologiqueDEssai();
    private final InterfacesEnMemoire.Doublons doublons = new InterfacesEnMemoire.Doublons();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(essai.banc.usagers,
            new FicheUsagerEnMemoire.Historique());
    private final ParametresDEssai depotParametres = new ParametresDEssai(Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private final ConsulterLaFusionDuDossier fusion = new ConsulterLaFusionDuDossier(
            new ConsulterLaFusionDuDossier.Sources(doublons, essai.banc.usagers, fiches,
                    essai.banc.referentiels.consultation()),
            new PresentationDesFusionsParParametre(new ParametresDEtablissement(CatalogueDesModules.constituer(List.of(
                    DescripteurDeModule.declarer(PresentationDesFusionsParParametre.MODULE, "1", Set.of(),
                            Set.of("usager"), false).avecParametres(PresentationDesFusionsParParametre.champ()))),
                    depotParametres, Clock.fixed(MAINTENANT, ZoneOffset.UTC))),
            essai.dossier);
    /** Rita Tremblay, inscrite deux fois : le dossier conservé, sans note; celui du banc, versé, porte les notes. */
    private final Usager conservee = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"),
            "Tremblay", "Rita M.", LocalDate.of(1948, 5, 31), null, null), SourceUsager.INDEX_PATIENT,
            MAINTENANT.minus(Duration.ofDays(5)), "inscription");
    private final IdentifiantUsager versee = essai.rita;

    private static ContexteAutorisation inscription() {
        return new ContexteAutorisation("agent.inscription", ICI, Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION));
    }

    private void fusionner(IdentifiantUsager conserve, IdentifiantUsager verse) {
        doublons.signaler(new DoublonDUsagers(UUID.randomUUID(), ICI, conserve, verse,
                DoublonDUsagers.Origine.FUSION_A40, Optional.empty(), MAINTENANT, List.of())
                .fusionner("Même personne à l'index", "pilote.essai", MAINTENANT));
    }

    private void regrouper() {
        depotParametres.avec(ICI, PresentationDesFusionsParParametre.MODULE,
                PresentationDesFusionsParParametre.PARAMETRE, "vue-regroupee");
    }

    private void porterUnIdentifiantSource(IdentifiantUsager usager, String valeur) {
        IdentifiantValeur iclsc = new IdentifiantValeur(essai.banc.referentiels.valeur(ICI,
                ReferentielsDeLaFiche.SYSTEME_SOURCE, "ICLSC"));
        fiches.contenu.put(usager, new FicheUsager(usager, ICI, 1, new ContenuDeLaFiche(Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(), List.of(), List.of(new IdentifiantSource(iclsc, valeur)))));
    }

    @Test
    @DisplayName("sans fusion : le dossier est son propre dossier conservé, la redirection par défaut, rien de versé")
    void sansFusion() {
        VueFusion vue = fusion.fusion(inscription(), versee);

        assertThat(vue.presentation()).isEqualTo("redirection");
        assertThat(vue.demande()).isEqualTo(versee.toString());
        assertThat(vue.conserve().identifiant()).isEqualTo(versee.toString());
        assertThat(vue.demandeEstVerse()).isFalse();
        assertThat(vue.verses()).isEmpty();
    }

    @Test
    @DisplayName("redirection : le dossier versé nomme le dossier conservé, étiqueté de ses identifiants sources")
    void redirection() {
        essai.banc.usagers.enregistrer(conservee);
        fusionner(conservee.identifiant(), versee);
        porterUnIdentifiantSource(versee, "ICLSC-778");

        VueFusion vue = fusion.fusion(inscription(), versee);

        assertThat(vue.presentation()).isEqualTo("redirection");
        assertThat(vue.demandeEstVerse()).isTrue();
        assertThat(vue.conserve().identifiant()).isEqualTo(conservee.identifiant().toString());
        assertThat(vue.conserve().nomAffichage()).isEqualTo(conservee.nomAffichage());
        assertThat(vue.conserve().source()).isEqualTo("INDEX_PATIENT");
        assertThat(vue.verses()).singleElement().satisfies(verse -> {
            assertThat(verse.identifiant()).isEqualTo(versee.toString());
            assertThat(verse.nam()).isEqualTo(essai.banc.rita.nam().formate());
            assertThat(verse.identifiantsSources()).containsExactly(
                    new ConsulterLaFusionDuDossier.VueIdentifiantSource("I-CLSC", "ICLSC-778"));
        });
    }

    @Test
    @DisplayName("redirection : la vue regroupée est refusée, sous sa clé")
    void vueRegroupeeNonRetenue() {
        assertThatThrownBy(() -> fusion.vueRegroupee(essai.pilote, versee, Pagination.premiere()))
                .isInstanceOf(VueRegroupeeNonRetenue.class);
    }

    @Test
    @DisplayName("vue regroupée : le dossier conservé montre les notes du versé, en lecture seule et étiquetées")
    void vueRegroupee() {
        regrouper();
        essai.banc.usagers.enregistrer(conservee);
        fusionner(conservee.identifiant(), versee);
        porterUnIdentifiantSource(versee, "ICLSC-778");
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(3)));
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(1)));

        Page<VueElementRegroupe> page = fusion.vueRegroupee(essai.pilote, conservee.identifiant(),
                new Pagination(0, 1));
        Page<VueElementRegroupe> depuisLeVerse = fusion.vueRegroupee(essai.pilote, versee, new Pagination(1, 1));

        assertThat(fusion.fusion(essai.pilote, conservee.identifiant()).presentation()).isEqualTo("vue-regroupee");
        assertThat(page.total()).isEqualTo(2);
        assertThat(page.elements()).singleElement().satisfies(regroupe -> {
            assertThat(regroupe.enLectureSeule()).isTrue();
            assertThat(regroupe.dossierSource().identifiant()).isEqualTo(versee.toString());
            assertThat(regroupe.dossierSource().identifiantsSources()).extracting(
                    ConsulterLaFusionDuDossier.VueIdentifiantSource::valeur).containsExactly("ICLSC-778");
            assertThat(regroupe.element().effetA()).isEqualTo(MAINTENANT.minus(Duration.ofHours(1)));
        });
        assertThat(depuisLeVerse.elements()).singleElement().satisfies(regroupe ->
                assertThat(regroupe.element().effetA()).isEqualTo(MAINTENANT.minus(Duration.ofHours(3))));
    }

    @Test
    @DisplayName("vue regroupée : une page au-delà de la fin est vide, le total reste dit")
    void pageAuDela() {
        regrouper();
        essai.banc.usagers.enregistrer(conservee);
        fusionner(conservee.identifiant(), versee);
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(3)));

        Page<VueElementRegroupe> page = fusion.vueRegroupee(essai.pilote, conservee.identifiant(),
                new Pagination(3, 10));

        assertThat(page.elements()).isEmpty();
        assertThat(page.total()).isEqualTo(1);
    }

    @Test
    @DisplayName("refus par défaut : qui ne lit pas la chronologie ne voit pas la vue regroupée")
    void sansDroitALaChronologie() {
        regrouper();
        essai.banc.usagers.enregistrer(conservee);
        fusionner(conservee.identifiant(), versee);

        assertThatThrownBy(() -> fusion.vueRegroupee(inscription(), conservee.identifiant(), Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("refus par défaut : un dossier conservé que la personne ne peut pas lire n'est ni nommé ni ouvert")
    void conserveIllisible() {
        IdentifiantUsager ailleurs = new IdentifiantUsager(UUID.randomUUID());
        fusionner(ailleurs, versee);

        assertThatThrownBy(() -> fusion.fusion(inscription(), versee)).isInstanceOf(RessourceIntrouvable.class)
                .hasMessageContaining("que vous ne pouvez pas consulter");
        assertThatThrownBy(() -> fusion.fusion(inscription(), new IdentifiantUsager(UUID.randomUUID())))
                .isInstanceOf(RessourceIntrouvable.class).hasMessage("Dossier introuvable.");
    }

    @Test
    @DisplayName("un dossier versé illisible n'est pas nommé parmi les versés")
    void verseIllisible() {
        essai.banc.usagers.enregistrer(conservee);
        fusionner(conservee.identifiant(), new IdentifiantUsager(UUID.randomUUID()));

        assertThat(fusion.fusion(inscription(), conservee.identifiant()).verses()).isEmpty();
    }

    @Test
    @DisplayName("la permission du registre est exigée")
    void permission() {
        ContexteAutorisation administration = new ContexteAutorisation("admin.essai", ICI, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));

        assertThatThrownBy(() -> fusion.fusion(administration, versee)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("en chaîne, le dossier versé mène au dernier conservé; un réseau démesuré se lit borné à 50 dossiers")
    void reseauBorne() {
        essai.banc.usagers.enregistrer(conservee);
        essai.banc.usagers.enregistrer(essai.banc.rita);
        IdentifiantUsager intermediaire = new IdentifiantUsager(UUID.randomUUID());
        fusionner(conservee.identifiant(), intermediaire);
        fusionner(intermediaire, versee);
        Usager auBout = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("GAGP48531216"),
                "Gagnon", "Paul", LocalDate.of(1948, 5, 31), null, null), SourceUsager.FICHIER, MAINTENANT, "import");
        essai.banc.usagers.enregistrer(auBout);
        IdentifiantUsager precedent = versee;
        for (int rang = 0; rang < ConsulterLaFusionDuDossier.DOSSIERS_AU_PLUS; rang++) {
            IdentifiantUsager suivant = new IdentifiantUsager(UUID.randomUUID());
            fusionner(precedent, suivant);
            precedent = suivant;
        }
        fusionner(precedent, auBout.identifiant());

        assertThat(fusion.fusion(inscription(), versee).conserve().identifiant())
                .isEqualTo(conservee.identifiant().toString());
        assertThat(fusion.fusion(inscription(), conservee.identifiant()).verses()).extracting(
                ConsulterLaFusionDuDossier.VueDossierFusionne::identifiant).containsExactly(versee.toString());
        assertThatThrownBy(() -> fusion.fusion(inscription(), auBout.identifiant()))
                .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("que vous ne pouvez pas consulter");
    }
}
