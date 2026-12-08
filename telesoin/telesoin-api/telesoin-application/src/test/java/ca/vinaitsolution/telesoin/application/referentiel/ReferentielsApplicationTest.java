package ca.vinaitsolution.telesoin.application.referentiel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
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
import java.util.Optional;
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
    private final GardeDesModules garde = new GardeDesModules(MODULES, modules, vise -> HORLOGE);
    private final TraductionDesLibelles traduction =
            cle -> cle.equals("referentiel.categorie.libelle") ? java.util.Optional.of("Catégories") : java.util.Optional.empty();
    private final AdministrerLesReferentiels administrer = new AdministrerLesReferentiels(chargement, garde, traduction);
    private final ConsulterLesReferentiels consulter = new ConsulterLesReferentiels(chargement, garde, traduction);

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
    @DisplayName("US-564 : la valeur de départ qu'une version ajoute rejoint l'établissement déjà semé, une seule fois")
    void complementDeLaSemence() {
        Referentiel categories = chargement.charger(GIM, "categorie");
        IdentifiantValeur aide = categories.parCode("AIDE").orElseThrow().id();
        depot.enregistrer(Referentiel.de(TYPES.type("sous-categorie"), GIM, List.of()).ajouter(
                new IdentifiantValeur(new UUID(9, 1)), new SaisieDeValeur("REPAS", Libelles.francais("Repas"), Map.of(),
                        aide, null), Optional.of(categories)));
        lignes.get(GIM.code() + "categorie").values().removeIf(valeur -> valeur.code().equals("SOINS"));

        assertThat(administrer.valeurs(ADMINISTRATION, "sous-categorie")).extracting(VueValeur::code)
                .as("le parent manquant est complété d'abord, puis la valeur qui en relève")
                .containsExactly("REPAS", "PANSEMENT");
        assertThat(administrer.valeurs(ADMINISTRATION, "categorie")).extracting(VueValeur::code)
                .containsExactly("AIDE", "SOINS");
        int apresComplement = ecritures;
        administrer.valeurs(ADMINISTRATION, "sous-categorie");
        assertThat(ecritures).as("rien ne manque plus : aucune écriture").isEqualTo(apresComplement);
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
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Une valeur de « Catégories » est obligatoire.");
        assertThatThrownBy(() -> consulter.exigerActive(GIM, "sans-libelle", null))
                .as("sans libellé livré, le refus nomme la clé plutôt que rien")
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Une valeur de « sans-libelle » est obligatoire.");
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

    @org.junit.jupiter.api.Nested
    @DisplayName("Échange en tableau : export, import tout ou rien (DYN-03)")
    class Echange {

        private final EchangerLesReferentiels echanger = new EchangerLesReferentiels(chargement, garde);

        private EchangerLesReferentiels.LigneLue ligne(int numero, String... paires) {
            Map<String, String> champs = new java.util.LinkedHashMap<>();
            champs.put("code", "");
            champs.put("libelle_fr", "");
            for (int i = 0; i < paires.length; i += 2) {
                champs.put(paires[i], paires[i + 1]);
            }
            return new EchangerLesReferentiels.LigneLue(numero, champs);
        }

        @Test
        @DisplayName("l'export donne les colonnes fixes, puis les attributs; le parent par son code, l'état en oui/non")
        void exporter() {
            administrer.desactiver(ADMINISTRATION, "categorie", id("categorie", "AIDE"));
            EchangerLesReferentiels.Tableau categories = echanger.exporter(ADMINISTRATION, "categorie");
            assertThat(categories.entetes()).containsExactly("code", "libelle_fr", "libelle_en", "actif", "parent",
                    "code_externe", "estClinique");
            assertThat(categories.lignes()).containsExactly(
                    List.of("SOINS", "Soins", "", "oui", "", "", "true"),
                    List.of("AIDE", "Aide", "Help", "non", "", "", "false"));
            assertThat(echanger.exporter(ADMINISTRATION, "sous-categorie").lignes().getFirst().get(4)).isEqualTo("SOINS");
        }

        @Test
        @DisplayName("crée, modifie, laisse tel quel; désactive sans supprimer; la simulation n'écrit rien")
        void importer() {
            administrer.types(ADMINISTRATION);
            int avant = ecritures;
            List<EchangerLesReferentiels.LigneLue> fichier = List.of(
                    ligne(2, "code", "SOINS", "libelle_fr", "Soins", "estClinique", "true"),
                    ligne(3, "code", "AIDE", "libelle_fr", "Aide à domicile", "libelle_en", "Home help", "actif", "non"),
                    ligne(4, "code", "REPIT", "libelle_fr", "Répit", "estClinique", "false", "code_externe", "R-01"));

            EchangerLesReferentiels.Rapport simulation = echanger.importer(ADMINISTRATION, "categorie", fichier, true);
            assertThat(simulation.applique()).isFalse();
            assertThat(simulation.lignes()).extracting(EchangerLesReferentiels.LigneDuRapport::issue).containsExactly(
                    EchangerLesReferentiels.Issue.INCHANGEE, EchangerLesReferentiels.Issue.MODIFIEE,
                    EchangerLesReferentiels.Issue.CREEE);
            assertThat(ecritures).isEqualTo(avant);

            EchangerLesReferentiels.Rapport rapport = echanger.importer(ADMINISTRATION, "categorie", fichier, false);
            assertThat(rapport.applique()).isTrue();
            assertThat(rapport.nombre(EchangerLesReferentiels.Issue.CREEE)).isEqualTo(1);
            List<VueValeur> valeurs = administrer.valeurs(ADMINISTRATION, "categorie");
            assertThat(valeurs).extracting(VueValeur::code).containsExactly("SOINS", "AIDE", "REPIT");
            assertThat(valeurs.get(1).active()).isFalse();
            assertThat(valeurs.get(1).libelleAnglais()).isEqualTo("Home help");
            assertThat(valeurs.get(2).codeExterne()).isEqualTo("R-01");

            EchangerLesReferentiels.Rapport reactive = echanger.importer(ADMINISTRATION, "categorie",
                    List.of(ligne(2, "code", "AIDE", "libelle_fr", "Aide à domicile", "libelle_en", "Home help",
                            "actif", "oui")), false);
            assertThat(reactive.lignes().getFirst().issue()).isEqualTo(EchangerLesReferentiels.Issue.MODIFIEE);
            assertThat(administrer.valeurs(ADMINISTRATION, "categorie").get(1).active()).isTrue();
        }

        @Test
        @DisplayName("une ligne refusée : rien n'est enregistré, et chaque refus dit sa raison")
        void toutOuRien() {
            administrer.types(ADMINISTRATION);
            int avant = ecritures;
            EchangerLesReferentiels.Rapport rapport = echanger.importer(ADMINISTRATION, "sous-categorie", List.of(
                    ligne(2, "code", "BAIN", "libelle_fr", "Bain", "parent", "SOINS"),
                    ligne(3, "code", "BAIN", "libelle_fr", "Bain encore", "parent", "SOINS"),
                    ligne(4, "code", "LESSIVE", "libelle_fr", "Lessive", "parent", "MENAGE"),
                    ligne(5, "code", "VISITE", "libelle_fr", "", "parent", "SOINS"),
                    ligne(6, "code", "TOILETTE", "libelle_fr", "Toilette", "parent", "SOINS", "actif", "peut-être"),
                    ligne(7, "code", "soins minuscules", "libelle_fr", "X", "parent", "SOINS")), false);

            assertThat(rapport.applique()).isFalse();
            assertThat(ecritures).isEqualTo(avant);
            assertThat(rapport.lignes()).extracting(EchangerLesReferentiels.LigneDuRapport::issue).containsExactly(
                    EchangerLesReferentiels.Issue.CREEE, EchangerLesReferentiels.Issue.REFUSEE,
                    EchangerLesReferentiels.Issue.REFUSEE, EchangerLesReferentiels.Issue.REFUSEE,
                    EchangerLesReferentiels.Issue.REFUSEE, EchangerLesReferentiels.Issue.REFUSEE);
            assertThat(rapport.lignes()).extracting(EchangerLesReferentiels.LigneDuRapport::raison).containsExactly(
                    null, "Le code « BAIN » figure deux fois dans le fichier.", "Valeur parente inconnue : « MENAGE ».",
                    "Le libellé français est obligatoire.", "« actif » vaut « oui » ou « non », non « peut-être ».",
                    rapport.lignes().get(5).raison());
            assertThat(rapport.lignes().get(5).raison()).contains("Code de valeur invalide");
            assertThat(echanger.importer(ADMINISTRATION, "categorie",
                    List.of(ligne(2, "code", "SOINS", "libelle_fr", "Soins", "estClinique", "peut-être")), false)
                    .lignes().getFirst().issue()).isEqualTo(EchangerLesReferentiels.Issue.REFUSEE);
        }

        @Test
        @DisplayName("refuse un fichier sans colonne obligatoire, un module non offert, un rôle sans la permission")
        void refus() {
            Map<String, String> sansLibelle = Map.of("code", "X");
            assertThatThrownBy(() -> echanger.importer(ADMINISTRATION, "categorie",
                    List.of(new EchangerLesReferentiels.LigneLue(2, sansLibelle)), false))
                    .hasMessageContaining("Colonne « libelle_fr » absente");
            assertThatThrownBy(() -> echanger.importer(ADMINISTRATION, "categorie",
                    List.of(new EchangerLesReferentiels.LigneLue(2, Map.of("libelle_fr", "X"))), false))
                    .hasMessageContaining("Colonne « code » absente");
            assertThatThrownBy(() -> echanger.exporter(ADMINISTRATION, "periode")).isInstanceOf(ModuleInactif.class);
            assertThatThrownBy(() -> echanger.exporter(en(Role.ROLE_TS_INTERVENANT), "categorie"))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.AccesRefuse.class);
            assertThat(echanger.importer(ADMINISTRATION, "categorie", List.of(), false).applique()).isTrue();
        }
    }
}
