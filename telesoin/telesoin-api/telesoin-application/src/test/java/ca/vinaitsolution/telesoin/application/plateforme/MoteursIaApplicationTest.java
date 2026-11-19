package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.ChoisirLeMoteurIa.DemandeDeChoix;
import ca.vinaitsolution.telesoin.application.plateforme.ExporterLInventaireDeLIa.InventaireDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.PerimetreDeLIa.DeclarationDeSysteme;
import ca.vinaitsolution.telesoin.application.plateforme.PerimetreDeLIa.VueSystemeDIa;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcritDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurHorsDuCanada;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurIaInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDeLaDecisionIa;
import ca.vinaitsolution.telesoin.domain.plateforme.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriquesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TermesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Devis 20.3, 21.1, 21.2, 21.4 (ADR-0027) — la plateforme offre des moteurs; l'établissement retient le
 * sien, sous autorisation pour un modèle; aucun moteur hors du Canada n'est offert ni sollicité; l'inventaire
 * et les fiches s'exportent du registre tel qu'il sert ce jour-là.
 */
@DisplayName("Moteurs d'IA par établissement, verrou de souveraineté et inventaire (Devis 20.3, 21.x)")
class MoteursIaApplicationTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-03-16T15:00:00Z"), QUEBEC);
    private static final LocalDate AUJOURDHUI = LocalDate.parse("2027-03-16");
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement BSL = new IdentifiantEtablissement("SQ-BSL");
    private static final CleDeModule EDUCATION = new CleDeModule("education");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme", "tenant"), true),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"), false)));

    private static final MoteurDIa REGLES = new MoteurDIa("interpretation-local", "Règles locales v1",
            "plateforme", LieuDeTraitement.dansLaPlateforme(), false, false);
    /** Moteur d'essai : fournisseur et région fictifs, nommés comme tels. */
    private static final MoteurDIa MODELE = new MoteurDIa("interpretation-essai", "Modèle d'essai v1",
            "Fournisseur d'essai (fictif)", new LieuDeTraitement("CA", "Région d'essai (fictive)"), true, true);
    private static final MoteurDIa ALERTES = new MoteurDIa("alertes-local", "Règles de seuil", "plateforme",
            LieuDeTraitement.dansLaPlateforme(), false, false);

    private static final TraductionDesLibelles TRADUCTION = cle -> Optional.of("« " + cle + " »");

    /** Ajout seul, comme l'adaptateur JDBC. */
    private static final class ChoixEnMemoire implements DepotChoixDesMoteursIa {
        final Map<IdentifiantEtablissement, List<ChoixDeMoteurIa>> lignes = new HashMap<>();

        @Override
        public ChoixDesMoteursIa de(IdentifiantEtablissement etablissement) {
            return new ChoixDesMoteursIa(etablissement, lignes.getOrDefault(etablissement, List.of()));
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, ChoixDeMoteurIa choix) {
            lignes.computeIfAbsent(etablissement, cle -> new ArrayList<>()).add(choix);
        }
    }

    private static final class AutorisationsEnMemoire implements DepotAutorisationsIa {
        final Map<IdentifiantEtablissement, List<AutorisationIa>> registres = new HashMap<>();

        @Override
        public RegistreDesAutorisationsIa de(IdentifiantEtablissement etablissement) {
            return new RegistreDesAutorisationsIa(etablissement, registres.getOrDefault(etablissement, List.of()));
        }

        @Override
        public void inscrire(IdentifiantEtablissement etablissement, AutorisationIa autorisation) {
            registres.computeIfAbsent(etablissement, cle -> new ArrayList<>()).add(autorisation);
        }

        @Override
        public void ajouterDecision(UUID autorisation, DecisionDeLOrganisme decision) {
            registres.values().forEach(liste -> liste.replaceAll(courante -> courante.identifiant().equals(autorisation)
                    ? courante.decider(decision, decision.effectifDu()) : courante));
        }
    }

    private final ChoixEnMemoire choix = new ChoixEnMemoire();
    private final AutorisationsEnMemoire autorisations = new AutorisationsEnMemoire();
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final DepotModulesDuTenant modules = new DepotModulesDuTenant() {
        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return new ModulesDuTenant(etablissement, Map.of(), autorisations.de(etablissement));
        }

        @Override
        public void enregistrer(ModulesDuTenant etat) {
            throw new UnsupportedOperationException("lecture seule ici");
        }
    };

    private static MoteursDIa.Offert<MoteurDIa> offert(MoteurDIa moteur) {
        return new MoteursDIa.Offert<>(moteur, Function.identity());
    }

    private final MoteursDIa<MoteurDIa> interpretation = new MoteursDIa<>("interpretation",
            List.of(offert(REGLES), offert(MODELE)), choix, autorisations, vise -> HORLOGE);
    private final MoteursDIa<MoteurDIa> alertes = new MoteursDIa<>("alertes", List.of(offert(ALERTES)), choix,
            autorisations, vise -> HORLOGE);
    private final PerimetreDeLIa perimetre = new PerimetreDeLIa(CATALOGUE, List.of(
            new DeclarationDeSysteme("interpretation", EDUCATION, interpretation),
            new DeclarationDeSysteme("alertes", EDUCATION, alertes)), TRADUCTION);
    private final ChoisirLeMoteurIa choisir = new ChoisirLeMoteurIa(perimetre, choix, autorisations, vise -> HORLOGE);
    private final ConsulterLaGouvernanceDeLIa consulter =
            new ConsulterLaGouvernanceDeLIa(etablissements, modules, perimetre, vise -> HORLOGE);
    private final ExporterLInventaireDeLIa exporter = new ExporterLInventaireDeLIa(consulter, vise -> HORLOGE);

    {
        etablissements.enregistrer(Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH));
    }

    private static ContexteAutorisation administration(String... permissions) {
        return new ContexteAutorisation("admin.gim", GIM, Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION))
                .avecPermissions(Set.of(permissions));
    }

    private static final ContexteAutorisation ADMINISTRATION =
            administration(ChoisirLeMoteurIa.PERMISSION, "plateforme.gouvernance-ia.consulter");

    /** Une autorisation écrite en vigueur depuis le début du mois, inscrite au registre de GIM. */
    private UUID autoriser() {
        UUID identifiant = UUID.randomUUID();
        autorisations.inscrire(GIM, new AutorisationIa(identifiant, new TermesDeLAutorisationIa(
                new EcritDeLOrganisme("ESSAI-2027-014", LocalDate.parse("2027-03-01")),
                new PeriodeDeValidite(LocalDate.parse("2027-03-01"), null),
                new RubriquesDeLAutorisationIa("Aide à l'interprétation par un modèle", "Mesures", Set.of(),
                        "Revue professionnelle", "Fournisseur d'essai (fictif)", "Canada"), null),
                new TraceDeSaisie("exploitation", Instant.parse("2027-03-01T15:00:00Z")), List.of()));
        return identifiant;
    }

    private static DemandeDeChoix demande(MoteurDIa moteur, LocalDate effectifDu) {
        return new DemandeDeChoix(moteur.cle(), effectifDu, "Décision du comité de direction");
    }

    @Nested
    @DisplayName("verrou de souveraineté au démarrage (20.3)")
    class AuDemarrage {

        @Test
        @DisplayName("un moteur offert hors du Canada empêche de constituer l'offre : la plateforme ne démarre pas")
        void horsDuCanada() {
            MoteurDIa ailleurs = new MoteurDIa("interpretation-ailleurs", "Modèle m", "Fournisseur f",
                    new LieuDeTraitement("US", "Virginie"), true, true);
            List<MoteursDIa.Offert<MoteurDIa>> offerts = List.of(offert(REGLES), offert(ailleurs));

            assertThatThrownBy(() -> new MoteursDIa<>("interpretation", offerts, choix, autorisations, vise -> HORLOGE))
                    .isInstanceOf(MoteurHorsDuCanada.class).hasMessageContaining("(US, Virginie)");
        }

        @Test
        @DisplayName("un système nomme sa clé, offre au moins un moteur, et jamais deux fois le même")
        void offreValide() {
            List<MoteursDIa.Offert<MoteurDIa>> deuxFois = List.of(offert(REGLES), offert(REGLES));
            assertThatThrownBy(() -> new MoteursDIa<>("interpretation", deuxFois, choix, autorisations, vise -> HORLOGE))
                    .isInstanceOf(MoteurIaInvalide.class).hasMessageContaining("offert deux fois");
            assertThatThrownBy(() -> new MoteursDIa<MoteurDIa>("interpretation", List.of(), choix, autorisations,
                    vise -> HORLOGE)).isInstanceOf(MoteurIaInvalide.class);
            assertThatThrownBy(() -> new MoteursDIa<MoteurDIa>("interpretation", null, choix, autorisations,
                    vise -> HORLOGE)).isInstanceOf(MoteurIaInvalide.class);
            List<MoteursDIa.Offert<MoteurDIa>> un = List.of(offert(REGLES));
            assertThatThrownBy(() -> new MoteursDIa<>(" ", un, choix, autorisations, vise -> HORLOGE))
                    .isInstanceOf(MoteurIaInvalide.class);
            assertThatThrownBy(() -> new MoteursDIa<>(null, un, choix, autorisations, vise -> HORLOGE))
                    .isInstanceOf(MoteurIaInvalide.class);
            assertThatThrownBy(() -> new MoteursDIa.Offert<MoteurDIa>(null, Function.identity()))
                    .isInstanceOf(MoteurIaInvalide.class);
            assertThatThrownBy(() -> new MoteursDIa.Offert<>(REGLES, null)).isInstanceOf(MoteurIaInvalide.class);
        }
    }

    @Nested
    @DisplayName("moteur retenu et verrous à l'usage")
    class ALUsage {

        @Test
        @DisplayName("sans choix, le premier offert sert, sans registre; la plateforme l'offre parmi d'autres")
        void parDefaut() {
            assertThat(interpretation.systeme()).isEqualTo("interpretation");
            assertThat(interpretation.offerts()).containsExactly(REGLES, MODELE);
            assertThat(interpretation.offreUnChoix()).isTrue();
            assertThat(alertes.offreUnChoix()).isFalse();
            assertThat(interpretation.offert("interpretation-essai")).contains(MODELE);
            assertThat(interpretation.offert("inconnu")).isEmpty();
            assertThat(interpretation.retenuPour(GIM)).isEqualTo(REGLES);
            assertThat(interpretation.empechementPour(GIM)).isEmpty();
            assertThat(interpretation.exigerPour(GIM, "refusé")).isEqualTo(REGLES);
            assertThat(interpretation.instancePour(GIM)).isEqualTo(REGLES);
            assertThat(interpretation.choixNonOffertPour(GIM)).isEmpty();
            assertThat(interpretation.historiquePour(GIM)).isEmpty();
        }

        @Test
        @DisplayName("un modèle retenu ne sert que sous une autorisation en vigueur; le retrait l'arrête aussitôt")
        void modeleSousAutorisation() {
            UUID autorisation = autoriser();
            choisir.choisir(ADMINISTRATION, "interpretation", demande(MODELE, null));
            assertThat(interpretation.retenuPour(GIM)).isEqualTo(MODELE);
            assertThat(interpretation.retenuPour(BSL)).as("un autre établissement garde les règles").isEqualTo(REGLES);
            assertThat(interpretation.exigerPour(GIM, "refusé")).isEqualTo(MODELE);

            autorisations.ajouterDecision(autorisation, new DecisionDeLOrganisme(NatureDeLaDecisionIa.RETRAIT,
                    new EcritDeLOrganisme("ESSAI-2027-031", AUJOURDHUI), AUJOURDHUI, "Retrait",
                    new TraceDeSaisie("exploitation", HORLOGE.instant())));

            assertThat(interpretation.empechementPour(GIM)).hasValueSatisfying(raison ->
                    assertThat(raison).contains("« ESSAI-2027-014 » a été retirée"));
            assertThatThrownBy(() -> interpretation.exigerPour(GIM, "Lecture refusée"))
                    .isInstanceOf(AutorisationIaRequise.class).hasMessageStartingWith("Lecture refusée");
            assertThat(interpretation.instancePour(GIM)).as("dire qui rédigerait reste possible").isEqualTo(MODELE);
        }

        @Test
        @DisplayName("un choix qui nomme un moteur que la plateforme n'offre plus : moins d'IA, et l'écart est dit")
        void choixNonOffert() {
            choix.ajouter(GIM, new ChoixDeMoteurIa("interpretation", "interpretation-retire", AUJOURDHUI, "ancien",
                    new TraceDeSaisie("admin", HORLOGE.instant())));

            assertThat(interpretation.retenuPour(GIM)).isEqualTo(REGLES);
            assertThat(interpretation.choixNonOffertPour(GIM)).contains("interpretation-retire");
            assertThat(perimetre.usagesPour(GIM).getFirst().moteurs().choixNonOffert())
                    .isEqualTo("interpretation-retire");
        }

        @Test
        @DisplayName("un système à moteur unique ne lit aucun choix")
        void unique() {
            MoteursDIa<MoteurDIa> seul = MoteursDIa.unique("guide", REGLES, Function.identity(), null, vise -> HORLOGE);
            assertThat(seul.offreUnChoix()).isFalse();
            assertThat(seul.historiquePour(GIM)).isEmpty();
            assertThat(seul.exigerPour(GIM, "refusé")).isEqualTo(REGLES);
        }
    }

    @Nested
    @DisplayName("choix par l'établissement")
    class Choix {

        @Test
        @DisplayName("un modèle ne se retient pas sans autorisation à la date d'effet; une fois inscrite, il se retient")
        void modele() {
            assertThatThrownBy(() -> choisir.choisir(ADMINISTRATION, "interpretation", demande(MODELE, null)))
                    .isInstanceOf(AutorisationIaRequise.class)
                    .hasMessageContaining("Le moteur « Modèle d'essai v1 » ne peut pas être retenu")
                    .hasMessageContaining("aucune autorisation écrite");
            assertThat(choix.lignes).isEmpty();

            autoriser();
            PerimetreDeLIa.VueChoixDeMoteurIa vue = choisir.choisir(ADMINISTRATION, "interpretation",
                    demande(MODELE, null));

            assertThat(vue.moteur()).isEqualTo("interpretation-essai");
            assertThat(vue.effectifDu()).as("aujourd'hui, au calendrier de l'établissement").isEqualTo(AUJOURDHUI);
            assertThat(vue.saisiPar()).isEqualTo("admin.gim");
            assertThat(vue.saisiA()).isEqualTo(HORLOGE.instant());
            assertThat(vue.motif()).isEqualTo("Décision du comité de direction");
            assertThat(choix.de(GIM).historique("interpretation")).hasSize(1);
        }

        @Test
        @DisplayName("revenir aux règles locales est toujours permis, à partir d'une date future comprise")
        void retourAuxRegles() {
            choisir.choisir(ADMINISTRATION, "interpretation", demande(REGLES, AUJOURDHUI.plusDays(7)));

            assertThat(interpretation.historiquePour(GIM)).singleElement()
                    .extracting(ChoixDeMoteurIa::effectifDu).isEqualTo(AUJOURDHUI.plusDays(7));
            assertThat(interpretation.retenuPour(GIM)).isEqualTo(REGLES);
        }

        @Test
        @DisplayName("refus : sans permission, système inconnu, moteur unique, moteur non offert, demande vide, rétroactif")
        void refus() {
            ContexteAutorisation consultation = administration("plateforme.gouvernance-ia.consulter");
            assertThatThrownBy(() -> choisir.choisir(consultation, "interpretation", demande(REGLES, null)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> choisir.choisir(ADMINISTRATION, "inconnu", demande(REGLES, null)))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("« inconnu »");
            assertThatThrownBy(() -> choisir.choisir(ADMINISTRATION, "alertes", demande(ALERTES, null)))
                    .isInstanceOf(MoteurIaInvalide.class).hasMessageContaining("rien à choisir");
            assertThatThrownBy(() -> choisir.choisir(ADMINISTRATION, "interpretation", demande(ALERTES, null)))
                    .isInstanceOf(MoteurIaInvalide.class).hasMessageContaining("pas offert pour « interpretation »");
            assertThatThrownBy(() -> choisir.choisir(ADMINISTRATION, "interpretation", null))
                    .isInstanceOf(MoteurIaInvalide.class).hasMessageContaining("motif");
            assertThatThrownBy(() -> choisir.choisir(ADMINISTRATION, "interpretation",
                    demande(REGLES, AUJOURDHUI.minusDays(1)))).hasMessageContaining("rétroactivement");
            assertThatThrownBy(() -> choisir.choisir(ADMINISTRATION, "interpretation",
                    new DemandeDeChoix(REGLES.cle(), null, " "))).hasMessageContaining("se motive");
            assertThat(choix.lignes).as("aucun refus n'a laissé de trace au registre des choix").isEmpty();
        }
    }

    @Nested
    @DisplayName("registre des usages, fiches et inventaire (21.1, 21.2, 21.4)")
    class Inventaire {

        @Test
        @DisplayName("chaque système porte son nom, sa fiche complète, le moteur retenu et les moteurs offerts")
        void fiches() {
            autoriser();
            choisir.choisir(ADMINISTRATION, "interpretation", demande(MODELE, null));

            VueSystemeDIa systeme = perimetre.usagesPour(GIM).getFirst();
            assertThat(systeme.nom()).isEqualTo("« ia.systeme.interpretation.nom »");
            assertThat(systeme.fiche().resultats()).isEqualTo("« ia.systeme.interpretation.resultats »");
            assertThat(systeme.fiche().limites()).isEqualTo("« ia.systeme.interpretation.limites »");
            assertThat(systeme.fiche().decisions()).isEqualTo("« ia.systeme.interpretation.decisions »");
            assertThat(systeme.fiche().supervision()).isEqualTo("« ia.systeme.interpretation.supervision »");
            assertThat(systeme.fiche().evaluation()).isEqualTo("« ia.systeme.interpretation.evaluation »");
            assertThat(systeme.moteur()).isEqualTo("Modèle d'essai v1");
            assertThat(systeme.assujettissement()).isEqualTo("PAR_SON_MOTEUR");
            assertThat(systeme.soumisALAutorisation()).isTrue();
            assertThat(systeme.moteurs().retenu().fournisseur()).isEqualTo("Fournisseur d'essai (fictif)");
            assertThat(systeme.moteurs().retenu().pays()).isEqualTo("CA");
            assertThat(systeme.moteurs().retenu().region()).isEqualTo("Région d'essai (fictive)");
            assertThat(systeme.moteurs().offerts()).hasSize(2);
            assertThat(systeme.moteurs().offreUnChoix()).isTrue();
            assertThat(systeme.moteurs().choix()).singleElement().satisfies(ligne ->
                    assertThat(ligne.moteur()).isEqualTo("interpretation-essai"));
            assertThat(systeme.moteurs().empechement()).isNull();
            assertThat(systeme.moteurs().choixNonOffert()).isNull();

            VueSystemeDIa regles = perimetre.usagesPour(BSL).getFirst();
            assertThat(regles.assujettissement()).isEqualTo("AUCUN_REGLES_DETERMINISTES");
            assertThat(regles.moteurs().retenu().cle()).isEqualTo("interpretation-local");
            assertThat(perimetre.moteursDu("alertes")).isPresent();
            assertThat(perimetre.moteursDu("inconnu")).isEmpty();
        }

        @Test
        @DisplayName("l'inventaire exporté dit le jour, les systèmes, les tiers une seule fois, et le registre")
        void export() {
            autoriser();
            InventaireDeLIa inventaire = exporter.exporter(ADMINISTRATION);

            assertThat(inventaire.etablissement()).isEqualTo("SQ-GIM");
            assertThat(inventaire.jour()).isEqualTo(AUJOURDHUI);
            assertThat(inventaire.produitA()).isEqualTo(HORLOGE.instant());
            assertThat(inventaire.situation()).isEqualTo("AUTORISEE");
            assertThat(inventaire.systemes()).extracting(VueSystemeDIa::cle).containsExactly("interpretation", "alertes");
            assertThat(inventaire.tiers()).as("seuls les moteurs dont des données sortent du parc")
                    .extracting(PerimetreDeLIa.VueMoteurIa::cle).containsExactly("interpretation-essai");
            assertThat(inventaire.autorisations()).singleElement()
                    .extracting(VueAutorisationIa::reference).isEqualTo("ESSAI-2027-014");
        }

        @Test
        @DisplayName("les tiers se dédoublonnent et se trient par fournisseur, puis par clé")
        void tiersTries() {
            MoteurDIa autre = new MoteurDIa("assistant-essai", "Autre modèle", "Autre fournisseur (fictif)",
                    new LieuDeTraitement("CA", "Région d'essai (fictive)"), true, true);
            MoteursDIa<MoteurDIa> assistant = new MoteursDIa<>("assistant",
                    List.of(offert(REGLES), offert(MODELE), offert(autre)), choix, autorisations, vise -> HORLOGE);
            PerimetreDeLIa deux = new PerimetreDeLIa(CATALOGUE, List.of(
                    new DeclarationDeSysteme("interpretation", EDUCATION, interpretation),
                    new DeclarationDeSysteme("assistant", EDUCATION, assistant)), TRADUCTION);
            ExporterLInventaireDeLIa export = new ExporterLInventaireDeLIa(
                    new ConsulterLaGouvernanceDeLIa(etablissements, modules, deux, vise -> HORLOGE), vise -> HORLOGE);

            assertThat(export.exporter(ADMINISTRATION).tiers()).extracting(PerimetreDeLIa.VueMoteurIa::cle)
                    .containsExactly("assistant-essai", "interpretation-essai");
        }

        @Test
        @DisplayName("sans la permission de consulter la gouvernance, aucun inventaire")
        void reserve() {
            ContexteAutorisation sansPermission = administration();
            assertThatThrownBy(() -> exporter.exporter(sansPermission)).isInstanceOf(AccesRefuse.class);
            assertThatCode(() -> exporter.exporter(ADMINISTRATION)).doesNotThrowAnyException();
        }
    }
}
