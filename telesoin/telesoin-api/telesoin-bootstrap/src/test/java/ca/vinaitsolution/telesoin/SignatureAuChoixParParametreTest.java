package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.VoiesDeSignatureRetenues;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignatureNonOfferte;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/**
 * US-636 (ADR-0242) — la composition de la signature au choix : l'ordre de résolution, du paramètre de l'établissement
 * en vigueur à la signature interne, et les voies que l'écran propose selon la configuration.
 */
@DisplayName("US-636 — signature au choix : interne ou VinaSign, par paramètre de l'établissement (ADR-0242)")
class SignatureAuChoixParParametreTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T15:00:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("CN");
    private static final IdentifiantEtablissement BAS_SAINT_LAURENT = new IdentifiantEtablissement("BS");
    private static final String PREFIXE = "telesoin.signature-electronique";

    private final ConfigurationSignatureElectronique configuration = new ConfigurationSignatureElectronique();
    private final List<ValeurDeParametre> valeurs = new ArrayList<>();
    private final List<String> etablissements = new ArrayList<>();
    private final DepotParametres depot = new DepotParametres() {
        @Override
        public List<ValeurDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
            List<ValeurDeParametre> retenues = new ArrayList<>();
            for (int i = 0; i < valeurs.size(); i++) {
                if (etablissements.get(i).equals(etablissement.code()) && valeurs.get(i).module().equals(module)) {
                    retenues.add(valeurs.get(i));
                }
            }
            return retenues;
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, ValeurDeParametre valeur) {
            etablissements.add(etablissement.code());
            valeurs.add(valeur);
        }
    };
    private final ParametresDEtablissement parametres = new ParametresDEtablissement(
            CatalogueDesModules.constituer(List.of(new ConfigurationModules().modulePlateforme())), depot, HORLOGE);

    private static MockEnvironment avecVinaSign() throws Exception {
        KeyPairGenerator generateur = KeyPairGenerator.getInstance("RSA");
        generateur.initialize(2048);
        String pem = "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder().encodeToString(
                generateur.generateKeyPair().getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----";
        return new MockEnvironment()
                .withProperty(PREFIXE + ".vinasign.serveur", "https://vinasign.test")
                .withProperty(PREFIXE + ".vinasign.emetteur", "https://vinasign.test")
                .withProperty(PREFIXE + ".vinasign.client-id", "telesoin")
                .withProperty(PREFIXE + ".vinasign.cle-privee", pem)
                .withProperty(PREFIXE + ".vinasign.origine-signataire", "https://signer.vinasign.test");
    }

    private void retenir(IdentifiantEtablissement etablissement, UsageDeSignature usage, String voie) {
        depot.ajouter(etablissement, new ValeurDeParametre(new CleDeModule("plateforme"), usage.parametre(), voie,
                LocalDate.EPOCH, "admin", Instant.EPOCH));
    }

    private FournisseursDeSignatureElectronique fournisseurs(MockEnvironment environnement) {
        return configuration.fournisseursDeSignatureElectronique(environnement, HORLOGE, voies(environnement),
                configuration.exigencesDHorodatage(parametres));
    }

    private VoiesDeSignatureRetenues voies(MockEnvironment environnement) {
        return configuration.voiesDeSignatureRetenues(parametres, configuration.offreDesVoiesDeSignature(environnement));
    }

    @Test
    @DisplayName("sceau : paramètre en vigueur, puis propriété de l'établissement, puis propriété globale, puis interne")
    void ordreDeResolution() throws Exception {
        MockEnvironment environnement = avecVinaSign().withProperty(PREFIXE + ".par-etablissement.CN", "vinasign");
        assertThat(fournisseurs(new MockEnvironment()).pour(BAS_SAINT_LAURENT).fournisseur()).isEqualTo("interne");
        assertThat(fournisseurs(environnement).pour(BAS_SAINT_LAURENT).fournisseur()).isEqualTo("interne");
        assertThat(fournisseurs(environnement.withProperty(PREFIXE + ".fournisseur", "vinasign"))
                .pour(BAS_SAINT_LAURENT).fournisseur()).as("propriété globale").isEqualTo("vinasign");
        assertThat(fournisseurs(environnement).pour(CAPITALE).fournisseur()).as("propriété de l'établissement")
                .isEqualTo("vinasign");

        retenir(CAPITALE, UsageDeSignature.SCEAU, "interne");
        retenir(BAS_SAINT_LAURENT, UsageDeSignature.SCEAU, "plateforme");

        assertThat(fournisseurs(environnement).pour(CAPITALE).fournisseur()).as("le paramètre l'emporte")
                .isEqualTo("interne");
        assertThat(fournisseurs(environnement).pour(BAS_SAINT_LAURENT).fournisseur()).isEqualTo("vinasign");
    }

    @Test
    @DisplayName("VinaSign retenu puis retiré de la configuration : refusé, jamais scellé en silence par l'interne")
    void voieRetireeDeLaConfiguration() {
        retenir(CAPITALE, UsageDeSignature.SCEAU, "vinasign");

        assertThatThrownBy(() -> fournisseurs(new MockEnvironment()).pour(CAPITALE))
                .isInstanceOf(VoieDeSignatureNonOfferte.class).hasMessageContaining("signatureFournisseur");
    }

    @Test
    @DisplayName("signature personnelle et sur place : le paramètre retient ou retire VinaSign, sans propriété")
    void enPersonneEtSurPlace() throws Exception {
        MockEnvironment environnement = avecVinaSign();
        VoiesDeSignatureRetenues voies = voies(environnement);
        var personnelles = configuration.signaturesPersonnelles(environnement, HORLOGE, voies);
        var surPlace = configuration.signaturesSurPlace(personnelles, environnement, voies);
        assertThat(personnelles.reglage(CAPITALE)).isEmpty();
        assertThat(surPlace.offre(CAPITALE)).isEmpty();

        retenir(CAPITALE, UsageDeSignature.PERSONNELLE, "vinasign");
        retenir(CAPITALE, UsageDeSignature.SUR_PLACE, "vinasign");

        assertThat(personnelles.reglage(CAPITALE).orElseThrow().origine()).isEqualTo("https://signer.vinasign.test");
        assertThat(surPlace.offre(CAPITALE).orElseThrow().fournisseur()).isEqualTo("vinasign");
    }

    @Test
    @DisplayName("l'écran ne propose VinaSign que s'il est configuré, pour chaque usage selon ce qu'il exige")
    void voiesProposees() throws Exception {
        var plateforme = new ConfigurationModules().modulePlateforme();
        var sceau = plateforme.parametres().champ("signatureFournisseur").orElseThrow();
        var surPlace = plateforme.parametres().champ("signatureSurPlaceFournisseur").orElseThrow();
        CleDeModule module = plateforme.cle();

        assertThat(sceau.defaut()).isEqualTo("plateforme");
        assertThat(configuration.valeursOffertes(configuration.offreDesVoiesDeSignature(new MockEnvironment()))
                .parmi(module, sceau)).containsExactly("plateforme", "interne");
        MockEnvironment sansOrigine = avecVinaSign().withProperty(PREFIXE + ".vinasign.origine-signataire", "");
        var offertes = configuration.valeursOffertes(configuration.offreDesVoiesDeSignature(sansOrigine));
        assertThat(offertes.parmi(module, sceau)).containsExactly("plateforme", "interne", "vinasign");
        assertThat(offertes.parmi(module, surPlace)).as("en personne, VinaSign exige l'origine de son interface")
                .containsExactly("plateforme", "interne");
    }
}
