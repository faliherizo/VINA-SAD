package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.application.analytique.LireLeFluxAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytiqueInvalide;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.infrastructure.analytique.AccesParCompteDeLectureJdbc;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@DisplayName("Flux OData des vues analytiques : documents, pagination et refus (critère 11.3, ADR-0098)")
class FluxAnalytiqueODataControllerTest {

    private static final String RACINE = "/api/analytique/odata";
    private static final CatalogueAnalytique CATALOGUE = new CatalogueAnalytique(List.of(new VueAnalytique("demandes",
            "Demandes <de> l'établissement", List.of(new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État"),
            new ColonneAnalytique("heures", NatureDeColonne.NOMBRE, "Délai"),
            new ColonneAnalytique("jour", NatureDeColonne.DATE, "Jour"),
            new ColonneAnalytique("recue_a", NatureDeColonne.INSTANT, "Reçue"),
            new ColonneAnalytique("annulee", NatureDeColonne.BOOLEEN, "Annulée")))));

    private final LireLeFluxAnalytique flux = mock(LireLeFluxAnalytique.class);
    private final LireLeFluxAnalytique.CompteAuthentifie compte = new LireLeFluxAnalytique.CompteAuthentifie(
            new NomDeCompteDeLecture("bi_sq_cn_bi"), new MotDePasseDeLecture("x".repeat(32)),
            new ContexteAutorisation("bi_sq_cn_bi", new IdentifiantEtablissement("SQ-CN"), Set.of(), Set.of()));
    private final GardeDuModuleVhp gardeVhp = mock(GardeDuModuleVhp.class);
    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.standaloneSetup(new FluxAnalytiqueODataController(flux, 1, false, gardeVhp)).build();
        when(flux.authentifier("bi_sq_cn_bi", "secret")).thenReturn(compte);
        when(flux.authentifier(eq("bi_sq_cn_bi"), eq("mauvais"))).thenThrow(new LireLeFluxAnalytique.LectureRefusee());
        when(flux.catalogue(compte)).thenReturn(CATALOGUE);
    }

    private static MockHttpServletRequestBuilder avecCompte(MockHttpServletRequestBuilder requete, String secret) {
        return requete.header(HttpHeaders.AUTHORIZATION, "Basic " + Base64.getEncoder()
                .encodeToString(("bi_sq_cn_bi:" + secret).getBytes(StandardCharsets.UTF_8)));
    }

    private static List<Cellule> ligne(String etat) {
        return List.of(new Cellule.Texte(etat), new Cellule.Nombre(new BigDecimal("1.5")),
                new Cellule.Jour(LocalDate.parse("2026-11-20")), new Cellule.Moment(Instant.parse("2026-11-20T14:00:00Z")),
                new Cellule.Booleen(false));
    }

    @Test
    @DisplayName("US-639 : l'établissement que VHP n'ouvre pas ne lit rien, sur aucune des trois adresses")
    void moduleVhpFerme() throws Exception {
        org.mockito.Mockito.doThrow(AccesVhpRefuse.inactif()).when(gardeVhp)
                .exigerOuvert(new IdentifiantEtablissement("SQ-CN"), Set.of());

        for (String chemin : List.of(RACINE, RACINE + "/$metadata", RACINE + "/demandes")) {
            mvc.perform(avecCompte(get(chemin), "secret")).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("AccesRefuse"));
        }
        org.mockito.Mockito.verify(flux, org.mockito.Mockito.never()).catalogue(compte);
    }

    @Test
    @DisplayName("TLS exigé : en clair, refus sans invitation à s'authentifier ni lecture du mot de passe; chiffré, servi")
    void connexionChiffree() throws Exception {
        MockMvc enProduction = MockMvcBuilders.standaloneSetup(new FluxAnalytiqueODataController(flux, 1, true, gardeVhp)).build();

        for (String chemin : List.of(RACINE, RACINE + "/$metadata", RACINE + "/demandes")) {
            enProduction.perform(avecCompte(get(chemin), "secret")).andExpect(status().isForbidden())
                    .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
                    .andExpect(jsonPath("$.error.code").value("ConnexionNonChiffree"));
        }
        org.mockito.Mockito.verifyNoInteractions(flux);
        enProduction.perform(avecCompte(get(RACINE).secure(true), "secret")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("document de service et métadonnées CSDL documentées")
    void documents() throws Exception {
        mvc.perform(avecCompte(get(RACINE), "secret")).andExpect(status().isOk())
                .andExpect(header().string("OData-Version", "4.0"))
                .andExpect(jsonPath("$['@odata.context']").value("http://localhost" + RACINE + "/$metadata"))
                .andExpect(jsonPath("$.value[0].name").value("demandes"))
                .andExpect(jsonPath("$.value[0].kind").value("EntitySet"));
        mvc.perform(avecCompte(get(RACINE + "/$metadata"), "secret")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("<EntityType Name=\"demandes\">"),
                        org.hamcrest.Matchers.containsString("Type=\"Edm.Decimal\""),
                        org.hamcrest.Matchers.containsString("Type=\"Edm.Date\""),
                        org.hamcrest.Matchers.containsString("Type=\"Edm.DateTimeOffset\""),
                        org.hamcrest.Matchers.containsString("Type=\"Edm.Boolean\""),
                        org.hamcrest.Matchers.containsString("Demandes &lt;de&gt; l&apos;établissement"),
                        org.hamcrest.Matchers.containsString(
                                "<EntitySet Name=\"demandes\" EntityType=\"Telesoin.Analytique.demandes\"/>"))));
    }

    @Test
    @DisplayName("une page typée, et le lien vers la suivante tant qu'il en reste")
    void pagination() throws Exception {
        when(flux.lire(eq(compte.contexte()), eq(compte), eq("demandes"), eq(List.of("etat")),
                eq(new PageDeLecture(3, 1)))).thenReturn(new ResultatAnalytique(
                List.of("etat", "heures", "jour", "recue_a", "annulee"), List.of(ligne("RECUE")), true));
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$select", "etat, rang").param("$skip", "3")
                        .param("$top", "5").param("$format", "json"), "secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['@odata.context']").value("http://localhost" + RACINE
                        + "/$metadata#demandes(etat)"))
                .andExpect(jsonPath("$.value[0].rang").value(4))
                .andExpect(jsonPath("$.value[0].etat").value("RECUE"))
                .andExpect(jsonPath("$.value[0].heures").value(1.5))
                .andExpect(jsonPath("$.value[0].jour").value("2026-11-20"))
                .andExpect(jsonPath("$.value[0].recue_a").value("2026-11-20T14:00:00Z"))
                .andExpect(jsonPath("$.value[0].annulee").value(false))
                .andExpect(jsonPath("$['@odata.nextLink']").value("http://localhost" + RACINE
                        + "/demandes?$skip=4&$select=etat%2C+rang&$top=4"));
    }

    @Test
    @DisplayName("sans $top, le lien suit tant que la vue a des lignes; à la dernière, il n'y en a plus")
    void derniere() throws Exception {
        when(flux.lire(eq(compte.contexte()), eq(compte), eq("demandes"), eq(List.of()), eq(new PageDeLecture(0, 1))))
                .thenReturn(new ResultatAnalytique(List.of("etat"), List.of(List.of(new Cellule.Vide())), true));
        mvc.perform(avecCompte(get(RACINE + "/demandes"), "secret")).andExpect(status().isOk())
                .andExpect(jsonPath("$.value[0].etat").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$['@odata.nextLink']").value("http://localhost" + RACINE + "/demandes?$skip=1"));
        when(flux.lire(eq(compte.contexte()), eq(compte), eq("demandes"), eq(List.of()), eq(new PageDeLecture(1, 1))))
                .thenReturn(new ResultatAnalytique(List.of("etat"), List.of(List.of(new Cellule.Texte("X"))), false));
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$skip", "1"), "secret")).andExpect(status().isOk())
                .andExpect(jsonPath("$['@odata.nextLink']").doesNotExist());
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$top", "0"), "secret")).andExpect(status().isOk())
                .andExpect(jsonPath("$.value").isEmpty());
    }

    @Test
    @DisplayName("401 avec invitation à s'authentifier : sans en-tête, autre schéma, mal encodé, sans deux-points, refusé")
    void authentification() throws Exception {
        for (MockHttpServletRequestBuilder requete : List.of(get(RACINE),
                get(RACINE).header(HttpHeaders.AUTHORIZATION, "Bearer x"),
                get(RACINE).header(HttpHeaders.AUTHORIZATION, "Basic %%%"),
                get(RACINE).header(HttpHeaders.AUTHORIZATION, "Basic " + Base64.getEncoder().encodeToString(
                        "sansdeuxpoints".getBytes(StandardCharsets.UTF_8))),
                avecCompte(get(RACINE), "mauvais"))) {
            mvc.perform(requete).andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE,
                            org.hamcrest.Matchers.startsWith("Basic realm=")))
                    .andExpect(jsonPath("$.error.code").value("Authentification"));
        }
    }

    @Test
    @DisplayName("429, 403, 400, 404, 501 et 503 se disent en erreurs OData")
    void refus() throws Exception {
        when(flux.authentifier("bi_sq_cn_bi", "freine")).thenThrow(new LireLeFluxAnalytique.FluxFreine(
                Duration.ofMinutes(3)));
        mvc.perform(avecCompte(get(RACINE), "freine")).andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "180"));
        when(flux.authentifier("bi_sq_cn_bi", "inactif")).thenThrow(new AccesRefuse("non activé"));
        mvc.perform(avecCompte(get(RACINE), "inactif")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.message").value("non activé"));
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$top", "-1"), "secret"))
                .andExpect(status().isBadRequest());
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$skip", "x"), "secret"))
                .andExpect(status().isBadRequest());
        mvc.perform(avecCompte(get(RACINE + "/usager"), "secret")).andExpect(status().isNotFound());
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$orderby", "etat"), "secret"))
                .andExpect(status().isNotImplemented()).andExpect(jsonPath("$.error.code").value("OptionNonServie"));
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$format", "xml"), "secret"))
                .andExpect(status().isNotImplemented());
        when(flux.lire(any(), any(), eq("demandes"), eq(List.of("nom")), any()))
                .thenThrow(new RequeteAnalytiqueInvalide("refus.essai.analytique.pas-de-colonne", "pas de colonne"));
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$select", "nom"), "secret"))
                .andExpect(status().isBadRequest());
        when(flux.lire(any(), any(), eq("demandes"), eq(List.of("etat")), any()))
                .thenThrow(new AccesParCompteDeLectureJdbc.LectureAnalytiqueIndisponible("panne", null));
        mvc.perform(avecCompte(get(RACINE + "/demandes").param("$select", "etat")
                .param("$format", "application/json"), "secret")).andExpect(status().isServiceUnavailable());
    }
}
