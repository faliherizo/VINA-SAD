package ca.vinaitsolution.telesoin.application.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesParametres;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.plateforme.VueChamp;
import ca.vinaitsolution.telesoin.application.signature.ChoixDuFournisseurParParametre;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.ScellementDesArchivesParLeFournisseur;
import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.application.signature.ValeursOffertesDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.application.signature.VoiesDeSignatureParParametre;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Étapes de « Signature au choix : interne ou fournisseur tiers, par paramètre » (US-636, CE-01 à CE-06). */
public class EtapesDeLaSignatureAuChoix {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T15:00:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin.gim", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true)
                    .avecParametres(VoiesDeSignatureParParametre.champs(SignatureElectroniqueDEssai.FOURNISSEUR)
                            .toArray(ChampDeConfiguration[]::new))));
    private static final DepotModulesDuTenant MODULES = new DepotModulesDuTenant() {
        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return ModulesDuTenant.aucun(etablissement);
        }

        @Override
        public void enregistrer(ModulesDuTenant modulesDuTenant) {
            throw new UnsupportedOperationException();
        }
    };

    private final ParametresDEssai depot = new ParametresDEssai(HORLOGE);
    private final ParametresDEtablissement parametres = new ParametresDEtablissement(CATALOGUE, depot, HORLOGE);
    private final List<SceauElectronique> sceaux = new ArrayList<>();
    private boolean tiersConfigure;
    private List<GererLesParametres.VueModule> consultes;
    private RuntimeException refus;

    @Etantdonné("une plateforme où le fournisseur tiers est configuré")
    public void avecTiers() {
        tiersConfigure = true;
    }

    @Etantdonné("une plateforme où aucun fournisseur tiers n'est configuré")
    public void sansTiers() {
        tiersConfigure = false;
    }

    @Etantdonné("le fournisseur tiers est retiré de la configuration")
    public void retirerLeTiers() {
        tiersConfigure = false;
    }

    @Etantdonné("l'administration a fixé la voie {string} au paramètre {string}")
    @Quand("l'administration fixe la voie {string} au paramètre {string}")
    public void fixer(String voie, String parametre) {
        tenter(() -> gerer().fixer(ADMINISTRATION, VoiesDeSignatureParParametre.MODULE, parametre, voie, null));
    }

    @Quand("l'administration consulte ses paramètres")
    public void consulter() {
        consultes = gerer().lister(ADMINISTRATION);
    }

    @Quand("l'établissement exporte un dossier")
    public void exporter() {
        tenter(() -> new ScellementDesArchivesParLeFournisseur(fournisseurs()).sceller(ICI,
                "manifeste".getBytes(StandardCharsets.UTF_8)).ifPresent(sceaux::add));
    }

    @Alors("le manifeste est scellé par {string}")
    public void scellePar(String fournisseur) {
        assertThat(refus).isNull();
        assertThat(sceaux).extracting(SceauElectronique::fournisseur).containsExactly(fournisseur);
    }

    @Alors("les voies proposées au paramètre {string} sont {string}")
    public void voiesProposees(String parametre, String voies) {
        VueChamp champ = consultes.getFirst().champs().stream().filter(candidat -> candidat.cle().equals(parametre))
                .findFirst().orElseThrow();
        assertThat(String.join(", ", champ.choix())).isEqualTo(voies);
    }

    @Alors("la voie est refusée : {string}")
    public void refusDit(String texte) {
        assertThat(refus).isNotNull().hasMessageContaining(texte);
    }

    @Alors("rien n'est inscrit à l'historique des paramètres")
    public void historiqueVide() {
        assertThat(parametres.charger(ICI, VoiesDeSignatureParParametre.MODULE).historique()).isEmpty();
    }

    @Alors("aucun manifeste n'est scellé")
    public void aucunSceau() {
        assertThat(sceaux).isEmpty();
    }

    private OffreDesVoiesDeSignature offre() {
        return OffreDesVoiesDeSignature.de(tiersConfigure
                ? Map.of(UsageDeSignature.SCEAU, Set.of(SignatureElectroniqueDEssai.FOURNISSEUR)) : Map.of());
    }

    private GererLesParametres gerer() {
        return new GererLesParametres(parametres, depot, new GererLesParametres.Declarations(CATALOGUE,
                cle -> Optional.empty(), new ValeursOffertesDesVoiesDeSignature(offre())),
                new GardeDesModules(CATALOGUE, MODULES, vise -> HORLOGE));
    }

    /** La composition de la plateforme : la configuration ne nomme aucun fournisseur, l'interne par défaut. */
    private FournisseursDeSignatureElectronique fournisseurs() {
        List<ServiceDeSignatureElectronique> offerts = new ArrayList<>(List.of(new SignatureAuthentifieeInterne(HORLOGE)));
        if (tiersConfigure) {
            offerts.add(new SignatureElectroniqueDEssai(HORLOGE));
        }
        return new FournisseursDeSignatureElectronique(offerts, new ChoixDuFournisseurParParametre(
                new VoiesDeSignatureParParametre(parametres, offre()),
                etablissement -> SignatureAuthentifieeInterne.FOURNISSEUR));
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
