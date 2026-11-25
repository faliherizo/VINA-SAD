package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.analytique.ConstruireDesRapportsAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.GererLesRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.RapportAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("Constructeur de rapports : catalogue rendu, rapport modifié, valeurs inconnues refusées (critère 11.3)")
class ConstructeurDeRapportsControllerTest {

    private static final String RACINE = "/api/rapports/analytique";
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");

    private final ConstruireDesRapportsAnalytiques constructeur = mock(ConstruireDesRapportsAnalytiques.class);
    private final GererLesRapportsAnalytiques rapports = mock(GererLesRapportsAnalytiques.class);
    private final FournisseurContexte contextes = mock(FournisseurContexte.class);
    private final ContexteAutorisation louise = new ContexteAutorisation("louise", ICI, Set.of(), Set.of());
    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        when(contextes.depuis(any())).thenReturn(louise);
        mvc = MockMvcBuilders.standaloneSetup(new ConstructeurDeRapportsController(constructeur, rapports, contextes))
                .build();
    }

    private static ConstructeurDeRapportsController.SaisieDeRapport saisie(String operateur, String partage) {
        return new ConstructeurDeRapportsController.SaisieDeRapport("Par état",
                new ConstructeurDeRapportsController.SaisieDeDefinition("demandes", List.of("etat"),
                        List.of(new ConstructeurDeRapportsController.SaisieDeFiltre("etat", operateur, "RECUE")), true),
                partage);
    }

    @Test
    @DisplayName("le catalogue dit de chaque colonne sa nature, sa description et les comparaisons permises")
    void catalogue() throws Exception {
        when(constructeur.catalogue(louise)).thenReturn(new CatalogueAnalytique(List.of(new VueAnalytique("demandes",
                "Demandes de services", List.of(new ColonneAnalytique("annulee", NatureDeColonne.BOOLEEN, "Annulée"))))));
        mvc.perform(get(RACINE + "/catalogue").accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk())
                .andExpect(jsonPath("$.vues[0].nom").value("demandes"))
                .andExpect(jsonPath("$.vues[0].description").value("Demandes de services"))
                .andExpect(jsonPath("$.vues[0].colonnes[0].nature").value("BOOLEEN"))
                .andExpect(jsonPath("$.vues[0].colonnes[0].description").value("Annulée"))
                .andExpect(jsonPath("$.vues[0].colonnes[0].comparaisons.length()")
                        .value(NatureDeColonne.BOOLEEN.comparaisons().size()));
    }

    @Test
    @DisplayName("un rapport modifié est rendu avec son filtre et son partage; supprimé, il l'est par son identifiant")
    void modifierEtSupprimer() throws Exception {
        UUID identifiant = UUID.fromString("b2000000-0000-4000-8000-000000000001");
        RapportAnalytique.Contenu contenu = ConstructeurDeRapportsController.contenu(saisie("EGAL", "ETABLISSEMENT"));
        RapportAnalytique rapport = RapportAnalytique.nouveau(identifiant, ICI, "louise", contenu,
                Instant.parse("2026-11-24T14:00:00Z"));
        when(rapports.modifier(eq(louise), eq(identifiant.toString()), eq(contenu))).thenReturn(rapport);

        mvc.perform(put(RACINE + "/enregistres/" + identifiant).accept(MediaType.APPLICATION_JSON).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nom":"Par état","partage":"ETABLISSEMENT","definition":{"vue":"demandes","colonnes":["etat"],
                         "filtres":[{"colonne":"etat","operateur":"EGAL","valeur":"RECUE"}],"compter":true}}"""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.partage").value("ETABLISSEMENT"))
                .andExpect(jsonPath("$.mien").value(true))
                .andExpect(jsonPath("$.definition.filtres[0].operateur").value("EGAL"));
        mvc.perform(delete(RACINE + "/enregistres/" + identifiant)).andExpect(status().isNoContent());
        verify(rapports).supprimer(louise, identifiant.toString());
    }

    @Test
    @DisplayName("sans partage dit, le rapport reste personnel; son filtre est traduit")
    void personnelParDefaut() {
        RapportAnalytique.Contenu contenu = ConstructeurDeRapportsController.contenu(saisie("AU_MOINS", null));
        assertThat(contenu.partage()).isEqualTo(PorteeDuPartage.PERSONNELLE);
        assertThat(contenu.definition().filtres()).containsExactly(
                new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.AU_MOINS, "RECUE"));
    }

    @Test
    @DisplayName("une comparaison ou un partage inconnus sont refusés, jamais ignorés")
    void valeursInconnues() {
        assertThatThrownBy(() -> ConstructeurDeRapportsController.contenu(saisie("OU 1=1", null)))
                .isInstanceOf(RegleMetierViolee.class).hasMessage("Comparaison inconnue : « OU 1=1 ».");
        assertThatThrownBy(() -> ConstructeurDeRapportsController.contenu(saisie("EGAL", "PUBLIC")))
                .isInstanceOf(RegleMetierViolee.class).hasMessage("Partage inconnu : « PUBLIC ».");
    }
}
