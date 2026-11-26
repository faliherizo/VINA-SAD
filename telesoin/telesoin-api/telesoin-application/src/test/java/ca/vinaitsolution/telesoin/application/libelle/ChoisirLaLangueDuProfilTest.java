package ca.vinaitsolution.telesoin.application.libelle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.PreferencesDeLangueEnMemoire;
import ca.vinaitsolution.telesoin.application.libelle.ChoisirLaLangueDuProfil.VueLangueDuProfil;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LibelleInvalide;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Langue de l'interface retenue au profil (critère 1.2, ADR-0120)")
class ChoisirLaLangueDuProfilTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private static final CatalogueDesLibelles CATALOGUE = CatalogueDesLibelles.constituer(Map.of(
            LangueDeLibelle.FRANCAIS, Map.of(new CleDeLibelle("ecran.accueil.titre"), "Bonjour"),
            ANGLAIS, Map.of(new CleDeLibelle("ecran.accueil.titre"), "Hello")));

    private final PreferencesDeLangueEnMemoire depot = new PreferencesDeLangueEnMemoire().avecCompte(ICI, "julie");
    private final ChoisirLaLangueDuProfil cas = new ChoisirLaLangueDuProfil(CATALOGUE, depot);

    private static ContexteAutorisation de(String personne) {
        return new ContexteAutorisation(personne, ICI, Set.of(), Set.of());
    }

    @Test
    @DisplayName("sans préférence : aucune langue retenue, les langues livrées offertes, le navigateur puis le français")
    void sansPreference() {
        assertThat(cas.lire(de("julie"))).isEqualTo(new VueLangueDuProfil(null, java.util.List.of("en", "fr")));
        assertThat(cas.langueEffective(de("julie"), "en-US,en;q=0.9")).isEqualTo(ANGLAIS);
        assertThat(cas.langueEffective(de("julie"), "de-DE")).isEqualTo(LangueDeLibelle.FRANCAIS);
        assertThat(cas.langueEffective(de("julie"), null)).isEqualTo(LangueDeLibelle.FRANCAIS);
    }

    @Test
    @DisplayName("la langue choisie est retenue, relue, et prime sur le navigateur — pour la personne seule")
    void choisir() {
        assertThat(cas.choisir(de("julie"), " EN ").langue()).isEqualTo("en");

        assertThat(cas.lire(de("julie")).langue()).isEqualTo("en");
        assertThat(cas.langueEffective(de("julie"), "fr-CA")).isEqualTo(ANGLAIS);
        assertThat(cas.langueEffective(de("marc"), "fr-CA")).isEqualTo(LangueDeLibelle.FRANCAIS);
    }

    @Test
    @DisplayName("une langue non livrée, ou mal formée, est refusée et rien n'est écrit")
    void langueNonOfferte() {
        assertThatThrownBy(() -> cas.choisir(de("julie"), "de"))
                .isInstanceOf(LibelleInvalide.class).hasMessageContaining("n'est pas offerte");
        assertThatThrownBy(() -> cas.choisir(de("julie"), "anglais")).isInstanceOf(LibelleInvalide.class);
        assertThat(cas.lire(de("julie")).langue()).isNull();
    }

    @Test
    @DisplayName("une préférence devenue non livrée est ignorée : le navigateur décide de nouveau")
    void preferenceRetiree() {
        depot.retenir(ICI, "julie", new LangueDeLibelle("de"));

        assertThat(cas.lire(de("julie")).langue()).isNull();
        assertThat(cas.langueEffective(de("julie"), "en")).isEqualTo(ANGLAIS);
    }

    @Test
    @DisplayName("sans compte qui porte l'identité, le choix est refusé comme introuvable")
    void sansCompte() {
        assertThatThrownBy(() -> cas.choisir(de("inconnu"), "en")).isInstanceOf(RessourceIntrouvable.class);
    }
}
