package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Synchronisation et consultation du catalogue des modules (US-103)")
class CatalogueDesModulesApplicationTest {

    private static final Instant T0 = Instant.parse("2026-11-16T12:00:00Z");

    /** Double fidèle au contrat : remplacement par clé, aucune suppression. */
    private static final class CatalogueEnMemoire implements DepotCatalogueDesModules {
        final Map<CleDeModule, ModuleAuCatalogue> lignes = new TreeMap<>();
        int ecritures;

        @Override
        public List<ModuleAuCatalogue> tous() {
            return List.copyOf(lignes.values());
        }

        @Override
        public void enregistrer(List<ModuleAuCatalogue> nouvelles) {
            ecritures++;
            nouvelles.forEach(ligne -> lignes.put(ligne.cle(), ligne));
        }
    }

    private final CatalogueEnMemoire depot = new CatalogueEnMemoire();

    private static CatalogueDesModules catalogue(String... cles) {
        return CatalogueDesModules.constituer(java.util.Arrays.stream(cles)
                .map(cle -> DescripteurDeModule.declarer(cle, "1.0", Set.of(), Set.of(cle), false))
                .toList());
    }

    private SynchroniserLeCatalogue synchroniser(CatalogueDesModules catalogue, Instant a) {
        return new SynchroniserLeCatalogue(catalogue, depot, cle -> java.util.Optional.of("libellé"),
                Clock.fixed(a, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("deux démarrages de la même version écrivent les mêmes lignes")
    void idempotent() {
        synchroniser(catalogue("identite", "usager"), T0).executer();
        List<ModuleAuCatalogue> apresPremier = depot.tous();

        List<ModuleAuCatalogue> retires =
                synchroniser(catalogue("identite", "usager"), T0.plusSeconds(60)).executer();

        assertThat(depot.tous()).isEqualTo(apresPremier);
        assertThat(retires).isEmpty();
    }

    @Test
    @DisplayName("signale les modules qu'une nouvelle version ne déclare plus, sans les effacer")
    void signaleLesRetraits() {
        synchroniser(catalogue("identite", "usager"), T0).executer();

        List<ModuleAuCatalogue> retires =
                synchroniser(catalogue("identite"), T0.plusSeconds(60)).executer();

        assertThat(retires).extracting(module -> module.cle().valeur()).containsExactly("usager");
        assertThat(depot.tous()).hasSize(2);
    }

    @Test
    @DisplayName("un module déclaré sans libellé traduit empêche la synchronisation, sans rien écrire")
    void libelleManquant() {
        SynchroniserLeCatalogue sansTraduction = new SynchroniserLeCatalogue(catalogue("usager"),
                depot, cle -> java.util.Optional.empty(), Clock.fixed(T0, ZoneOffset.UTC));

        assertThatThrownBy(sansTraduction::executer)
                .isInstanceOf(LibelleManquant.class)
                .hasMessageContaining("module.usager.libelle");
        assertThat(depot.ecritures).isZero();
    }

    @Test
    @DisplayName("un module retiré sans traduction s'affiche sous sa clé, sans casser le catalogue")
    void retireSansTraduction() {
        synchroniser(catalogue("identite", "ancien"), T0).executer();
        synchroniser(catalogue("identite"), T0.plusSeconds(60)).executer();
        ConsulterLeCatalogue consulter = new ConsulterLeCatalogue(depot,
                cle -> cle.contains("ancien") ? java.util.Optional.empty()
                        : java.util.Optional.of("Identité"), catalogue("identite"));
        ContexteAutorisation exploitant = new ContexteAutorisation("exploitation",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));

        assertThat(consulter.executer(exploitant))
                .extracting(ConsulterLeCatalogue.VueModule::libelle)
                .containsExactly("ancien", "Identité");
        assertThat(consulter.executer(exploitant).get(0).permissions()).isEmpty();
        assertThat(consulter.executer(exploitant).get(0).reglages()).isEmpty();
    }

    @Test
    @DisplayName("l'exploitant lit le catalogue traduit, avec permissions, référentiels et réglages; personne d'autre")
    void consultation() {
        CatalogueDesModules declare = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("usager", "1.0", Set.of(), Set.of("usager"), false)
                        .avecPermissions("usagers.inscrire")
                        .avecReferentiels("sexe")
                        .avecConfiguration(ChampDeConfiguration.entier("delaiJours", 1, 30, 7))));
        synchroniser(declare, T0).executer();
        ConsulterLeCatalogue consulter = new ConsulterLeCatalogue(depot,
                cle -> java.util.Optional.of("« " + cle + " »"), declare);
        ContexteAutorisation exploitant = new ContexteAutorisation("exploitation",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
        ContexteAutorisation administration = new ContexteAutorisation("admin",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

        assertThat(consulter.executer(exploitant)).containsExactly(new ConsulterLeCatalogue.VueModule(
                "usager", "« module.usager.libelle »", "1.0", List.of(), false, T0, null,
                List.of("usager.usagers.inscrire"), List.of("sexe"),
                List.of(new VueChamp("delaiJours", "integer", true, "7", 1L, 30L, List.of(), "delaiJours"))));
        assertThatThrownBy(() -> consulter.executer(administration)).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("ADR-0204 — l'établissement lit le nom des modules en vigueur, sans leurs permissions; l'intervenant non")
    void libellesPourLEtablissement() {
        synchroniser(catalogue("identite", "ancien"), T0).executer();
        synchroniser(catalogue("identite", "usager"), T0.plusSeconds(60)).executer();
        ConsulterLeCatalogue consulter = new ConsulterLeCatalogue(depot,
                cle -> cle.contains("usager") ? java.util.Optional.empty()
                        : java.util.Optional.of("Identité"), catalogue("identite", "usager"));
        ContexteAutorisation administration = new ContexteAutorisation("admin",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        ContexteAutorisation intervenante = new ContexteAutorisation("inf",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));

        assertThat(consulter.libellesPourMonEtablissement(administration)).containsExactly(
                new ConsulterLeCatalogue.LibelleDeModule("identite", "Identité"),
                new ConsulterLeCatalogue.LibelleDeModule("usager", "usager"));
        assertThatThrownBy(() -> consulter.libellesPourMonEtablissement(intervenante))
                .isInstanceOf(AccesRefuse.class);
    }
}
