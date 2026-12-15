package ca.vinaitsolution.telesoin.application.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.signature.ExigencesDHorodatageParParametre;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Étapes de « Horodaté, ou simplement signé : une règle par document » (US-653, CE-01 à CE-07). */
public class EtapesDeLHorodatageDesDocuments {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T15:00:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final String MODULE = "plateforme";
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer(MODULE, "1", Set.of(), Set.of("plateforme"), true).avecParametres(
                    ExigencesDHorodatageParParametre.champs().toArray(ChampDeConfiguration[]::new))));

    private final ParametresDEssai depot = new ParametresDEssai(HORLOGE);
    private Optional<ServiceDeSignatureElectronique> autorite = Optional.empty();
    private SceauElectronique sceau;
    private RuntimeException refus;

    @Etantdonné("une plateforme où l'autorité d'horodatage répond")
    public void autoriteQuiRepond() {
        autorite = Optional.of(new SignatureElectroniqueDEssai(HORLOGE));
    }

    @Etantdonné("une plateforme où l'autorité d'horodatage est en panne")
    public void autoriteEnPanne() {
        SignatureElectroniqueDEssai enPanne = new SignatureElectroniqueDEssai(HORLOGE);
        enPanne.rendreIndisponible();
        autorite = Optional.of(enPanne);
    }

    @Etantdonné("une plateforme sans autorité d'horodatage")
    public void sansAutorite() {
        autorite = Optional.empty();
    }

    @Etantdonné("l'établissement a fixé {string} au paramètre {string}")
    public void fixer(String exigence, String parametre) {
        depot.avec(ICI, MODULE, parametre, exigence);
    }

    @Quand("on signe le document {string}")
    public void signer(String type) {
        FournisseursDeSignatureElectronique fournisseurs = new FournisseursDeSignatureElectronique(
                List.of(new SignatureAuthentifieeInterne(HORLOGE)),
                etablissement -> SignatureAuthentifieeInterne.FOURNISSEUR,
                new FournisseursDeSignatureElectronique.AutoriteDHorodatage(new ExigencesDHorodatageParParametre(
                        new ParametresDEtablissement(CATALOGUE, depot, HORLOGE)), autorite));
        try {
            sceau = fournisseurs.sceller(ICI, DocumentAHorodater.duType(new TypeDeDocument(type)),
                    EmpreinteDuContenu.de("nature=" + type + "\n"));
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    @Alors("le document est signé, sans horodatage")
    public void signeSeulement() {
        assertThat(refus).isNull();
        assertThat(sceau.fournisseur()).isEqualTo(SignatureAuthentifieeInterne.FOURNISSEUR);
        assertThat(sceau.horodate()).isFalse();
    }

    @Alors("le document est signé et horodaté par l'autorité")
    public void signeEtHorodate() {
        assertThat(refus).isNull();
        assertThat(sceau.fournisseur()).isEqualTo(SignatureElectroniqueDEssai.FOURNISSEUR);
        assertThat(sceau.horodate()).isTrue();
    }

    @Alors("rien n'est signé : {string}")
    public void rienDeSigne(String texte) {
        assertThat(sceau).isNull();
        assertThat(refus).isNotNull().hasMessageContaining(texte);
    }
}
