package ca.vinaitsolution.telesoin.application.referentiel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.VueChamp;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.referentiel.CatalogueDesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Référentiels : administration et consultation (US-202, US-203)")
class ReferentielsApplicationTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-03-16T15:00:00Z"), ZoneOffset.UTC);

    private static final CatalogueDesModules MODULES = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("referentiel", "1", Set.of(), Set.of("referentiel"), true),
            DescripteurDeModule.declarer("sad", "1", Set.of("referentiel"), Set.of("sad"), false)
                    .avecReferentiels("categorie", "sous-categorie"),
            DescripteurDeModule.declarer("rapports", "1", Set.of("referentiel"), Set.of("rapport"), false)
                    .avecReferentiels("periode")));

    private static final CatalogueDesReferentiels TYPES = CatalogueDesReferentiels.constituer(MODULES, List.of(
            TypeDeReferentiel.declarer("categorie", "sad")
                    .attribut(ChampDeConfiguration.booleen("estClinique", false))
                    .valeurs(SemenceDeValeur.de("SOINS", "Soins").avec("estClinique", "true"),
                            SemenceDeValeur.de("AIDE", "Aide").enAnglais("Help")),
            TypeDeReferentiel.declarer("sous-categorie", "sad").sous("categorie")
                    .valeurs(SemenceDeValeur.de("PANSEMENT", "Pansement").sous("SOINS")),
            TypeDeReferentiel.declarer("periode", "rapports")
                    .valeurs(SemenceDeValeur.de("MOIS", "Mois"))));

    /** Double fidèle au contrat : insère ou met à jour, ne retire rien; compte les écritures. */
    private final Map<String, Map<UUID, ValeurDeReferentiel>> lignes = new HashMap<>();
    private int ecritures;
    private final DepotReferentiels depot = new DepotReferentiels() {
        @Override
        public List<ValeurDeReferentiel> valeurs(IdentifiantEtablissement etablissement, String type) {
            return List.copyOf(lignes.getOrDefault(etablissement.code() + type, Map.of()).values());
        }

        @Override
        public void enregistrer(Referentiel referentiel) {
            ecritures++;
            Map<UUID, ValeurDeReferentiel> parId = lignes.computeIfAbsent(
                    referentiel.etablissement().code() + referentiel.type().cle(), cle -> new HashMap<>());
            referentiel.valeurs().forEach(valeur -> parId.put(valeur.id().valeur(), valeur));
        }
    };

    /** L'établissement a « sad »; « rapports » ne lui est pas offert. */
    private final DepotModulesDuTenant modules = new DepotModulesDuTenant() {
        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return ModulesDuTenant.aucun(etablissement).activer(new CleDeModule("sad"),
                    LocalDate.parse("2027-01-01"), MODULES);
        }

        @Override
        public void enregistrer(ModulesDuTenant modulesDuTenant) {
            throw new UnsupportedOperationException();
        }
    };

    private final AtomicLong compteur = new AtomicLong();
    private final ChargementDesReferentiels chargement =
            new ChargementDesReferentiels(TYPES, depot, () -> new UUID(7, compteur.incrementAndGet()));
    private final GardeDesModules garde = new GardeDesModules(MODULES, modules, HORLOGE);
    private final AdministrerLesReferentiels administrer = new AdministrerLesReferentiels(chargement, garde,
            cle -> cle.equals("referentiel.categorie.libelle") ? java.util.Optional.of("Catégories") : java.util.Optional.empty());
    private final ConsulterLesReferentiels consulter = new ConsulterLesReferentiels(chargement, garde);

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("essai", GIM, Set.of(), EnumSet.of(role));
    }

    private static final ContexteAutorisation ADMINISTRATION = en(Role.ROLE_TS_ADMINISTRATION);

    private UUID id(String type, String code) {
        return UUID.fromString(administrer.valeurs(ADMINISTRATION, type).stream()
                .filter(valeur -> valeur.code().equals(code)).findFirst().orElseThrow().id());
    }

    @Test
    @DisplayName("ne montre que les types des modules offerts, semés à la première lecture, une seule fois")
    void types() {
        List<AdministrerLesReferentiels.VueType> types = administrer.types(ADMINISTRATION);

        assertThat(types).extracting(AdministrerLesReferentiels.VueType::cle)
                .containsExactly("categorie", "sous-categorie");
        assertThat(types.getFirst().attributs()).extracting(VueChamp::cle).containsExactly("estClinique");
        assertThat(types.getFirst().valeurs()).isEqualTo(2);
        assertThat(types.getFirst().actives()).isEqualTo(2);
        assertThat(types.get(1).parent()).isEqualTo("categorie");
        assertThat(types).extracting(AdministrerLesReferentiels.VueType::libelle)
                .as("libellé traduit, sa clé à défaut").containsExactly("Catégories", "sous-categorie");
        int apresPremiereLecture = ecritures;
        administrer.types(ADMINISTRATION);
        assertThat(ecritures).as("un référentiel déjà semé ne l'est pas de nouveau").isEqualTo(apresPremiereLecture);
    }

    @Test
    @DisplayName("ajoute, renomme, réordonne, désactive puis réactive — sans jamais retirer de valeur")
    void cycleDAdministration() {
        VueValeur ajoutee = administrer.ajouter(ADMINISTRATION, "categorie", new SaisieDeValeur("TRANSPORT",
                new Libelles("Transport", "Transportation"), Map.of(), null, "ICLSC-9"));
        UUID id = UUID.fromString(ajoutee.id());
        assertThat(ajoutee.ordre()).isEqualTo(2);
        assertThat(ajoutee.attributs()).containsEntry("estClinique", "false");
        assertThat(ajoutee.libelleAnglais()).isEqualTo("Transportation");
        assertThat(ajoutee.codeExterne()).isEqualTo("ICLSC-9");

        assertThat(administrer.modifier(ADMINISTRATION, "categorie", id, new SaisieDeValeur(null,
                Libelles.francais("Transport adapté"), Map.of(), null, null)).libelleFrancais())
                .isEqualTo("Transport adapté");
        assertThat(administrer.deplacer(ADMINISTRATION, "categorie", id, 0)).extracting(VueValeur::code)
                .containsExactly("TRANSPORT", "SOINS", "AIDE");
        assertThat(administrer.desactiver(ADMINISTRATION, "categorie", id).active()).isFalse();
        assertThat(administrer.valeurs(ADMINISTRATION, "categorie")).hasSize(3);
        assertThat(consulter.options(ADMINISTRATION, "categorie", null, "fr")).extracting(VueValeur::code)
                .containsExactly("SOINS", "AIDE");
        assertThat(administrer.reactiver(ADMINISTRATION, "categorie", id).active()).isTrue();
    }

    @Test
    @DisplayName("une liste dépendante se filtre par le parent choisi; son parent est vérifié")
    void dependante() {
        UUID soins = id("categorie", "SOINS");
        UUID aide = id("categorie", "AIDE");

        administrer.ajouter(ADMINISTRATION, "sous-categorie", new SaisieDeValeur("REPAS", Libelles.francais("Repas"),
                Map.of(), new IdentifiantValeur(aide), null));

        assertThat(consulter.options(ADMINISTRATION, "sous-categorie", soins, "fr")).extracting(VueValeur::code)
                .containsExactly("PANSEMENT");
        assertThat(consulter.options(ADMINISTRATION, "sous-categorie", aide, "fr")).extracting(VueValeur::code)
                .containsExactly("REPAS");
        assertThat(consulter.options(ADMINISTRATION, "sous-categorie", aide, "fr").getFirst().parent())
                .isEqualTo(aide.toString());
    }

    @Test
    @DisplayName("la lecture suit la langue, résout une valeur désactivée, refuse un module non offert")
    void consultation() {
        ContexteAutorisation intervenante = en(Role.ROLE_TS_INTERVENANT);
        UUID aide = id("categorie", "AIDE");

        assertThat(consulter.options(intervenante, "categorie", null, "en")).extracting(VueValeur::libelle)
                .containsExactly("Soins", "Help");
        administrer.desactiver(ADMINISTRATION, "categorie", aide);
        assertThat(consulter.resolveur(GIM, "categorie").apply(new IdentifiantValeur(aide)).active()).isFalse();
        assertThatThrownBy(() -> consulter.options(intervenante, "periode", null, "fr"))
                .isInstanceOf(ModuleInactif.class);
    }

    @Test
    @DisplayName("un cas d'utilisation n'accepte qu'une valeur active; il résout en lot pour ses vues")
    void exigerActive() {
        UUID aide = id("categorie", "AIDE");
        assertThat(consulter.exigerActive(GIM, "categorie", aide).code()).isEqualTo("AIDE");
        assertThat(consulter.resolveur(GIM, "categorie").apply(new IdentifiantValeur(aide)).code())
                .isEqualTo("AIDE");

        administrer.desactiver(ADMINISTRATION, "categorie", aide);
        assertThatThrownBy(() -> consulter.exigerActive(GIM, "categorie", aide))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("« Aide » est désactivée");
        assertThatThrownBy(() -> consulter.exigerActive(GIM, "categorie", null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("obligatoire");
    }

    @Test
    @DisplayName("seule l'administration de l'établissement administre; un module non offert n'est pas administrable")
    void refus() {
        assertThatThrownBy(() -> administrer.types(en(Role.ROLE_TS_PILOTAGE))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> administrer.valeurs(en(Role.ROLE_TS_SUPER_ADMIN), "categorie"))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> administrer.valeurs(ADMINISTRATION, "periode")).isInstanceOf(ModuleInactif.class);
        assertThat(garde.estActif(ADMINISTRATION, new CleDeModule("referentiel"))).isTrue();
        assertThat(garde.estActif(ADMINISTRATION, new CleDeModule("rapports"))).isFalse();
        assertThatThrownBy(() -> garde.exigerActif(ADMINISTRATION, new CleDeModule("rapports")))
                .isInstanceOf(ModuleInactif.class);
    }
}
