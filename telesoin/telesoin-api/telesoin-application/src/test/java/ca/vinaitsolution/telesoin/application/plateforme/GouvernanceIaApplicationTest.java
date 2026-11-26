package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLaGouvernanceDeLIa.VueGouvernanceIa;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesAutorisationsIa.DemandeDAutorisationIa;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesAutorisationsIa.DemandeDeDecisionIa;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CategorieDeRenseignements;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDeLaDecisionIa;
import ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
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
 * FONC-S13 (Contrat 10.26, ADR-0016) — le registre des autorisations gouverne l'activation et l'usage
 * du module d'IA, à travers les cas d'utilisation et la garde des modules.
 */
@DisplayName("Gouvernance de l'IA : registre, garde et consultation (FONC-S13)")
class GouvernanceIaApplicationTest {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-03-16T15:00:00Z"), QUEBEC);
    private static final LocalDate AUJOURDHUI = LocalDate.parse("2027-03-16");
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final CleDeModule IA = new CleDeModule("ia-assistance");
    private static final CleDeModule EDUCATION = new CleDeModule("education");
    private static final UUID PREMIERE = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme", "tenant"), true),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"), false),
            DescripteurDeModule.declarer("ia-assistance", "1", Set.of("education"), Set.of("assistance"), false)
                    .soumisALAutorisationIa()));

    /** Double fidèle au port : ajout seul. */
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

    /** Comme l'adaptateur JPA : l'état des modules porte le registre des autorisations. */
    private static final class ModulesEnMemoire implements DepotModulesDuTenant {
        final Map<IdentifiantEtablissement, Map<CleDeModule, ActivationDeModule>> activations = new HashMap<>();
        final DepotAutorisationsIa autorisations;

        ModulesEnMemoire(DepotAutorisationsIa autorisations) {
            this.autorisations = autorisations;
        }

        @Override
        public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
            return new ModulesDuTenant(etablissement, activations.getOrDefault(etablissement, Map.of()),
                    autorisations.de(etablissement));
        }

        @Override
        public void enregistrer(ModulesDuTenant modules) {
            activations.put(modules.etablissement(), modules.activations());
        }
    }

    private static final TraductionDesLibelles TRADUCTION = cle -> Optional.of("« " + cle + " »");

    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final AutorisationsEnMemoire autorisations = new AutorisationsEnMemoire();
    private final ModulesEnMemoire modules = new ModulesEnMemoire(autorisations);
    private final List<UUID> identifiants = new ArrayList<>(List.of(PREMIERE, UUID.randomUUID()));
    private final GererLesAutorisationsIa registre =
            new GererLesAutorisationsIa(etablissements, autorisations, vise -> HORLOGE, () -> identifiants.removeFirst());
    /** Un système servi par un seul moteur, tel qu'il se déclare. */
    private static PerimetreDeLIa.DeclarationDeSysteme declare(String cle, CleDeModule module, String signature,
                                                               boolean fondeSurUnModele, boolean transmet) {
        MoteurDIa moteur = new MoteurDIa(cle + "-essai", signature, "plateforme", LieuDeTraitement.dansLaPlateforme(),
                fondeSurUnModele, transmet);
        return new PerimetreDeLIa.DeclarationDeSysteme(cle, module,
                MoteursDIa.unique(cle, moteur, Function.identity(), new AutorisationsEnMemoire(), vise -> HORLOGE));
    }

    private final PerimetreDeLIa perimetre = new PerimetreDeLIa(CATALOGUE, List.of(
            declare("assistant", IA, "Assistant local (règles)", false, false),
            declare("interpretation", new CleDeModule("education"), "Rédacteur local", false, false)), TRADUCTION);
    private final ConsulterLaGouvernanceDeLIa consulter =
            new ConsulterLaGouvernanceDeLIa(etablissements, modules, perimetre, vise -> HORLOGE);
    private final GererLesModulesDuTenant gererLesModules =
            new GererLesModulesDuTenant(etablissements, modules, CATALOGUE, vise -> HORLOGE);
    private final GardeDesModules garde = new GardeDesModules(CATALOGUE, modules, vise -> HORLOGE);

    {
        etablissements.enregistrer(Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH));
    }

    private static ContexteAutorisation exploitant() {
        return new ContexteAutorisation("exploitation.a", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    private static ContexteAutorisation administration(Set<String> permissions) {
        return new ContexteAutorisation("admin", GIM, Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION))
                .avecPermissions(permissions);
    }

    private static DemandeDAutorisationIa demande(LocalDate du, LocalDate au) {
        return new DemandeDAutorisationIa("CISSS-GIM/2027-014", LocalDate.parse("2027-03-01"), du, au,
                "Assistant du domicile : réponses sourcées", "Questions et rendez-vous de l'usager",
                Set.of(CategorieDeRenseignements.RENSEIGNEMENTS_PERSONNELS,
                        CategorieDeRenseignements.RENSEIGNEMENTS_DE_SANTE),
                "Moteur local; revue humaine des synthèses", "Aucun", "Québec, parc de l'établissement",
                "Moteur local seulement");
    }

    private static DemandeDeDecisionIa retrait(LocalDate effectifDu) {
        return new DemandeDeDecisionIa(NatureDeLaDecisionIa.RETRAIT, "CISSS-GIM/2027-031",
                LocalDate.parse("2027-03-15"), effectifDu, "Risque pour la confidentialité (10.26.03 a)");
    }

    private void activerEducation() {
        gererLesModules.activer(exploitant(), "SQ-GIM", "education", AUJOURDHUI.minusDays(30));
    }

    @Nested
    @DisplayName("registre tenu par l'exploitation")
    class Registre {

        @Test
        @DisplayName("inscrit l'autorisation avec ses rubriques, son auteur et l'instant; en vigueur aujourd'hui")
        void inscrire() {
            VueAutorisationIa vue = registre.inscrire(exploitant(), "SQ-GIM", demande(AUJOURDHUI, null));

            assertThat(vue.identifiant()).isEqualTo(PREMIERE);
            assertThat(vue.etat()).isEqualTo("EN_VIGUEUR");
            assertThat(vue.reference()).isEqualTo("CISSS-GIM/2027-014");
            assertThat(vue.categories()).containsExactly("RENSEIGNEMENTS_PERSONNELS", "RENSEIGNEMENTS_DE_SANTE");
            assertThat(vue.conditionsEnVigueur()).containsExactly("Moteur local seulement");
            assertThat(vue.inscritePar()).isEqualTo("exploitation.a");
            assertThat(vue.inscriteA()).isEqualTo(HORLOGE.instant());
            assertThat(vue.valideAu()).isNull();
            assertThat(autorisations.de(GIM).autorisations()).hasSize(1);
        }

        @Test
        @DisplayName("DYN-05 : la validité et la date d'effet par défaut se lisent au jour civil de l'établissement")
        void auJourDeLEtablissement() {
            // 2027-03-16 15:00 UTC : le 16 à Toronto, déjà le 17 (5 h) à Kiritimati.
            CalendrierDesEtablissements aKiritimati = vise -> HORLOGE.withZone(ZoneId.of("Pacific/Kiritimati"));
            GererLesAutorisationsIa registreAKiritimati = new GererLesAutorisationsIa(etablissements, autorisations,
                    aKiritimati, () -> identifiants.removeFirst());
            ConsulterLaGouvernanceDeLIa consulterAKiritimati =
                    new ConsulterLaGouvernanceDeLIa(etablissements, modules, perimetre, aKiritimati);
            LocalDate le17 = AUJOURDHUI.plusDays(1);

            assertThat(registreAKiritimati.inscrire(exploitant(), "SQ-GIM", demande(le17, null)).etat())
                    .isEqualTo("EN_VIGUEUR");
            assertThat(consulter.pourLExploitation(exploitant(), "SQ-GIM").autorisations()).singleElement()
                    .extracting(VueAutorisationIa::etat).as("le 16 à Toronto, pas encore en vigueur")
                    .isNotEqualTo("EN_VIGUEUR");
            assertThat(consulterAKiritimati.pourLExploitation(exploitant(), "SQ-GIM").autorisations()).singleElement()
                    .extracting(VueAutorisationIa::etat).isEqualTo("EN_VIGUEUR");
            VueAutorisationIa restreinte = registreAKiritimati.decider(exploitant(), "SQ-GIM", PREMIERE,
                    new DemandeDeDecisionIa(NatureDeLaDecisionIa.RESTRICTION, "CISSS-GIM/2027-020", AUJOURDHUI, null,
                            "Usagers majeurs seulement"));
            assertThat(restreinte.decisions().getFirst().effectifDu()).isEqualTo(le17);
        }

        @Test
        @DisplayName("restreint puis retire, datés et tracés; l'autorisation d'origine reste lisible")
        void restreindreEtRetirer() {
            registre.inscrire(exploitant(), "SQ-GIM", demande(AUJOURDHUI.minusDays(10), LocalDate.parse("2027-12-31")));

            VueAutorisationIa restreinte = registre.decider(exploitant(), "SQ-GIM", PREMIERE,
                    new DemandeDeDecisionIa(NatureDeLaDecisionIa.RESTRICTION, "CISSS-GIM/2027-020",
                            AUJOURDHUI, null, "Usagers majeurs seulement"));
            assertThat(restreinte.conditionsEnVigueur())
                    .containsExactly("Moteur local seulement", "Usagers majeurs seulement");
            assertThat(restreinte.decisions().getFirst().effectifDu()).as("aujourd'hui par défaut").isEqualTo(AUJOURDHUI);

            VueAutorisationIa retiree = registre.decider(exploitant(), "SQ-GIM", PREMIERE, retrait(AUJOURDHUI));
            assertThat(retiree.etat()).isEqualTo("RETIREE");
            assertThat(retiree.decisions()).extracting(VueAutorisationIa.VueDecision::nature)
                    .containsExactly("RESTRICTION", "RETRAIT");
            assertThat(retiree.decisions().getLast().saisiePar()).isEqualTo("exploitation.a");
            assertThat(retiree.natureEtFinalites()).isEqualTo("Assistant du domicile : réponses sourcées");
            assertThat(retiree.valideAu()).isEqualTo(LocalDate.parse("2027-12-31"));
        }

        @Test
        @DisplayName("réservé à l'exploitation; établissement ou autorisation inconnus; rubrique manquante")
        void refus() {
            ContexteAutorisation administration = administration(Set.of("plateforme.gouvernance-ia.consulter"));
            assertThatThrownBy(() -> registre.inscrire(administration, "SQ-GIM", demande(AUJOURDHUI, null)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> registre.inscrire(exploitant(), "SQ-INCONNU", demande(AUJOURDHUI, null)))
                    .isInstanceOf(RessourceIntrouvable.class);
            UUID inconnue = UUID.randomUUID();
            assertThatThrownBy(() -> registre.decider(exploitant(), "SQ-GIM", inconnue, retrait(AUJOURDHUI)))
                    .isInstanceOf(RessourceIntrouvable.class);
            DemandeDAutorisationIa sansLieu = new DemandeDAutorisationIa("R", AUJOURDHUI, AUJOURDHUI, null, "a",
                    "b", null, "c", "d", " ", null);
            assertThatThrownBy(() -> registre.inscrire(exploitant(), "SQ-GIM", sansLieu))
                    .isInstanceOf(AutorisationIaInvalide.class).hasMessageContaining("e) le lieu");
            registre.inscrire(exploitant(), "SQ-GIM", demande(AUJOURDHUI, null));
            assertThatThrownBy(() -> registre.decider(exploitant(), "SQ-GIM", PREMIERE,
                    retrait(AUJOURDHUI.minusDays(1)))).hasMessageContaining("rétroactivement");
            assertThat(autorisations.de(GIM).autorisation(PREMIERE).decisions()).isEmpty();
        }
    }

    @Nested
    @DisplayName("garde du module d'IA")
    class Garde {

        @Test
        @DisplayName("activer l'IA est refusé sans autorisation en vigueur, accepté avec")
        void activation() {
            activerEducation();
            assertThatThrownBy(() -> gererLesModules.activer(exploitant(), "SQ-GIM", "ia-assistance", null))
                    .isInstanceOf(AutorisationIaRequise.class);

            registre.inscrire(exploitant(), "SQ-GIM", demande(AUJOURDHUI, null));
            gererLesModules.activer(exploitant(), "SQ-GIM", "ia-assistance", null);
            assertThat(garde.estActif(administration(Set.of()), IA)).isTrue();
        }

        @Test
        @DisplayName("au retrait, les cas d'utilisation du module sont refusés et l'écran des modules le montre")
        void retraitFaitCesser() {
            activerEducation();
            registre.inscrire(exploitant(), "SQ-GIM", demande(AUJOURDHUI.minusDays(1), null));
            gererLesModules.activer(exploitant(), "SQ-GIM", "ia-assistance", null);
            ContexteAutorisation usager = new ContexteAutorisation("u", GIM, Set.of(), EnumSet.of(Role.ROLE_TS_USAGER));
            assertThatCode(() -> garde.exigerActif(usager,
                    ca.vinaitsolution.telesoin.application.assistance.PoserUneQuestion.class))
                    .doesNotThrowAnyException();

            registre.decider(exploitant(), "SQ-GIM", PREMIERE, retrait(AUJOURDHUI));

            assertThatThrownBy(() -> garde.exigerActif(usager,
                    ca.vinaitsolution.telesoin.application.assistance.PoserUneQuestion.class))
                    .isInstanceOf(ModuleInactif.class);
            assertThat(gererLesModules.lister(exploitant(), "SQ-GIM"))
                    .filteredOn(vue -> vue.cle().equals("ia-assistance"))
                    .singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.actif()).as("plus offert").isFalse();
                        assertThat(vue.du()).as("l'activation, elle, n'est pas effacée").isEqualTo(AUJOURDHUI);
                    });
        }

        @Test
        @DisplayName("continuité : actif avant le registre, sans autorisation inventée, il sert et il est signalé")
        void continuite() {
            modules.activations.put(GIM, Map.of(
                    EDUCATION, new ActivationDeModule(EDUCATION, LocalDate.parse("2026-01-01"), null),
                    IA, new ActivationDeModule(IA, LocalDate.parse("2026-01-01"), null)));

            assertThat(garde.estActif(administration(Set.of()), IA)).isTrue();
            VueGouvernanceIa vue = consulter.pourLExploitation(exploitant(), "SQ-GIM");
            assertThat(vue.situation()).isEqualTo("ACTIVE_SANS_AUTORISATION_ENREGISTREE");
            assertThat(vue.autorisations()).isEmpty();
        }
    }

    @Nested
    @DisplayName("consultation")
    class Consultation {

        @Test
        @DisplayName("l'exploitation et l'administration voient la même situation, le registre et les usages")
        void deuxLecteurs() {
            registre.inscrire(exploitant(), "SQ-GIM", demande(AUJOURDHUI, null));

            VueGouvernanceIa exploitation = consulter.pourLExploitation(exploitant(), "SQ-GIM");
            VueGouvernanceIa etablissement =
                    consulter.pourLEtablissement(administration(Set.of("plateforme.gouvernance-ia.consulter")));

            assertThat(exploitation).isEqualTo(etablissement);
            assertThat(exploitation.etablissement()).isEqualTo("SQ-GIM");
            assertThat(exploitation.situation()).isEqualTo("AUTORISEE");
            assertThat(exploitation.usages()).extracting(PerimetreDeLIa.VueSystemeDIa::cle)
                    .containsExactly("assistant", "interpretation");
            assertThat(exploitation.usages().getFirst().finalite()).isEqualTo("« ia.systeme.assistant.finalite »");
            assertThat(exploitation.usages().getFirst().soumisALAutorisation()).isTrue();
            assertThat(exploitation.usages().getFirst().assujettissement()).isEqualTo("PAR_SON_MODULE");
            assertThat(exploitation.usages().getLast().soumisALAutorisation())
                    .as("des règles déterministes : déclarées, mais pas de l'IA (ADR-0020)").isFalse();
            assertThat(exploitation.usages().getLast().assujettissement()).isEqualTo("AUCUN_REGLES_DETERMINISTES");
        }

        @Test
        @DisplayName("critère 1.2 (ADR-0122) : la fiche se lit dans la langue de l'écran, entière, sinon entière en français")
        void ficheDansLaLangueDeLEcran() {
            LangueDeLibelle anglais = new LangueDeLibelle("en");
            TraductionDesLibelles bilingue = new TraductionDesLibelles() {
                @Override
                public Optional<String> traduire(String cle) {
                    return TRADUCTION.traduire(cle);
                }

                @Override
                public Optional<String> traduire(String cle, LangueDeLibelle langue) {
                    // L'aide à l'interprétation n'a pas sa rubrique « limites » en anglais : elle reste en français.
                    return langue.equals(anglais) && !cle.equals("ia.systeme.interpretation.limites")
                            ? Optional.of("“" + cle + "”") : TraductionDesLibelles.super.traduire(cle, langue);
                }
            };
            ConsulterLaGouvernanceDeLIa bilingues = new ConsulterLaGouvernanceDeLIa(etablissements, modules,
                    new PerimetreDeLIa(CATALOGUE, List.of(
                            declare("assistant", IA, "Assistant local (règles)", false, false),
                            declare("interpretation", new CleDeModule("education"), "Rédacteur local", false, false)),
                            bilingue), vise -> HORLOGE);

            List<PerimetreDeLIa.VueSystemeDIa> enAnglais = bilingues.pourLEtablissement(
                    administration(Set.of("plateforme.gouvernance-ia.consulter")), anglais).usages();
            List<PerimetreDeLIa.VueSystemeDIa> enFrancais = bilingues.pourLExploitation(exploitant(), "SQ-GIM").usages();

            assertThat(enAnglais.getFirst().langue()).isEqualTo("en");
            assertThat(enAnglais.getFirst().nom()).isEqualTo("“ia.systeme.assistant.nom”");
            assertThat(enAnglais.getFirst().fiche().evaluation()).isEqualTo("“ia.systeme.assistant.evaluation”");
            assertThat(enAnglais.getLast().langue()).isEqualTo("fr");
            assertThat(enAnglais.getLast().fiche()).isEqualTo(enFrancais.getLast().fiche());
            assertThat(enAnglais.getLast().nom()).isEqualTo("« ia.systeme.interpretation.nom »");
            assertThat(enFrancais).extracting(PerimetreDeLIa.VueSystemeDIa::langue).containsOnly("fr");
            assertThat(bilingues.pourLExploitation(exploitant(), "SQ-GIM", anglais).usages().getFirst().langue())
                    .isEqualTo("en");
            assertThat(perimetre.usagesPour(GIM, anglais)).extracting(PerimetreDeLIa.VueSystemeDIa::langue)
                    .as("sans autre langue livrée, le français").containsOnly("fr");
        }

        @Test
        @DisplayName("ADR-0020 : rédigée par un modèle, l'aide à l'interprétation est soumise malgré son module ordinaire")
        void interpretationParUnModele() {
            PerimetreDeLIa parUnModele = new PerimetreDeLIa(CATALOGUE, List.of(
                    declare("interpretation", EDUCATION, "Modèle m (Anthropic)", true, true)), TRADUCTION);

            assertThat(parUnModele.usagesPour(GIM)).singleElement().satisfies(usage -> {
                assertThat(usage.soumisALAutorisation()).isTrue();
                assertThat(usage.assujettissement()).isEqualTo("PAR_SON_MOTEUR");
                assertThat(usage.transmetHorsDuParc()).isTrue();
                assertThat(usage.moteurs().empechement()).as("aucune autorisation inscrite : la raison est dite")
                        .contains("aucune autorisation écrite");
            });
        }

        @Test
        @DisplayName("sans permission, refusé; établissement inconnu, introuvable; sans module, non autorisée")
        void refus() {
            ContexteAutorisation sansPermission = administration(Set.of());
            assertThatThrownBy(() -> consulter.pourLEtablissement(sansPermission)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> consulter.pourLExploitation(sansPermission, "SQ-GIM"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> consulter.pourLExploitation(exploitant(), "SQ-INCONNU"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(consulter.pourLExploitation(exploitant(), "SQ-GIM").situation()).isEqualTo("NON_AUTORISEE");
        }

        @Test
        @DisplayName("un libellé de finalité ou de sources manquant empêche de constituer le registre des usages")
        void libelleManquant() {
            List<PerimetreDeLIa.DeclarationDeSysteme> systemes = List.of(declare("assistant", IA, "m", false, false));
            assertThatThrownBy(() -> new PerimetreDeLIa(CATALOGUE, systemes, cle -> Optional.empty()))
                    .isInstanceOf(LibelleManquant.class).hasMessageContaining("ia.systeme.assistant.nom");
        }
    }
}
