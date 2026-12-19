package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plan.AdministrerLesGabaritsDePlan;
import ca.vinaitsolution.telesoin.application.plan.RedigerLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Le point d'entrée des gabarits de plan (ADR-0142) transmet chaque geste sous le contexte de la requête, et traduit
 * un fichier de gabarit en définition du domaine. Les gabarits de départ du dépôt s'y lisent tels quels : chacun passe
 * les bornes de la frontière et les règles du domaine, et se marque « à confirmer par l'organisme ».
 */
@DisplayName("Point d'entrée des gabarits de plan (critère 4.2, ADR-0142)")
class GabaritsDePlanControllerTest {

    /** Les gabarits de départ, versionnés à la racine de telesoin (jamais semés : importés par l'écran). */
    private static final Path DEPART = Path.of("..", "..", "gabarits-de-plan");
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Validator VALIDATEUR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    private final AdministrerLesGabaritsDePlan administrer = mock(AdministrerLesGabaritsDePlan.class);
    private final RedigerLesPlansDIntervention rediger = mock(RedigerLesPlansDIntervention.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final GabaritsDePlanController controleur;

    GabaritsDePlanControllerTest() {
        FournisseurContexte fournisseur = mock(FournisseurContexte.class);
        when(fournisseur.depuis(requete)).thenReturn(PILOTE);
        controleur = new GabaritsDePlanController(administrer, rediger, fournisseur);
    }

    private static GabaritsDePlanController.DemandeDeGabarit lire(Path fichier) {
        try {
            return JSON.readValue(Files.readString(fichier), GabaritsDePlanController.DemandeDeGabarit.class);
        } catch (IOException illisible) {
            throw new IllegalStateException(illisible);
        }
    }

    private static List<Path> fichiersDeDepart() throws IOException {
        try (Stream<Path> fichiers = Files.list(DEPART)) {
            return fichiers.filter(fichier -> fichier.toString().endsWith(".json")).sorted().toList();
        }
    }

    @Test
    @DisplayName("lister, lire le gabarit applicable, activer et retirer passent le contexte de la requête")
    void gestes() {
        UUID type = UUID.randomUUID();
        VuesDesGabarits.VueGabaritsDePlan gabarits = new VuesDesGabarits.VueGabaritsDePlan(List.of(), List.of());
        VuesDesGabarits.VueGabaritApplicable applicable = new VuesDesGabarits.VueGabaritApplicable(null);
        VuesDesGabarits.VueActivation activation = new VuesDesGabarits.VueActivation(type.toString(), "PTI", "pti", 1,
                "pil", Instant.EPOCH);
        when(administrer.gabarits(PILOTE)).thenReturn(gabarits);
        when(rediger.gabaritApplicable(PILOTE, type)).thenReturn(applicable);
        when(administrer.activer(eq(PILOTE), eq(type), any())).thenReturn(activation);

        assertThat(controleur.gabarits(requete)).isSameAs(gabarits);
        assertThat(controleur.gabaritApplicable(requete, type)).isSameAs(applicable);
        assertThat(controleur.activer(requete, type, new GabaritsDePlanController.DemandeDActivation("pti", 2)))
                .isSameAs(activation);
        verify(administrer).activer(PILOTE, type, Optional.of(new ReferenceDeGabarit("pti", 2)));
        controleur.activer(requete, type, new GabaritsDePlanController.DemandeDActivation(null, null));
        controleur.activer(requete, type, new GabaritsDePlanController.DemandeDActivation(" ", 1));
        verify(administrer, org.mockito.Mockito.times(2)).activer(PILOTE, type, Optional.empty());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> controleur.activer(requete, type,
                        new GabaritsDePlanController.DemandeDActivation("pti", null)))
                .hasMessageContaining("à partir de 1");
    }

    @Test
    @DisplayName("chaque gabarit de départ passe la frontière et le domaine, marqué « à confirmer par l'organisme »")
    void gabaritsDeDepart() throws IOException {
        List<Path> fichiers = fichiersDeDepart();
        assertThat(fichiers).extracting(fichier -> fichier.getFileName().toString())
                .containsExactly("pii-msss.json", "psi-msss.json", "pti-oiiq.json");
        for (Path fichier : fichiers) {
            GabaritsDePlanController.DemandeDeGabarit demande = lire(fichier);
            assertThat(VALIDATEUR.validate(demande)).as(fichier.toString()).isEmpty();
            assertThat(demande.aConfirmer()).as("%s à confirmer par l'organisme", fichier).isTrue();
            assertThat(demande.source()).as(fichier.toString()).contains("à confirmer par l'organisme");

            ArgumentCaptor<GabaritDePlan.Definition> definition = ArgumentCaptor.forClass(GabaritDePlan.Definition.class);
            controleur.importer(requete, demande);
            verify(administrer).importer(eq(PILOTE), eq(demande.code()), definition.capture());
            GabaritDePlan gabarit = GabaritDePlan.definir(UUID.randomUUID(), PILOTE.etablissement(), demande.code(),
                    definition.getValue(), Optional.empty(), new SignatureDeVersion("pil", Instant.EPOCH));
            assertThat(gabarit.sections()).hasSameSizeAs(demande.sections());
            assertThat(gabarit.presentation().libelles().anglais()).isNotBlank();
        }
    }

    @Test
    @DisplayName("le PTI reproduit les rubriques de l'OIIQ; le PII et le PSI, celles du cadre ministériel")
    void structuresPubliques() throws IOException {
        GabaritsDePlanController.DemandeDeGabarit pti = lire(DEPART.resolve("pti-oiiq.json"));
        assertThat(pti.sections()).extracting(section -> section.libelles().fr())
                .containsExactly("Constats de l'évaluation", "Suivi clinique — directives infirmières");
        assertThat(pti.sections()).allSatisfy(section -> {
            assertThat(section.nature()).isEqualTo(NatureDeSection.REGISTRE);
            assertThat(section.cloture()).isNotNull();
        });
        for (String fichier : List.of("pii-msss.json", "psi-msss.json")) {
            GabaritsDePlanController.DemandeDeGabarit plan = lire(DEPART.resolve(fichier));
            assertThat(plan.sections().getFirst().nature()).isEqualTo(NatureDeSection.ELEMENTS);
            assertThat(plan.sections().getFirst().champs()).filteredOn(GabaritsDePlanController.DemandeDeChamp::obligatoire)
                    .extracting(GabaritsDePlanController.DemandeDeChamp::code)
                    .contains("problematique", "objectif", "moyens", "responsables", "echeance");
            assertThat(plan.sections()).filteredOn(section -> section.code().equals("revision")).singleElement()
                    .satisfies(revision -> assertThat(revision.obligatoire()).isTrue());
        }
    }

    @Test
    @DisplayName("l'aperçu traduit le fichier comme l'import, sans rien enregistrer d'autre")
    void apercu() {
        GabaritsDePlanController.DemandeDeLibelles nom = new GabaritsDePlanController.DemandeDeLibelles("Notes", null);
        GabaritsDePlanController.DemandeDeGabarit demande = new GabaritsDePlanController.DemandeDeGabarit(
                "telesoin.gabarit-de-plan/1", "notes", nom, null, false, List.of(
                new GabaritsDePlanController.DemandeDeSection("elements", nom, NatureDeSection.ELEMENTS, false, null,
                        null)));
        VuesDesGabarits.VueApercuDuGabarit apercu = new VuesDesGabarits.VueApercuDuGabarit(null, null);
        when(administrer.apercu(eq(PILOTE), eq("notes"), any())).thenReturn(apercu);
        assertThat(controleur.apercu(requete, demande)).isSameAs(apercu);
        ArgumentCaptor<GabaritDePlan.Definition> definition = ArgumentCaptor.forClass(GabaritDePlan.Definition.class);
        verify(administrer).apercu(eq(PILOTE), eq("notes"), definition.capture());
        assertThat(definition.getValue().presentation().source()).isEmpty();
        assertThat(definition.getValue().sections().getFirst().champs()).isEmpty();
        assertThat(definition.getValue().sections().getFirst().cloture()).isEmpty();
        assertThat(VALIDATEUR.validate(new GabaritsDePlanController.DemandeDeGabarit("autre/2", "notes", nom, null,
                false, List.of()))).hasSize(2);
    }
}
