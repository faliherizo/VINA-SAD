package ca.vinaitsolution.telesoin.application.bdd.libelle;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.PreferencesDeLangueEnMemoire;
import ca.vinaitsolution.telesoin.application.libelle.ChoisirLaLangueDuProfil;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.Map;
import java.util.Set;

/** Étapes de « La langue de l'interface retenue au profil » (US-483, CE-01 à CE-05), sur doubles en mémoire. */
public class EtapesDeLaLangueDuProfil {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final CatalogueDesLibelles CATALOGUE = CatalogueDesLibelles.constituer(Map.of(
            LangueDeLibelle.FRANCAIS, Map.of(new CleDeLibelle("ecran.accueil.titre"), "Bonjour"),
            new LangueDeLibelle("en"), Map.of(new CleDeLibelle("ecran.accueil.titre"), "Hello")));

    private final PreferencesDeLangueEnMemoire depot = new PreferencesDeLangueEnMemoire()
            .avecCompte(ICI, "inf.tremblay").avecCompte(ICI, "dr.gagnon");
    private final ChoisirLaLangueDuProfil cas = new ChoisirLaLangueDuProfil(CATALOGUE, depot);
    private String personne;
    private RuntimeException refus;

    private static ContexteAutorisation de(String personne) {
        return new ContexteAutorisation(personne, ICI, Set.of(), Set.of());
    }

    @Etantdonné("la personne {string} sans préférence de langue")
    public void sansPreference(String personne) {
        this.personne = personne;
    }

    @Etantdonné("la personne {string} qui préfère {string}")
    public void quiPrefere(String personne, String langue) {
        this.personne = personne;
        cas.choisir(de(personne), langue);
    }

    @Quand("{string} choisit la langue {string}")
    public void choisit(String personne, String langue) {
        try {
            cas.choisir(de(personne), langue);
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    @Alors("elle n'a aucune préférence de langue")
    public void aucunePreference() {
        assertThat(cas.lire(de(personne)).langue()).isNull();
    }

    @Alors("la préférence de langue de {string} est {string}")
    public void preference(String personne, String langue) {
        assertThat(cas.lire(de(personne)).langue()).isEqualTo(langue);
    }

    @Alors("la langue effective de {string} pour un navigateur {string} est {string}")
    public void langueEffective(String personne, String navigateur, String langue) {
        assertThat(cas.langueEffective(de(personne), navigateur).code()).isEqualTo(langue);
    }

    @Alors("le choix est refusé parce que {string}")
    public void refuse(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }
}
