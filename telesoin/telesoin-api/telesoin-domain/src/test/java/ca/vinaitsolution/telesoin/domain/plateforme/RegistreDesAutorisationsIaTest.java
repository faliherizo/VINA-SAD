package ca.vinaitsolution.telesoin.domain.plateforme;

import static ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaTest.DECEMBRE;
import static ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaTest.JANVIER;
import static ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaTest.MARS;
import static ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaTest.autorisation;
import static ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaTest.decision;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * ADR-0016 — l'IA ne s'active pas sans autorisation en vigueur, cesse au retrait ou à l'expiration,
 * et les établissements actifs avant le registre restent signalés, jamais présentés comme autorisés.
 */
@DisplayName("Registre des autorisations d'IA et modules d'IA (FONC-S13)")
class RegistreDesAutorisationsIaTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final CleDeModule IA = new CleDeModule("ia-assistance");
    private static final CleDeModule EDUCATION = new CleDeModule("education");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true),
            DescripteurDeModule.declarer("education", "1", Set.of("plateforme"), Set.of("education"), false),
            DescripteurDeModule.declarer("ia-assistance", "1", Set.of("education"), Set.of("assistance"), false)
                    .soumisALAutorisationIa()));

    private static RegistreDesAutorisationsIa registre(AutorisationIa... autorisations) {
        return new RegistreDesAutorisationsIa(GIM, List.of(autorisations));
    }

    private static ModulesDuTenant educationActive(RegistreDesAutorisationsIa autorisations) {
        return new ModulesDuTenant(GIM, Map.of(EDUCATION, new ActivationDeModule(EDUCATION, JANVIER, null)),
                autorisations);
    }

    @Nested
    @DisplayName("registre")
    class Registre {

        @Test
        @DisplayName("vide : aucun en vigueur, l'usage continue (continuité), l'activation est refusée")
        void vide() {
            RegistreDesAutorisationsIa vide = RegistreDesAutorisationsIa.vide(GIM);
            assertThat(vide.estVide()).isTrue();
            assertThat(vide.etablissement()).isEqualTo(GIM);
            assertThat(vide.permetLUsageLe(MARS)).isTrue();
            assertThatThrownBy(() -> vide.exigerEnVigueurLe(MARS))
                    .isInstanceOf(AutorisationIaRequise.class).hasMessageContaining("10.26");
            assertThat(new RegistreDesAutorisationsIa(GIM, null).estVide()).isTrue();
            assertThatThrownBy(() -> new RegistreDesAutorisationsIa(null, List.of()))
                    .isInstanceOf(AutorisationIaInvalide.class);
        }

        @Test
        @DisplayName("dès la première inscription, le registre gouverne seul : expirée, l'IA ne sert plus")
        void gouverne() {
            RegistreDesAutorisationsIa expire = registre(autorisation(JANVIER, MARS, null));
            assertThat(expire.permetLUsageLe(MARS)).isTrue();
            assertThat(expire.permetLUsageLe(DECEMBRE)).isFalse();
            assertThatThrownBy(() -> expire.exigerEnVigueurLe(DECEMBRE)).isInstanceOf(AutorisationIaRequise.class);
        }

        @Test
        @DisplayName("plusieurs en vigueur : la plus récente par sa validité; listées de la dernière inscrite")
        void plusieurs() {
            AutorisationIa ancienne = autorisation(JANVIER, null, null);
            AutorisationIa recente = new AutorisationIa(UUID.randomUUID(), autorisation(MARS, null, null).termes(),
                    new TraceDeSaisie("exploitation", Instant.parse("2027-03-02T00:00:00Z")), List.of());
            RegistreDesAutorisationsIa registre = registre(ancienne, recente);
            assertThat(registre.enVigueurLe(DECEMBRE)).contains(recente);
            assertThat(registre.autorisations()).containsExactly(recente, ancienne);
            assertThat(registre.autorisation(ancienne.identifiant())).isSameAs(ancienne);
            UUID inconnue = UUID.randomUUID();
            assertThatThrownBy(() -> registre.autorisation(inconnue)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("situation : autorisée, non autorisée, active sans autorisation enregistrée, suspendue")
        void situation() {
            AutorisationIa retiree = autorisation(JANVIER, null, null)
                    .decider(decision(NatureDeLaDecisionIa.RETRAIT, MARS, "Retrait"), MARS);
            assertThat(registre(autorisation(JANVIER, null, null)).situationLe(MARS, false))
                    .isEqualTo(SituationDeLIa.AUTORISEE);
            assertThat(RegistreDesAutorisationsIa.vide(GIM).situationLe(MARS, false))
                    .isEqualTo(SituationDeLIa.NON_AUTORISEE);
            assertThat(RegistreDesAutorisationsIa.vide(GIM).situationLe(MARS, true))
                    .isEqualTo(SituationDeLIa.ACTIVE_SANS_AUTORISATION_ENREGISTREE);
            assertThat(registre(retiree).situationLe(MARS, true)).isEqualTo(SituationDeLIa.SUSPENDUE);
        }
    }

    @Nested
    @DisplayName("usage hors module soumis (ADR-0020) : refusé avec sa raison, sans continuité")
    class UsageHorsModule {

        private static final String USAGE = "Aucune lecture";

        @Test
        @DisplayName("en vigueur : aucun empêchement, l'usage passe")
        void enVigueur() {
            RegistreDesAutorisationsIa enVigueur = registre(autorisation(JANVIER, null, null));
            assertThat(enVigueur.empechementLe(MARS)).isEmpty();
            enVigueur.exigerPourLUsageLe(MARS, USAGE);
        }

        @Test
        @DisplayName("registre vide : refusé, la continuité du module d'IA ne s'étend pas à cet usage")
        void vide() {
            RegistreDesAutorisationsIa vide = RegistreDesAutorisationsIa.vide(GIM);
            assertThat(vide.permetLUsageLe(MARS)).as("continuité du module").isTrue();
            assertThatThrownBy(() -> vide.exigerPourLUsageLe(MARS, USAGE))
                    .isInstanceOf(AutorisationIaRequise.class)
                    .hasMessage("Aucune lecture : aucune autorisation écrite de l'organisme n'est inscrite au "
                            + "registre (Contrat 10.26).");
        }

        @Test
        @DisplayName("retirée, expirée ou à venir : la raison nomme la dernière autorisation inscrite")
        void raisons() {
            AutorisationIa retiree = autorisation(JANVIER, null, null)
                    .decider(decision(NatureDeLaDecisionIa.RETRAIT, MARS, "Retrait"), MARS);
            assertThat(registre(retiree).empechementLe(MARS))
                    .contains("l'autorisation « LET-2027-01 » a été retirée");
            assertThat(registre(retiree).empechementLe(JANVIER)).as("avant l'effet du retrait").isEmpty();
            assertThat(registre(autorisation(JANVIER, MARS, null)).empechementLe(DECEMBRE))
                    .contains("l'autorisation « LET-2027-01 » a expiré le 2027-03-01");
            assertThat(registre(autorisation(DECEMBRE, null, null)).empechementLe(MARS))
                    .contains("l'autorisation « LET-2027-01 » n'entre en vigueur que le 2027-12-31");
            assertThatThrownBy(() -> registre(retiree).exigerPourLUsageLe(MARS, USAGE))
                    .isInstanceOf(AutorisationIaRequise.class)
                    .hasMessage("Aucune lecture : l'autorisation « LET-2027-01 » a été retirée (Contrat 10.26).");
        }
    }

    @Nested
    @DisplayName("modules d'IA de l'établissement")
    class Modules {

        @Test
        @DisplayName("l'activation d'un module d'IA est refusée sans autorisation en vigueur à la date d'effet")
        void activationRefusee() {
            assertThatThrownBy(() -> educationActive(null).activer(IA, MARS, CATALOGUE))
                    .isInstanceOf(AutorisationIaRequise.class);
            RegistreDesAutorisationsIa futur = registre(autorisation(DECEMBRE, null, null));
            assertThatThrownBy(() -> educationActive(futur).activer(IA, MARS, CATALOGUE))
                    .isInstanceOf(AutorisationIaRequise.class);
            ModulesDuTenant active = educationActive(futur).activer(IA, DECEMBRE, CATALOGUE);
            assertThat(active.estActif(IA, DECEMBRE, CATALOGUE)).isTrue();
            assertThat(active.autorisations()).isSameAs(futur);
        }

        @Test
        @DisplayName("un module ordinaire ne demande rien au registre")
        void moduleOrdinaire() {
            ModulesDuTenant modules = new ModulesDuTenant(GIM, Map.of(), registre(autorisation(JANVIER, MARS, null)))
                    .activer(EDUCATION, DECEMBRE, CATALOGUE);
            assertThat(modules.estActif(EDUCATION, DECEMBRE, CATALOGUE)).isTrue();
            assertThat(modules.estActif(new CleDeModule("plateforme"), DECEMBRE, CATALOGUE)).isTrue();
        }

        @Test
        @DisplayName("au retrait, le module reste activé mais n'est plus offert; la désactivation garde le registre")
        void retraitFaitCesser() {
            AutorisationIa accordee = autorisation(JANVIER, null, null);
            ModulesDuTenant active = educationActive(registre(accordee)).activer(IA, MARS, CATALOGUE);
            LocalDate apres = MARS.plusDays(30);
            ModulesDuTenant apresRetrait = new ModulesDuTenant(GIM, active.activations(),
                    registre(accordee.decider(decision(NatureDeLaDecisionIa.RETRAIT, apres, "Retrait"), MARS)));
            assertThat(apresRetrait.estActif(IA, MARS, CATALOGUE)).isTrue();
            assertThat(apresRetrait.estActif(IA, apres, CATALOGUE)).isFalse();
            assertThat(apresRetrait.estActive(IA, apres)).isTrue();
            assertThat(apresRetrait.situationDeLIaLe(apres, CATALOGUE)).isEqualTo(SituationDeLIa.SUSPENDUE);
            assertThat(apresRetrait.desactiver(IA, apres, CATALOGUE).autorisations())
                    .isSameAs(apresRetrait.autorisations());
        }

        @Test
        @DisplayName("continuité : actif avant le registre, il sert encore et il est signalé")
        void continuite() {
            ModulesDuTenant heritees = new ModulesDuTenant(GIM, Map.of(
                    EDUCATION, new ActivationDeModule(EDUCATION, JANVIER, null),
                    IA, new ActivationDeModule(IA, JANVIER, null)));
            assertThat(heritees.estActif(IA, MARS, CATALOGUE)).isTrue();
            assertThat(heritees.situationDeLIaLe(MARS, CATALOGUE))
                    .isEqualTo(SituationDeLIa.ACTIVE_SANS_AUTORISATION_ENREGISTREE);
            assertThat(educationActive(null).situationDeLIaLe(MARS, CATALOGUE)).isEqualTo(SituationDeLIa.NON_AUTORISEE);
            ModulesDuTenant iaFermee = new ModulesDuTenant(GIM, Map.of(IA, new ActivationDeModule(IA, JANVIER, MARS)));
            assertThat(iaFermee.situationDeLIaLe(DECEMBRE, CATALOGUE)).isEqualTo(SituationDeLIa.NON_AUTORISEE);
        }

        @Test
        @DisplayName("le registre d'un autre établissement est refusé")
        void autreEtablissement() {
            RegistreDesAutorisationsIa autre = RegistreDesAutorisationsIa.vide(new IdentifiantEtablissement("SQ-BSL"));
            assertThatThrownBy(() -> new ModulesDuTenant(GIM, Map.of(), autre)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le catalogue dit quels modules exigent une autorisation; un inconnu n'en exige pas")
        void catalogue() {
            assertThat(CATALOGUE.exigeUneAutorisationIa(IA)).isTrue();
            assertThat(CATALOGUE.exigeUneAutorisationIa(EDUCATION)).isFalse();
            assertThat(CATALOGUE.exigeUneAutorisationIa(new CleDeModule("inconnu"))).isFalse();
            assertThat(CATALOGUE.descripteur(IA).avecPermissions("assistant.interroger").requiertAutorisationIa())
                    .isTrue();
        }
    }
}
