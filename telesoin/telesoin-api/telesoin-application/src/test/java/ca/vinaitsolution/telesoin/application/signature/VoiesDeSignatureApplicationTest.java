package ca.vinaitsolution.telesoin.application.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesParametres;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.plateforme.VueChamp;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametreNonOfferte;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignatureNonOfferte;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("US-636 — signature au choix : interne ou VinaSign, par paramètre de l'établissement (ADR-0242)")
class VoiesDeSignatureApplicationTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T15:00:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final String VINASIGN = "vinasign";
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true)
                    .avecParametres(Stream.concat(Stream.of(ChampDeConfiguration.entier("journalPeriodeParDefautJours",
                                    1, 90, 7)), VoiesDeSignatureParParametre.champs(VINASIGN).stream())
                            .toArray(ChampDeConfiguration[]::new))));
    private static final OffreDesVoiesDeSignature SANS_VINASIGN = OffreDesVoiesDeSignature.de(Map.of());
    private static final OffreDesVoiesDeSignature AVEC_VINASIGN = OffreDesVoiesDeSignature.de(Map.of(
            UsageDeSignature.SCEAU, Set.of(VINASIGN), UsageDeSignature.PERSONNELLE, Set.of(VINASIGN),
            UsageDeSignature.SUR_PLACE, Set.of(VINASIGN)));
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin.gim", GIM, Set.of(),
            EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

    private final ParametresDEssai depot = new ParametresDEssai(HORLOGE);
    private final ParametresDEtablissement parametres = new ParametresDEtablissement(CATALOGUE, depot, HORLOGE);

    private VoiesDeSignatureRetenues voies(OffreDesVoiesDeSignature offre) {
        return new VoiesDeSignatureParParametre(parametres, offre);
    }

    private void retenir(UsageDeSignature usage, String voie) {
        depot.avec(GIM, VoiesDeSignatureParParametre.MODULE, usage.parametre(), voie);
    }

    private GererLesParametres gerer(OffreDesVoiesDeSignature offre) {
        DepotModulesDuTenant modules = new DepotModulesDuTenant() {
            @Override
            public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
                return ModulesDuTenant.aucun(etablissement);
            }

            @Override
            public void enregistrer(ModulesDuTenant modulesDuTenant) {
                throw new UnsupportedOperationException();
            }
        };
        return new GererLesParametres(parametres, depot, new GererLesParametres.Declarations(CATALOGUE,
                cle -> Optional.empty(), new ValeursOffertesDesVoiesDeSignature(offre)),
                new GardeDesModules(CATALOGUE, modules, vise -> HORLOGE));
    }

    @Test
    @DisplayName("déclare un paramètre par usage, « plateforme » par défaut, puis « interne » et les fournisseurs connus")
    void declaration() {
        assertThat(VoiesDeSignatureParParametre.champs(VINASIGN)).extracting(ChampDeConfiguration::cle)
                .containsExactly("signatureFournisseur", "signaturePersonnelleFournisseur",
                        "signatureSurPlaceFournisseur");
        assertThat(VoiesDeSignatureParParametre.champs(VINASIGN)).allSatisfy(champ -> {
            assertThat(champ.defaut()).isEqualTo("plateforme");
            assertThat(champ.choix()).containsExactly("plateforme", "interne", VINASIGN);
        });
    }

    @Test
    @DisplayName("rien de fixé : chaque usage s'en remet à la configuration de la plateforme")
    void rienDeFixe() {
        for (UsageDeSignature usage : UsageDeSignature.values()) {
            assertThat(voies(SANS_VINASIGN).retenue(GIM, usage)).isEqualTo(VoieDeSignature.SELON_LA_PLATEFORME);
            assertThat(VoiesDeSignatureRetenues.selonLaPlateforme().retenue(GIM, usage))
                    .isEqualTo(VoieDeSignature.SELON_LA_PLATEFORME);
        }
    }

    @Test
    @DisplayName("la voie fixée et offerte est retenue; fixée puis retirée de la configuration, elle est refusée")
    void voieFixee() {
        retenir(UsageDeSignature.SCEAU, VINASIGN);
        retenir(UsageDeSignature.PERSONNELLE, "interne");

        assertThat(voies(AVEC_VINASIGN).retenue(GIM, UsageDeSignature.SCEAU)).isEqualTo(new VoieDeSignature(VINASIGN));
        assertThat(voies(SANS_VINASIGN).retenue(GIM, UsageDeSignature.PERSONNELLE)).isEqualTo(VoieDeSignature.INTERNE);
        assertThatThrownBy(() -> voies(SANS_VINASIGN).retenue(GIM, UsageDeSignature.SCEAU))
                .isInstanceOf(VoieDeSignatureNonOfferte.class).hasMessageContaining("signatureFournisseur");
    }

    @Test
    @DisplayName("sceau : le paramètre l'emporte; « plateforme » laisse décider la configuration")
    void sceau() {
        ChoixDuFournisseurDeSignature configuration = etablissement -> "selon-la-configuration";

        assertThat(new ChoixDuFournisseurParParametre(voies(AVEC_VINASIGN), configuration).fournisseurDe(GIM))
                .isEqualTo("selon-la-configuration");
        retenir(UsageDeSignature.SCEAU, "interne");
        assertThat(new ChoixDuFournisseurParParametre(voies(AVEC_VINASIGN), configuration).fournisseurDe(GIM))
                .isEqualTo(SignatureAuthentifieeInterne.FOURNISSEUR);
        retenir(UsageDeSignature.SCEAU, VINASIGN);
        assertThat(new ChoixDuFournisseurParParametre(voies(AVEC_VINASIGN), configuration).fournisseurDe(GIM))
                .isEqualTo(VINASIGN);
    }

    @Test
    @DisplayName("signature personnelle : « interne » la retire, VinaSign l'exige à son réglage, sinon la configuration")
    void personnelle() {
        ReglageDeSignaturePersonnelle configuree = new ReglageDeSignaturePersonnelle("autre", NiveauDeSignature.SIMPLE,
                "https://autre.test");
        ReglagesDeSignaturePersonnelle reglages = (etablissement, fournisseur) -> new ReglageDeSignaturePersonnelle(
                fournisseur, NiveauDeSignature.RENFORCE, "https://signer.test");
        ChoixDeLaSignaturePersonnelle choix = new ChoixDeLaSignaturePersonnelleParParametre(voies(AVEC_VINASIGN),
                etablissement -> Optional.of(configuree), reglages);

        assertThat(choix.pour(GIM)).contains(configuree);
        retenir(UsageDeSignature.PERSONNELLE, "interne");
        assertThat(choix.pour(GIM)).isEmpty();
        retenir(UsageDeSignature.PERSONNELLE, VINASIGN);
        assertThat(choix.pour(GIM).orElseThrow().fournisseur()).isEqualTo(VINASIGN);
        assertThat(choix.pour(GIM).orElseThrow().niveau()).isEqualTo(NiveauDeSignature.RENFORCE);
    }

    @Test
    @DisplayName("signature sur place : « interne » fait signer sur l'appareil, VinaSign la recueille, sinon la "
            + "configuration")
    void surPlace() {
        ChoixDeLaSignatureSurPlace choix = new ChoixDeLaSignatureSurPlaceParParametre(voies(AVEC_VINASIGN),
                etablissement -> Optional.of("selon-la-configuration"));

        assertThat(choix.fournisseurDe(GIM)).contains("selon-la-configuration");
        retenir(UsageDeSignature.SUR_PLACE, "interne");
        assertThat(choix.fournisseurDe(GIM)).isEmpty();
        retenir(UsageDeSignature.SUR_PLACE, VINASIGN);
        assertThat(choix.fournisseurDe(GIM)).contains(VINASIGN);
    }

    @Test
    @DisplayName("l'écran ne propose que les voies offertes; les autres paramètres gardent tous leurs choix")
    void ecranSansVinaSign() {
        List<GererLesParametres.VueModule> modules = gerer(SANS_VINASIGN).lister(ADMINISTRATION);

        assertThat(champ(modules, "plateforme", "signatureFournisseur").choix()).containsExactly("plateforme", "interne");
        assertThat(champ(modules, "plateforme", "signatureFournisseur").defaut()).isEqualTo("plateforme");
        assertThat(champ(modules, "plateforme", "journalPeriodeParDefautJours").choix()).isEmpty();
        assertThat(champ(gerer(AVEC_VINASIGN).lister(ADMINISTRATION), "plateforme", "signatureSurPlaceFournisseur")
                .choix()).containsExactly("plateforme", "interne", VINASIGN);
        assertThat(new ValeursOffertesDesVoiesDeSignature(SANS_VINASIGN).parmi(new CleDeModule("rapports"),
                ChampDeConfiguration.choix("signatureFournisseur", "a", "a", "b")))
                .as("la même clé dans un autre module n'est pas une voie de signature").containsExactly("a", "b");
    }

    @Test
    @DisplayName("fixer une voie non offerte est refusé, sans rien inscrire; une voie offerte s'inscrit")
    void fixer() {
        assertThatThrownBy(() -> gerer(SANS_VINASIGN).fixer(ADMINISTRATION, "plateforme", "signatureFournisseur",
                VINASIGN, null)).isInstanceOf(ValeurDeParametreNonOfferte.class)
                .hasMessageContaining("[plateforme, interne]");
        assertThat(parametres.charger(GIM, "plateforme").historique()).isEmpty();

        assertThat(gerer(AVEC_VINASIGN).fixer(ADMINISTRATION, "plateforme", "signatureFournisseur", VINASIGN, null)
                .valeur()).isEqualTo(VINASIGN);
        assertThat(gerer(SANS_VINASIGN).fixer(ADMINISTRATION, "plateforme", "journalPeriodeParDefautJours", "30", null)
                .valeur()).isEqualTo("30");
        assertThat(voies(AVEC_VINASIGN).retenue(GIM, UsageDeSignature.SCEAU)).isEqualTo(new VoieDeSignature(VINASIGN));
    }

    private static VueChamp champ(List<GererLesParametres.VueModule> modules, String module, String cle) {
        return modules.stream().filter(vue -> vue.module().equals(module)).findFirst().orElseThrow().champs().stream()
                .filter(champ -> champ.cle().equals(cle)).findFirst().orElseThrow();
    }
}
