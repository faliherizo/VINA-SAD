package ca.vinaitsolution.telesoin.bdd.tache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de la réalisation des tâches » (lot E6, CE-01 à CE-08).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres}. La tâche est
 * ouverte par le dépôt, portée par une équipe dont l'intervenante est membre : l'ouverture par l'API
 * exige un suivi ouvert, sans rapport avec ce qui est essayé ici. Les heures saisies sont celles du
 * fuseau de l'établissement, lu comme le fait le cas d'utilisation.
 */
public class EtapesDesPointsDEntreeDeLaRealisationDesTaches {

    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String[] L_INTERVENANTE = {INTERVENANTE, "ROLE_TS_INTERVENANT"};
    private static final String[] LE_PILOTAGE = {"essai.role_ts_pilotage", "ROLE_TS_PILOTAGE"};

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final DepotTaches taches;
    private final CyclesDeVie cycles;
    private final ParametresDEtablissement parametres;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaRealisationDesTaches(MockMvc mvc, JdbcTemplate jdbc, DepotTaches taches,
                                                           CyclesDeVie cycles, ParametresDEtablissement parametres,
                                                           CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                                           DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.taches = taches;
        this.cycles = cycles;
        this.parametres = parametres;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où une tâche ponctuelle est confiée à l'équipe de l'intervenante")
    public void tacheDEquipe() {
        ici = etablissements.nouveau();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe,
                INTERVENANTE);
        Instant maintenant = Instant.now();
        Tache tache = Tache.ouvrir(new Tache.Ouverture(new IdentifiantUsager(UUID.randomUUID()), ici,
                "Rappeler pour la saturation", maintenant.plus(Duration.ofDays(1)), null, new IdentifiantEquipe(equipe),
                OrigineTache.MANUELLE, null, INTERVENANTE), cycles.enVigueur(ici, CycleDeVieDesTaches.OBJET),
                maintenant.minus(Duration.ofDays(1)));
        taches.enregistrer(tache);
        ZoneId fuseau = parametres.fuseau(ici);
        // Des secondes non nulles : la date relue s'écrit alors de la même façon qu'elle a été saisie.
        LocalDateTime maintenantIci = LocalDateTime.now(fuseau).withSecond(30).withNano(0);
        reperes.put("{tache}", tache.identifiant().toString());
        reperes.put("{il-y-a-une-heure}", maintenantIci.minusHours(1).toString());
        reperes.put("{dans-une-heure}", maintenantIci.plusHours(1).toString());
    }

    @Quand("l'intervenante appelle les tâches en {word} {string}")
    public void intervenante(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, L_INTERVENANTE));
    }

    @Quand("l'intervenante appelle les tâches en {word} {string} avec {string}")
    public void intervenanteAvec(String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, L_INTERVENANTE).content(remplacer(corps)));
    }

    @Quand("l'intervenante termine la tâche avec un constat de {int} caractères")
    public void constatTropLong(int longueur) throws Exception {
        executer(comme(post(remplacer("/api/taches/{tache}/transitions/TERMINER")), ici, L_INTERVENANTE)
                .content("{\"realisation\":{\"constat\":\"" + "c".repeat(longueur) + "\"}}"));
    }

    @Quand("le pilotage appelle les tâches en {word} {string} avec {string}")
    public void pilotage(String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, LE_PILOTAGE).content(remplacer(corps)));
    }

    @Quand("une intervenante d'un autre établissement appelle les tâches en {word} {string} avec {string}")
    public void autreEtablissement(String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), etablissements.nouveau(), L_INTERVENANTE)
                .content(remplacer(corps)));
    }

    @Alors("les tâches répondent {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse des tâches contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(remplacer(texte));
    }

    private String remplacer(String texte) {
        String resultat = texte;
        for (Map.Entry<String, String> repere : reperes.entrySet()) {
            resultat = resultat.replace(repere.getKey(), repere.getValue());
        }
        return resultat;
    }

    private static MockHttpServletRequestBuilder requete(String verbe, String adresse) {
        return switch (verbe) {
            case "GET" -> get(adresse);
            case "POST" -> post(adresse);
            default -> throw new IllegalArgumentException("Verbe non prévu : " + verbe);
        };
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }
}
