package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.application.identite.PolitiquesParParametres;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurOidcSimule;
import ca.vinaitsolution.telesoin.infrastructure.securite.HorlogeReglable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Identités et accès de bout en bout, sur PostgreSQL réel et contre un fournisseur OpenID Connect
 * simulé réel — découverte, clefs publiées, jetons RS256, PKCE vérifié (devis 18.1 à 18.14;
 * ADR-0025; Liquibase 072).
 *
 * <p>Le second facteur imposé et la limitation de débit, levés pour les autres essais, sont
 * rétablis ici. L'horloge est réglable : l'inactivité, la revalidation institutionnelle et la
 * fraîcheur de la preuve d'identité s'éprouvent sans attendre.
 */
@AutoConfigureMockMvc
@Import(ReglesDAuthentificationSurPostgresTest.Doublures.class)
@TestPropertySource(properties = {
        "telesoin.securite.second-facteur-impose=true",
        "telesoin.securite.debit.adresse-tentatives=8",
        "telesoin.securite.debit.identifiant-tentatives=4",
        "telesoin.federation.retour=https://telesoin.essai/api/session/federation/retour",
        "telesoin.federation.retour-application=/connexion"})
@DisplayName("Identités et accès sur PostgreSQL, contre un fournisseur OpenID Connect simulé (devis 18.x)")
class ReglesDAuthentificationSurPostgresTest extends SurPostgresReel {

    private static final HorlogeReglable HORLOGE = new HorlogeReglable(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    private static final FournisseurOidcSimule FOURNISSEUR = new FournisseurOidcSimule(HORLOGE);
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String MOT_DE_PASSE = "MotDePasseAssezLong!";

    @TestConfiguration
    static class Doublures {

        @Bean
        @Primary
        Clock horlogeReglable() {
            return HORLOGE;
        }

        /** Le secret du client, tel que l'orchestrateur le fournirait par l'environnement. */
        @Bean
        @Primary
        CoffreDeSecrets coffreDEssai() {
            return reference -> "OIDC_ESSAI".equals(reference.nomDeVariable())
                    ? Optional.of(FournisseurOidcSimule.SECRET) : Optional.empty();
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotParametres parametres;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs facteurs;
    @Autowired private ca.vinaitsolution.telesoin.domain.identite.CalculTotp calcul;
    @Autowired private ca.vinaitsolution.telesoin.domain.identite.GenerateurDeSecret generateur;
    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
    private org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping adresses;

    private IdentifiantEtablissement etablissement;
    private String intervenant;
    private String administrateur;
    private static final java.util.concurrent.atomic.AtomicInteger ADRESSES = new java.util.concurrent.atomic.AtomicInteger();

    @AfterAll
    static void arreter() {
        FOURNISSEUR.close();
    }

    @BeforeEach
    void preparer() throws Exception {
        FOURNISSEUR.reinitialiser();
        etablissement = nouvelEtablissement();
        intervenant = compte(etablissement, Role.ROLE_TS_INTERVENANT);
        administrateur = compte(etablissement, Role.ROLE_TS_ADMINISTRATION);
        configurerLeFournisseur(false);
    }

    private String compte(IdentifiantEtablissement de, Role role) {
        String identifiant = "essai-" + UUID.randomUUID().toString().substring(0, 8);
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, de,
                "Compte " + identifiant, Set.of(role), empreintes.calculer(MOT_DE_PASSE), false), HORLOGE.instant()));
        return identifiant;
    }

    private void fixer(String cle, String valeur) {
        parametres.ajouter(etablissement, new ValeurDeParametre(new CleDeModule(PolitiquesParParametres.MODULE), cle,
                valeur, LocalDate.EPOCH, "essai", Instant.EPOCH));
    }

    /** Chaque essai vient d'une adresse distincte : la limitation de débit est partagée par le contexte. */
    private MockHttpServletRequestBuilder depuis(MockHttpServletRequestBuilder requete) {
        int rang = ADRESSES.incrementAndGet();
        String ip = "10.%d.%d.%d".formatted(rang / 65_536 % 256, rang / 256 % 256, rang % 256);
        return requete.with(demande -> {
            demande.setRemoteAddr(ip);
            return demande;
        });
    }

    private MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "exploitant.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN");
    }

    private void configurerLeFournisseur(boolean mfaExigee) throws Exception {
        String corps = """
                {"libelle":"Annuaire d'essai","emetteur":"%s","identifiantClient":"%s",
                 "referenceDuSecret":"env:OIDC_ESSAI","revendicationDIdentifiant":"preferred_username",
                 "portees":[],"mfaExigeeDuFournisseur":%s,"active":true}"""
                .formatted(FOURNISSEUR.emetteur(), FournisseurOidcSimule.CLIENT, mfaExigee);
        int statut = mvc.perform(exploitation(put("/api/exploitation/etablissements/{code}/federation",
                        etablissement.code())).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andReturn().getResponse().getStatus();
        assertThat(statut).isEqualTo(200);
    }

    /** Résultat d'un aller-retour : l'adresse où l'application est renvoyée, et la session. */
    private record Retour(String destination, MockHttpSession session) {
    }

    private Retour parLeFournisseur(String identifiant) throws Exception {
        FOURNISSEUR.connecter(identifiant);
        MvcResult depart = mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()))).andReturn();
        assertThat(depart.getResponse().getStatus()).isEqualTo(200);
        MockHttpSession session = (MockHttpSession) depart.getRequest().getSession(false);
        URI retour = FOURNISSEUR.suivre(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse").asString());
        MvcResult fin = mvc.perform(depuis(get("/api/session/federation/retour?" + retour.getRawQuery()))
                .session(session)).andReturn();
        return new Retour(fin.getResponse().getRedirectedUrl(), (MockHttpSession) fin.getRequest().getSession(false));
    }

    private MvcResult parMotDePasse(String identifiant, String motDePasse) throws Exception {
        return mvc.perform(depuis(post("/api/session")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifiant\":\"%s\",\"motDePasse\":\"%s\"}".formatted(identifiant, motDePasse)))
                .andReturn();
    }

    private static MockHttpSession sessionDe(MvcResult resultat) {
        return (MockHttpSession) resultat.getRequest().getSession(false);
    }

    private int refusJournalises(String auteur) {
        return jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and auteur = ? "
                + "and acte = 'OUVRIR_SESSION' and reussi = false", Integer.class, etablissement.code(), auteur);
    }

    @Test
    @DisplayName("18.1, 18.2, 18.12 — connexion institutionnelle : openid seul, PKCE, session ouverte et journalisée")
    void connexionInstitutionnelle() throws Exception {
        JsonNode offres = JSON.readTree(mvc.perform(get("/api/session/federation")).andReturn().getResponse()
                .getContentAsString());
        assertThat(offres.findValuesAsString("etablissement")).contains(etablissement.code());

        Retour retour = parLeFournisseur(intervenant);
        assertThat(retour.destination()).isEqualTo("/connexion?federation=ok");
        assertThat(FOURNISSEUR.derniereAutorisation()).containsEntry("scope", "openid")
                .containsEntry("code_challenge_method", "S256").containsKey("nonce");
        JsonNode session = JSON.readTree(mvc.perform(get("/api/session").session(retour.session())).andReturn()
                .getResponse().getContentAsString());
        assertThat(session.get("identifiant").asString()).isEqualTo(intervenant);
        assertThat(session.get("etablissementFederation").asString()).isEqualTo(etablissement.code());
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and auteur = ? "
                + "and acte = 'OUVRIR_SESSION' and reussi = true", Integer.class, etablissement.code(), intervenant))
                .isEqualTo(1);
        // Le secret n'est jamais en base : seule sa référence l'est.
        assertThat(jdbc.queryForObject("select reference_secret from federation_etablissement where etablissement = ?",
                String.class, etablissement.code())).isEqualTo("env:OIDC_ESSAI");
        assertThat(jdbc.queryForObject("select count(*) from federation_etablissement where reference_secret like ?",
                Integer.class, "%" + FournisseurOidcSimule.SECRET + "%")).isZero();
    }

    @Test
    @DisplayName("18.12 — signature étrangère, compte d'un autre établissement, MFA exigée non attestée : refusés")
    void attestationsRefusees() throws Exception {
        FOURNISSEUR.signerAvecUneClefEtrangere();
        assertThat(parLeFournisseur(intervenant).destination()).isEqualTo("/connexion?federation=refus");
        assertThat(refusJournalises("fournisseur-d-identites")).isEqualTo(1);
        FOURNISSEUR.reinitialiser();

        IdentifiantEtablissement autre = nouvelEtablissement();
        String ailleurs = compte(autre, Role.ROLE_TS_INTERVENANT);
        assertThat(parLeFournisseur(ailleurs).destination()).isEqualTo("/connexion?federation=refus");
        assertThat(refusJournalises(ailleurs)).isEqualTo(1);

        configurerLeFournisseur(true);
        assertThat(parLeFournisseur(intervenant).destination()).isEqualTo("/connexion?federation=refus");
        FOURNISSEUR.connecter(intervenant, "pwd", "mfa");
        MvcResult depart = mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()))).andReturn();
        URI retour = FOURNISSEUR.suivre(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse").asString());
        MvcResult fin = mvc.perform(depuis(get("/api/session/federation/retour?" + retour.getRawQuery()))
                .session((MockHttpSession) depart.getRequest().getSession(false))).andReturn();
        assertThat(fin.getResponse().getRedirectedUrl()).isEqualTo("/connexion?federation=ok");
    }

    @Test
    @DisplayName("US-624 (Q16) — le partenaire sans second facteur est conduit à l'enrôler : aucune autre adresse ne "
            + "lui répond, puis l'enrôlement achevé ouvre sa session")
    void partenaireConduitALEnrolement() throws Exception {
        String partenaire = compte(etablissement, Role.ROLE_TS_PARTENAIRE);

        MvcResult connexion = parMotDePasse(partenaire, MOT_DE_PASSE);
        assertThat(connexion.getResponse().getStatus()).isEqualTo(200);
        assertThat(JSON.readTree(connexion.getResponse().getContentAsString()).get("secondFacteurAEnroler").asBoolean())
                .isTrue();
        MockHttpSession session = sessionDe(connexion);

        java.util.List<String> ouvertes = new java.util.ArrayList<>();
        int eprouvees = 0;
        for (var entree : adresses.getHandlerMethods().keySet()) {
            for (String motif : entree.getPatternValues()) {
                if (horsDeLaSession(motif) || permisPendantLEnrolement(motif)) {
                    continue;
                }
                var methodes = entree.getMethodsCondition().getMethods();
                for (var methode : methodes.isEmpty() ? Set.of(org.springframework.web.bind.annotation.RequestMethod.GET)
                        : methodes) {
                    String adresse = motif.replaceAll("\\{[^}]+}", UUID.randomUUID().toString())
                            .replace("**", "x");
                    var reponse = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .request(org.springframework.http.HttpMethod.valueOf(methode.name()), adresse)
                            .session(session).contentType(MediaType.APPLICATION_JSON).content("{}"))
                            .andReturn().getResponse();
                    eprouvees++;
                    if (reponse.getStatus() != 403
                            || !"second-facteur-a-enroler".equals(reponse.getHeader("X-Telesoin-Session"))) {
                        ouvertes.add(methode + " " + motif + " -> " + reponse.getStatus());
                    }
                }
            }
        }
        assertThat(eprouvees).as("toutes les adresses de l'application").isGreaterThan(300);
        assertThat(ouvertes).as("aucune adresse hors de l'enrôlement ne répond au partenaire sans second facteur")
                .isEmpty();

        // L'enrôlement guidé : amorcer, confirmer le code de l'application; la session cesse d'être limitée.
        JsonNode amorce = JSON.readTree(mvc.perform(post("/api/second-facteur").session(session)).andReturn()
                .getResponse().getContentAsString());
        String code = calcul.codePour(amorce.get("secret").asString(), HORLOGE.instant().getEpochSecond() / 30);
        assertThat(mvc.perform(post("/api/second-facteur/confirmation").session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"%s\"}".formatted(code)))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
        var portail = mvc.perform(get("/api/portail-partenaire").session(session)).andReturn().getResponse();
        assertThat(portail.getHeader("X-Telesoin-Session")).isNull();
        // Imposé, le facteur ne se retire pas de soi-même.
        assertThat(mvc.perform(delete("/api/second-facteur").session(session)).andReturn().getResponse().getStatus())
                .isEqualTo(403);
        // La connexion suivante passe par le second facteur.
        assertThat(JSON.readTree(parMotDePasse(partenaire, MOT_DE_PASSE).getResponse().getContentAsString())
                .get("secondFacteurExige").asBoolean()).isTrue();
    }

    /** Les adresses des chaînes à jeton (API externe, métriques, alertes) : elles n'acceptent aucune session. */
    private static boolean horsDeLaSession(String motif) {
        return motif.startsWith("/api/externe/") || motif.startsWith("/actuator/") || motif.contains("alertmanager");
    }

    /** Ce que la session limitée à l'enrôlement peut encore atteindre (FiltreProtectionDesActions). */
    private static boolean permisPendantLEnrolement(String motif) {
        return java.util.List.of("/api/session", "/api/second-facteur", "/api/mon-compte", "/api/mon-compte/langue",
                "/api/interface/libelles", "/api/navigation", "/api/navigation/modules").contains(motif)
                || motif.startsWith("/api/session/") || motif.startsWith("/api/second-facteur/");
    }

    @Test
    @DisplayName("18.7 — identité désactivée chez le fournisseur : la session échoit à la revalidation, et n'est plus rouverte")
    void desactivationPropagee() throws Exception {
        fixer(PolitiquesParParametres.REVALIDATION_MINUTES, "15");
        fixer(PolitiquesParParametres.CONNEXION_INSTITUTIONNELLE_OBLIGATOIRE, "true");
        Retour retour = parLeFournisseur(intervenant);
        assertThat(mvc.perform(get("/api/session").session(retour.session())).andReturn().getResponse().getStatus())
                .isEqualTo(200);

        FOURNISSEUR.desactiverLIdentite();
        HORLOGE.avancer(Duration.ofMinutes(15));
        var echue = mvc.perform(get("/api/session").session(retour.session())).andReturn().getResponse();
        assertThat(echue.getStatus()).isEqualTo(401);
        assertThat(echue.getHeader("X-Telesoin-Session")).isEqualTo("revalidation");
        assertThat(echue.getHeader("X-Telesoin-Etablissement-Federation")).isEqualTo(etablissement.code());

        assertThat(parLeFournisseur(intervenant).destination()).isEqualTo("/connexion?federation=refus");
        // Et le mot de passe local ne sert pas de porte dérobée.
        var local = parMotDePasse(intervenant, MOT_DE_PASSE).getResponse();
        assertThat(local.getStatus()).isEqualTo(401);
        assertThat(local.getContentAsString()).contains("connexion-institutionnelle-exigee");
    }

    @Test
    @DisplayName("18.3, 18.5, 18.10 — comptes locaux : seuls les accès autorisés entrent, et doivent enrôler leur second facteur")
    void comptesLocauxLimites() throws Exception {
        fixer(PolitiquesParParametres.CONNEXION_INSTITUTIONNELLE_OBLIGATOIRE, "true");
        assertThat(parMotDePasse(administrateur, MOT_DE_PASSE).getResponse().getStatus()).isEqualTo(401);

        String autorisation = """
                {"compte":"%s","motif":"URGENCE","justification":"Bris de glace — procédure PAM","revoirAvant":"%s"}"""
                .formatted(administrateur, LocalDate.now(HORLOGE).plusDays(30));
        assertThat(mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/acces-locaux",
                        etablissement.code())).contentType(MediaType.APPLICATION_JSON).content(autorisation))
                .andReturn().getResponse().getStatus()).isEqualTo(201);
        assertThat(jdbc.queryForObject("select motif from acces_local_autorise where etablissement = ? and compte = ?",
                String.class, etablissement.code(), administrateur)).isEqualTo("URGENCE");

        MvcResult local = parMotDePasse(administrateur, MOT_DE_PASSE);
        assertThat(local.getResponse().getStatus()).isEqualTo(200);
        assertThat(JSON.readTree(local.getResponse().getContentAsString()).get("secondFacteurAEnroler").asBoolean())
                .isTrue();
        var limitee = mvc.perform(get("/api/alertes").session(sessionDe(local))).andReturn().getResponse();
        assertThat(limitee.getStatus()).isEqualTo(403);
        assertThat(limitee.getHeader("X-Telesoin-Session")).isEqualTo("second-facteur-a-enroler");
        assertThat(mvc.perform(get("/api/second-facteur").session(sessionDe(local))).andReturn().getResponse()
                .getStatus()).isEqualTo(200);
        // Critère 1.2 (ADR-0123) : la langue du profil et les libellés s'appliquent dès l'enrôlement.
        assertThat(mvc.perform(get("/api/mon-compte/langue").session(sessionDe(local))).andReturn().getResponse()
                .getStatus()).isEqualTo(200);
        assertThat(mvc.perform(get("/api/interface/libelles").session(sessionDe(local))).andReturn().getResponse()
                .getStatus()).isEqualTo(200);

        // Le retrait se date et se signe, il ne s'efface pas; le compte retombe sous la règle commune.
        assertThat(mvc.perform(exploitation(delete("/api/exploitation/etablissements/{code}/acces-locaux/{compte}",
                etablissement.code(), administrateur))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(jdbc.queryForObject("select retire_par from acces_local_autorise where etablissement = ? "
                + "and compte = ?", String.class, etablissement.code(), administrateur)).isEqualTo("exploitant.essai");
        assertThat(parMotDePasse(administrateur, MOT_DE_PASSE).getResponse().getStatus()).isEqualTo(401);
        // Une nouvelle autorisation rouvre la même ligne.
        assertThat(mvc.perform(exploitation(post("/api/exploitation/etablissements/{code}/acces-locaux",
                        etablissement.code())).contentType(MediaType.APPLICATION_JSON).content(autorisation))
                .andReturn().getResponse().getStatus()).isEqualTo(201);
        assertThat(jdbc.queryForObject("select count(*) from acces_local_autorise where etablissement = ? "
                + "and compte = ? and retire_le is null", Integer.class, etablissement.code(), administrateur))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("18.14, 18.9 — inactivité, puis réauthentification exigée avant une action d'administration")
    void inactiviteEtReauthentification() throws Exception {
        fixer(PolitiquesParParametres.INACTIVITE_MINUTES, "20");
        fixer(PolitiquesParParametres.REAUTHENTIFICATION_MINUTES, "5");
        MockHttpSession session = sessionDe(parMotDePasse(intervenant, MOT_DE_PASSE));

        HORLOGE.avancer(Duration.ofMinutes(6));
        var exigee = mvc.perform(post("/api/administration/donnees/demandes").session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse();
        assertThat(exigee.getStatus()).isEqualTo(403);
        assertThat(exigee.getHeader("X-Telesoin-Session")).isEqualTo("reauthentification-exigee");

        assertThat(mvc.perform(depuis(post("/api/session/reauthentification")).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motDePasse\":\"Faux!\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(depuis(post("/api/session/reauthentification")).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motDePasse\":\"%s\"}".formatted(MOT_DE_PASSE)))
                .andReturn().getResponse().getStatus()).isEqualTo(204);
        var apres = mvc.perform(post("/api/administration/donnees/demandes").session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse();
        assertThat(apres.getHeader("X-Telesoin-Session")).isNull();

        HORLOGE.avancer(Duration.ofMinutes(20));
        var inactive = mvc.perform(get("/api/session").session(session)).andReturn().getResponse();
        assertThat(inactive.getStatus()).isEqualTo(401);
        assertThat(inactive.getHeader("X-Telesoin-Session")).isEqualTo("inactivite");
    }

    @Test
    @DisplayName("18.14 — verrouillage au seuil de l'établissement, et limitation de débit par identifiant et par adresse")
    void verrouillageEtDebit() throws Exception {
        fixer(PolitiquesParParametres.VERROUILLAGE_APRES_ECHECS, "3");
        fixer(PolitiquesParParametres.VERROUILLAGE_DUREE_MINUTES, "60");
        for (int essai = 0; essai < 3; essai++) {
            assertThat(parMotDePasse(intervenant, "Faux!").getResponse().getStatus()).isEqualTo(401);
        }
        assertThat(parMotDePasse(intervenant, MOT_DE_PASSE).getResponse().getStatus()).isEqualTo(401);
        assertThat(comptes.parIdentifiantDeConnexion(intervenant).orElseThrow().verrouilleJusqua())
                .contains(HORLOGE.instant().plus(Duration.ofMinutes(60)));
        assertThat(refusJournalises(intervenant)).isEqualTo(4);

        var freine = parMotDePasse(intervenant, MOT_DE_PASSE).getResponse();
        assertThat(freine.getStatus()).isEqualTo(429);
        assertThat(freine.getHeader("Retry-After")).isNotBlank();

        String ip = "192.168.77." + (ADRESSES.incrementAndGet() % 250);
        int dernier = 0;
        for (int essai = 0; essai < 9; essai++) {
            dernier = mvc.perform(post("/api/session").with(demande -> {
                        demande.setRemoteAddr(ip);
                        return demande;
                    }).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"identifiant\":\"inconnu-%d\",\"motDePasse\":\"x\"}".formatted(essai)))
                    .andReturn().getResponse().getStatus();
        }
        assertThat(dernier).isEqualTo(429);
    }

    @Test
    @DisplayName("US-643 — l'activation publique est freinée par adresse et par jeton, sans rien dire du jeton")
    void debitDeLActivation() throws Exception {
        String ip = "192.168.78." + (ADRESSES.incrementAndGet() % 250);
        int dernier = 0;
        for (int essai = 0; essai < 9; essai++) {
            dernier = activation(ip, "jeton-inconnu-" + essai).getStatus();
        }
        assertThat(dernier).isEqualTo(429);

        String autre = "192.168.79.";
        int parJeton = 0;
        for (int essai = 0; essai < 5; essai++) {
            parJeton = activation(autre + (ADRESSES.incrementAndGet() % 250), "jeton-vise").getStatus();
        }
        var freine = activation(autre + (ADRESSES.incrementAndGet() % 250), "jeton-vise");
        assertThat(parJeton).isEqualTo(429);
        assertThat(freine.getStatus()).isEqualTo(429);
        assertThat(freine.getHeader("Retry-After")).isNotBlank();
        assertThat(freine.getContentAsString()).doesNotContain("jeton-vise");
    }

    private org.springframework.mock.web.MockHttpServletResponse activation(String ip, String jeton)
            throws Exception {
        return mvc.perform(post("/api/activation").with(demande -> {
                    demande.setRemoteAddr(ip);
                    return demande;
                }).contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(java.util.Map.of("jeton", jeton, "code", "AAAAAAAA",
                        "dateDeNaissance", "1948-05-31", "motDePasse", MOT_DE_PASSE))))
                .andReturn().getResponse();
    }

    private String codeDuFacteur(String compte, long decalage) {
        return calcul.codePour("JBSWY3DPEHPK3PXP", HORLOGE.instant().getEpochSecond() / 30 + decalage);
    }

    private void activerUnSecondFacteur(String compte) {
        ca.vinaitsolution.telesoin.domain.identite.SecondFacteur facteur =
                ca.vinaitsolution.telesoin.domain.identite.SecondFacteur.amorcer(compte, "JBSWY3DPEHPK3PXP");
        facteur.confirmer(codeDuFacteur(compte, -1), calcul, generateur, empreintes, HORLOGE.instant());
        facteurs.enregistrer(facteur);
    }

    @Test
    @DisplayName("18.4, 18.9 — facteur local après le fournisseur, puis réauthentification chez lui pour une action sensible")
    void facteurLocalEtReauthentificationInstitutionnelle() throws Exception {
        assertThat(mvc.perform(exploitation(get("/api/exploitation/etablissements/{code}/federation",
                etablissement.code()))).andReturn().getResponse().getContentAsString()).contains("env:OIDC_ESSAI");
        assertThat(mvc.perform(exploitation(get("/api/exploitation/etablissements/{code}/acces-locaux",
                etablissement.code()))).andReturn().getResponse().getContentAsString()).isEqualTo("[]");

        activerUnSecondFacteur(intervenant);
        Retour retour = parLeFournisseur(intervenant);
        assertThat(retour.destination()).isEqualTo("/connexion?federation=second-facteur");
        MvcResult second = mvc.perform(depuis(post("/api/session/second-facteur")).session(retour.session())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\",\"codeDeSecours\":false}".formatted(codeDuFacteur(intervenant, 0))))
                .andReturn();
        assertThat(second.getResponse().getStatus()).isEqualTo(200);
        JsonNode ouverte = JSON.readTree(second.getResponse().getContentAsString());
        assertThat(ouverte.get("etablissementFederation").asString()).isEqualTo(etablissement.code());
        MockHttpSession session = sessionDe(second);

        // Une session institutionnelle ne se réauthentifie pas par un mot de passe local.
        assertThat(mvc.perform(depuis(post("/api/session/reauthentification")).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"motDePasse\":\"%s\"}".formatted(MOT_DE_PASSE)))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(depuis(post("/api/session/reauthentification"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"motDePasse\":\"x\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(401);

        // Chez le fournisseur : preuve fraîche exigée, et du même compte.
        MvcResult depart = mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()).param("invite", "reauthentification"))
                .session(session)).andReturn();
        assertThat(depart.getResponse().getStatus()).isEqualTo(200);
        URI adresse = FOURNISSEUR.suivre(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse").asString());
        assertThat(FOURNISSEUR.derniereAutorisation()).containsEntry("prompt", "login").containsEntry("max_age", "0");
        assertThat(mvc.perform(depuis(get("/api/session/federation/retour?" + adresse.getRawQuery())).session(session))
                .andReturn().getResponse().getRedirectedUrl()).isEqualTo("/connexion?federation=reauthentifiee");

        FOURNISSEUR.connecter(administrateur);
        MvcResult autre = mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()).param("invite", "reauthentification"))
                .session(session)).andReturn();
        URI autreRetour = FOURNISSEUR.suivre(JSON.readTree(autre.getResponse().getContentAsString()).get("adresse").asString());
        assertThat(mvc.perform(depuis(get("/api/session/federation/retour?" + autreRetour.getRawQuery())).session(session))
                .andReturn().getResponse().getRedirectedUrl()).isEqualTo("/connexion?federation=reauthentification-refusee");

        // Sans session, ni réauthentification ni retour n'aboutissent.
        assertThat(mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()).param("invite", "reauthentification")))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(depuis(get("/api/session/federation/retour?code=x&state=y")))
                .andReturn().getResponse().getRedirectedUrl()).isEqualTo("/connexion?federation=refus");
    }
}
