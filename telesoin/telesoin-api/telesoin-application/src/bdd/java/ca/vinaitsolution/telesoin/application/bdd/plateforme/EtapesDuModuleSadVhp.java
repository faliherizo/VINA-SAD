package ca.vinaitsolution.telesoin.application.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.ComposerLeManifesteVhp;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.PlateformeVhpEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.PublierLeManifesteVhp;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationVhpImpossible;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de « Télésoin, module SAD de la plateforme VHP » (US-639, CE-01 à CE-08), sur la plateforme en mémoire. */
public class EtapesDuModuleSadVhp {

    private static final LocataireVhp TENANT =
            new LocataireVhp(UUID.fromString("0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01"));
    private static final CatalogueDesModules MODULES = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("rapports", "1.0", Set.of(), Set.of("rapport"), false)
                    .avecPermissions("rapports.lire")));

    private final PlateformeVhpEnMemoire plateforme = new PlateformeVhpEnMemoire();
    private GardeDuModuleVhp garde;
    private Throwable refus;

    @Etantdonné("l'établissement {string} rattaché à un tenant de la plateforme VHP")
    public void rattache(String code) {
        garde = new GardeDuModuleVhp(new RattachementsVhp(Map.of(new IdentifiantEtablissement(code), TENANT)),
                plateforme);
    }

    @Etantdonné("le module SAD {string} pour ce tenant")
    public void module(String etat) {
        if ("actif".equals(etat)) {
            plateforme.activer(TENANT);
        }
    }

    @Etantdonné("la plateforme VHP {string}")
    public void plateforme(String etat) {
        plateforme.enPanne("en panne".equals(etat));
    }

    @Etantdonné("la plateforme VHP non branchée")
    public void nonBranchee() {
        garde = GardeDuModuleVhp.eteinte();
    }

    @Quand("une intervenante de {string} se sert de Télésoin")
    public void intervenante(String code) {
        seServir(code, Role.ROLE_TS_INTERVENANT);
    }

    @Quand("le compte d'exploitation, hébergé à {string}, se sert de Télésoin")
    public void exploitation(String code) {
        seServir(code, Role.ROLE_TS_SUPER_ADMIN);
    }

    private void seServir(String code, Role role) {
        refus = catchThrowable(() -> garde.exigerOuvert(new IdentifiantEtablissement(code), Set.of(role)));
    }

    @Quand("Télésoin {string} publie son manifeste")
    public void publie(String version) {
        PublierLeManifesteVhp publier = new PublierLeManifesteVhp(new ComposerLeManifesteVhp("SAD",
                new ComposerLeManifesteVhp.Declarations(MODULES, CatalogueDesPermissions.depuis(MODULES).composables(),
                        PlanDeNavigation.constituer(MODULES, List.of()),
                        () -> new VersionDeLApplication(version, Optional.empty(), Optional.empty()))), plateforme);
        refus = catchThrowable(publier::executer);
    }

    @Alors("l'accès est {string}")
    public void decision(String attendue) {
        switch (attendue) {
            case "admis" -> assertThat(refus).isNull();
            case "refusé, réessayer" -> assertThat(refus).isInstanceOfSatisfying(AccesVhpRefuse.class,
                    ferme -> assertThat(ferme.estPassager()).isTrue());
            case "refusé, voir l'administration" -> assertThat(refus).isInstanceOfSatisfying(AccesVhpRefuse.class,
                    ferme -> assertThat(ferme.estPassager()).isFalse());
            default -> throw new IllegalArgumentException("Décision inconnue : " + attendue);
        }
    }

    @Alors("la plateforme VHP n'a pas été interrogée")
    public void nonInterrogee() {
        assertThat(plateforme.lectures()).isZero();
    }

    @Alors("la publication échoue")
    public void echec() {
        assertThat(refus).isInstanceOf(PublicationVhpImpossible.class);
        assertThat(plateforme.manifeste()).isEmpty();
    }

    @Alors("le catalogue VHP porte le manifeste {string}")
    public void auCatalogue(String version) {
        assertThat(plateforme.manifeste().orElseThrow().identite().version()).isEqualTo(version);
    }
}
