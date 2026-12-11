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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.analytique.ComposerDesGraphiquesAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.ForerUneTuile;
import ca.vinaitsolution.telesoin.application.analytique.GererLesTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DonneesDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.PointAForer;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.math.BigDecimal;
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

@DisplayName("Tableaux de bord : graphique traduit, tableau enregistré, choix inconnus refusés (critère 11.3, ADR-0139)")
class TableauxDeBordControllerTest {

    private static final String RACINE = "/api/rapports/analytique";
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final String TABLEAU = """
            {"nom":"Suivi","partage":"ETABLISSEMENT","tuiles":[{"titre":"Délai moyen par mois","graphique":{
             "vue":"demandes","type":"LIGNES","mesure":{"agregat":"MOYENNE","colonne":"heures"},
             "regroupement":{"colonne":"recue_a","granularite":"MOIS"},
             "filtres":[{"colonne":"etat","operateur":"EGAL","valeur":"FERMEE"}]}}]}""";

    private final ComposerDesGraphiquesAnalytiques graphiques = mock(ComposerDesGraphiquesAnalytiques.class);
    private final GererLesTableauxDeBord tableaux = mock(GererLesTableauxDeBord.class);
    private final ForerUneTuile forer = mock(ForerUneTuile.class);
    private final FournisseurContexte contextes = mock(FournisseurContexte.class);
    private final ContexteAutorisation louise = new ContexteAutorisation("louise", ICI, Set.of(), Set.of());
    private MockMvc mvc;

    private static final DefinitionDeGraphique MENSUEL = new DefinitionDeGraphique("demandes", TypeDeGraphique.LIGNES,
            new MesureDeGraphique(AgregatDeMesure.MOYENNE, "heures"),
            new RegroupementDeGraphique("recue_a", GranulariteDeRegroupement.MOIS),
            List.of(new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, "FERMEE")));

    @BeforeEach
    void preparer() {
        when(contextes.depuis(any())).thenReturn(louise);
        mvc = MockMvcBuilders.standaloneSetup(new TableauxDeBordController(graphiques, forer, tableaux, contextes)).build();
    }

    private static TableauxDeBordController.SaisieDeGraphique saisie(String type, String agregat, String granularite,
                                                                    String operateur) {
        return new TableauxDeBordController.SaisieDeGraphique("demandes", type,
                new TableauxDeBordController.SaisieDeMesure(agregat, null),
                new TableauxDeBordController.SaisieDeRegroupement("etat", granularite),
                List.of(new ConstructeurDeRapportsController.SaisieDeFiltre("etat", operateur, "RECUE")));
    }

    @Test
    @DisplayName("un graphique rend ses points : étiquette, vide, valeur, part « autres »")
    void graphique() throws Exception {
        when(graphiques.composer(eq(louise), eq(new DefinitionDeGraphique("demandes", TypeDeGraphique.ANNEAU,
                MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat"), List.of()))))
                .thenReturn(new DonneesDeGraphique(TypeDeGraphique.ANNEAU, List.of(
                        PointDeGraphique.de(new Cellule.Texte("RECUE"), BigDecimal.valueOf(3)),
                        PointDeGraphique.de(new Cellule.Vide(), null),
                        new PointDeGraphique(new Cellule.Vide(), new Cellule.Nombre(BigDecimal.ONE), true)), false));
        mvc.perform(post(RACINE + "/graphique").contentType(MediaType.APPLICATION_JSON).content("""
                        {"vue":"demandes","type":"ANNEAU","mesure":{"agregat":"COMPTE"},
                         "regroupement":{"colonne":"etat"}}""").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andExpect(jsonPath("$.type").value("ANNEAU"))
                .andExpect(jsonPath("$.tronque").value(false))
                .andExpect(jsonPath("$.points[0].etiquette").value("RECUE"))
                .andExpect(jsonPath("$.points[0].vide").value(false))
                .andExpect(jsonPath("$.points[0].valeur").value(3))
                .andExpect(jsonPath("$.points[1].vide").value(true))
                .andExpect(jsonPath("$.points[1].valeur").doesNotExist())
                .andExpect(jsonPath("$.points[2].autres").value(true));
    }

    @Test
    @DisplayName("US-618 : le détail d'un point rend les lignes pseudonymisées de la vue, en texte")
    void detailDUnPoint() throws Exception {
        when(forer.detail(eq(louise), eq(new DefinitionDeGraphique("demandes", TypeDeGraphique.BARRES,
                MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat"), List.of())),
                eq(new PointAForer("RECUE", false, false)))).thenReturn(new ResultatAnalytique(
                List.of("usager", "etat", "heures"), List.of(List.of(new Cellule.Texte("u-7f3a"),
                new Cellule.Texte("RECUE"), new Cellule.Nombre(BigDecimal.TEN))), true));
        mvc.perform(post(RACINE + "/graphique/detail").contentType(MediaType.APPLICATION_JSON).content("""
                        {"graphique":{"vue":"demandes","type":"BARRES","mesure":{"agregat":"COMPTE"},
                         "regroupement":{"colonne":"etat"}},"etiquette":"RECUE","vide":false,"autres":false}""")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andExpect(jsonPath("$.entetes[0]").value("usager"))
                .andExpect(jsonPath("$.lignes[0][0]").value("u-7f3a"))
                .andExpect(jsonPath("$.lignes[0][2]").value("10"))
                .andExpect(jsonPath("$.suite").value(true));
        mvc.perform(post(RACINE + "/graphique/detail").contentType(MediaType.APPLICATION_JSON)
                .content("{\"etiquette\":\"RECUE\"}")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("un tableau enregistré est rendu avec ses tuiles; modifié puis supprimé par son identifiant")
    void cycleDeVie() throws Exception {
        UUID identifiant = UUID.fromString("c3000000-0000-4000-8000-000000000001");
        TableauDeBord.Contenu contenu = new TableauDeBord.Contenu("Suivi",
                List.of(new ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau("Délai moyen par mois", MENSUEL)),
                PorteeDuPartage.ETABLISSEMENT);
        TableauDeBord tableau = TableauDeBord.nouveau(identifiant, ICI, "louise", contenu,
                Instant.parse("2026-11-26T14:00:00Z"));
        when(tableaux.enregistrer(louise, contenu)).thenReturn(tableau);
        when(tableaux.modifier(louise, identifiant.toString(), contenu)).thenReturn(tableau);
        when(tableaux.lister(louise)).thenReturn(List.of(tableau));

        mvc.perform(post(RACINE + "/tableaux-de-bord").contentType(MediaType.APPLICATION_JSON).content(TABLEAU)
                        .accept(MediaType.APPLICATION_JSON)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.identifiant").value(identifiant.toString()))
                .andExpect(jsonPath("$.mien").value(true))
                .andExpect(jsonPath("$.tuiles[0].graphique.regroupement.granularite").value("MOIS"))
                .andExpect(jsonPath("$.tuiles[0].graphique.filtres[0].operateur").value("EGAL"));
        mvc.perform(put(RACINE + "/tableaux-de-bord/" + identifiant).contentType(MediaType.APPLICATION_JSON)
                .content(TABLEAU).accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk())
                .andExpect(jsonPath("$.partage").value("ETABLISSEMENT"));
        mvc.perform(get(RACINE + "/tableaux-de-bord").accept(MediaType.APPLICATION_JSON)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nom").value("Suivi"))
                .andExpect(jsonPath("$[0].tuiles[0].graphique.mesure.colonne").value("heures"));
        mvc.perform(delete(RACINE + "/tableaux-de-bord/" + identifiant)).andExpect(status().isNoContent());
        verify(tableaux).supprimer(louise, identifiant.toString());
    }

    @Test
    @DisplayName("un indicateur rendu n'a pas de regroupement; sans partage dit, un tableau reste personnel")
    void indicateurEtPartageParDefaut() {
        TableauDeBord tableau = TableauDeBord.nouveau(UUID.randomUUID(), ICI, "louise", new TableauDeBord.Contenu("T",
                List.of(new ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau("Total",
                        new DefinitionDeGraphique("demandes", TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(),
                                null, List.of()))), null), Instant.parse("2026-11-26T14:00:00Z"));
        when(tableaux.lister(louise)).thenReturn(List.of(tableau));
        assertThat(new TableauxDeBordController(graphiques, forer, tableaux, contextes).lister(null)).singleElement()
                .satisfies(vue -> {
                    assertThat(vue.mien()).isTrue();
                    assertThat(vue.tuiles().getFirst().graphique().regroupement()).isNull();
                });
        TableauDeBord.Contenu contenu = TableauxDeBordController.contenu(new TableauxDeBordController.SaisieDeTableau(
                "T", List.of(new TableauxDeBordController.SaisieDeTuile("Total", saisie("BARRES", "COMPTE", null,
                "EGAL"))), null));
        assertThat(contenu.partage()).isEqualTo(PorteeDuPartage.PERSONNELLE);
        assertThat(contenu.tuiles().getFirst().graphique().regroupementChoisi()).contains(
                RegroupementDeGraphique.parValeur("etat"));
        assertThat(TableauxDeBordController.definition(new TableauxDeBordController.SaisieDeGraphique("demandes",
                "INDICATEUR", new TableauxDeBordController.SaisieDeMesure("COMPTE", null), null, null)).filtres())
                .isEmpty();
    }

    @Test
    @DisplayName("un type, un agrégat, une granularité, une comparaison ou un partage inconnus sont refusés, jamais ignorés")
    void choixInconnus() {
        assertThatThrownBy(() -> TableauxDeBordController.definition(saisie("CAMEMBERT", "COMPTE", null, "EGAL")))
                .isInstanceOf(RegleMetierViolee.class).hasMessage("Choix inconnu : « CAMEMBERT ».");
        assertThatThrownBy(() -> TableauxDeBordController.definition(saisie("BARRES", "MEDIANE", null, "EGAL")))
                .hasMessage("Choix inconnu : « MEDIANE ».");
        assertThatThrownBy(() -> TableauxDeBordController.definition(saisie("BARRES", "COMPTE", "SEMAINE", "EGAL")))
                .hasMessage("Choix inconnu : « SEMAINE ».");
        assertThatThrownBy(() -> TableauxDeBordController.definition(saisie("BARRES", "COMPTE", null, "OU 1=1")))
                .hasMessage("Choix inconnu : « OU 1=1 ».");
        assertThatThrownBy(() -> TableauxDeBordController.contenu(new TableauxDeBordController.SaisieDeTableau("T",
                List.of(new TableauxDeBordController.SaisieDeTuile("t", saisie("BARRES", "COMPTE", null, "EGAL"))),
                "PUBLIC"))).hasMessage("Choix inconnu : « PUBLIC ».");
    }
}
