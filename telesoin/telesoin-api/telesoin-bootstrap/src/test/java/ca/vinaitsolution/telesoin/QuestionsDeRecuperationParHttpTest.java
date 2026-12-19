package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Questions de récupération, par la voie HTTP.
 *
 * <p>Ce qui ne se voit qu'ici : que les questions survivent à un aller-retour en base dans
 * <strong>l'ordre où elles ont été écrites</strong> — les comparer dans le désordre ferait échouer
 * des réponses justes, et la personne n'aurait aucun moyen de comprendre pourquoi.
 *
 * <p>Et que la vérification <strong>ne déverrouille rien</strong> : elle rend un verdict. Une
 * connaissance partagée ne doit jamais suffire à ouvrir un compte ; ce qu'elle apporte est une
 * trace au journal, disant si l'identité avait été vérifiée avant le geste de l'administration.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-questions;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Questions de récupération par HTTP")
class QuestionsDeRecuperationParHttpTest {

    private static final String COMPTE = "magasin.capitale";

    @Autowired
    private TestRestTemplate client;

    /** Les énoncés rendus, sous leur type réel : « List<?> » ne se compare pas en varargs typés. */
    @SuppressWarnings("unchecked")
    private static List<String> enoncesRendus(ResponseEntity<Map<String, Object>> reponse) {
        return (List<String>) reponse.getBody().get("enonces");
    }

    private static HttpHeaders entetes(String utilisateur, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private static HttpHeaders sienne() {
        return entetes(COMPTE, "ROLE_TS_PARC");
    }

    private static HttpHeaders administration() {
        return entetes("admin.capitale", "ROLE_TS_ADMINISTRATION");
    }

    private void redigerTrois() {
        ResponseEntity<Void> ecriture = client.exchange("/api/questions-de-recuperation",
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("questions", List.of(
                        Map.of("enonce", "Le nom de mon premier chien ?", "reponse", "Filou"),
                        Map.of("enonce", "Ma rue d'enfance ?", "reponse", "Saint-Élie"),
                        Map.of("enonce", "Mon plat préféré ?", "reponse", "tourtière"))), sienne()),
                Void.class);
        assertThat(ecriture.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("chacun rédige les siennes, et l'administration n'en voit que les énoncés")
    void rediger_puis_lire_les_enonces() {
        redigerTrois();

        ResponseEntity<Map<String, Object>> etat = client.exchange("/api/questions-de-recuperation",
                HttpMethod.GET, new HttpEntity<>(sienne()),
                new ParameterizedTypeReference<>() { });
        assertThat(etat.getBody().get("definies")).isEqualTo(true);
        assertThat(etat.getBody().get("nombre")).isEqualTo(3);

        ResponseEntity<Map<String, Object>> enonces = client.exchange(
                "/api/questions-de-recuperation/comptes/" + COMPTE, HttpMethod.GET,
                new HttpEntity<>(administration()), new ParameterizedTypeReference<>() { });

        // L'ordre est celui de la rédaction : c'est dans cet ordre que la personne répondra.
        assertThat(enoncesRendus(enonces))
                .containsExactly("Le nom de mon premier chien ?", "Ma rue d'enfance ?",
                        "Mon plat préféré ?");
        // Aucune réponse, ni indice sur une réponse, ne figure dans ce que rend l'adresse.
        assertThat(enonces.getBody().toString()).doesNotContain("Filou").doesNotContain("empreinte");
    }

    @Test
    @DisplayName("la vérification rend un verdict, et n'ouvre aucun compte")
    void la_verification_rend_un_verdict() {
        redigerTrois();

        ResponseEntity<Map<String, Boolean>> juste = client.exchange(
                "/api/questions-de-recuperation/comptes/" + COMPTE + "/verification",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("reponses", List.of("FILOU", "saint elie", " Tourtière ")),
                        administration()),
                new ParameterizedTypeReference<>() { });

        // Casse et accents tolérés : « Saint-Élie » et « saint elie » désignent le même village,
        // et exiger la forme exacte consommerait les tentatives que le verrou compte.
        assertThat(juste.getBody().get("concordent")).isTrue();

        ResponseEntity<Map<String, Boolean>> faux = client.exchange(
                "/api/questions-de-recuperation/comptes/" + COMPTE + "/verification",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("reponses", List.of("Filou", "Saint-Élie", "pâté chinois")),
                        administration()),
                new ParameterizedTypeReference<>() { });

        // Toutes doivent concorder : en accepter deux sur trois reviendrait à retirer une question
        // à qui cherche à deviner.
        assertThat(faux.getBody().get("concordent")).isFalse();
    }

    @Test
    @DisplayName("personne ne rédige les questions d'un autre, ni ne lit les siennes")
    void les_questions_d_autrui_sont_fermees() {
        /*
         * L'asymétrie est voulue : écrire les questions de quelqu'un reviendrait à choisir le gage
         * qu'on vérifiera ensuite soi-même. L'adresse de rédaction ne porte d'ailleurs aucun
         * identifiant de compte — elle ne peut désigner que le sien.
         */
        redigerTrois();

        ResponseEntity<String> refuse = client.exchange(
                "/api/questions-de-recuperation/comptes/" + COMPTE, HttpMethod.GET,
                new HttpEntity<>(entetes("inf.tremblay", "ROLE_TS_INTERVENANT")), String.class);

        assertThat(refuse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("aucune adresse n'est ouverte sans session")
    void rien_n_est_public() {
        // Une page publique présentant les questions d'un compte dirait à n'importe qui si ce
        // compte existe, et montrerait ce que la personne a rédigé.
        assertThat(client.getForEntity("/api/questions-de-recuperation/comptes/" + COMPTE,
                String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void redefinir_remplace_les_precedentes() {
        // Une fusion laisserait subsister une question dont on croit s'être débarrassé, et dont on
        // ne se rappelle plus la réponse.
        redigerTrois();

        client.exchange("/api/questions-de-recuperation", HttpMethod.PUT,
                new HttpEntity<>(Map.of("questions", List.of(
                        Map.of("enonce", "Ma ville de naissance ?", "reponse", "Rimouski"),
                        Map.of("enonce", "Mon premier employeur ?", "reponse", "Épicerie Roy"),
                        Map.of("enonce", "Mon instrument ?", "reponse", "violon"))), sienne()),
                Void.class);

        ResponseEntity<Map<String, Object>> enonces = client.exchange(
                "/api/questions-de-recuperation/comptes/" + COMPTE, HttpMethod.GET,
                new HttpEntity<>(administration()), new ParameterizedTypeReference<>() { });

        assertThat(enoncesRendus(enonces))
                .containsExactly("Ma ville de naissance ?", "Mon premier employeur ?",
                        "Mon instrument ?");
    }

    @Test
    void moins_de_trois_questions_est_refuse() {
        // Une seule bonne réponse ne gage rien.
        ResponseEntity<String> refuse = client.exchange("/api/questions-de-recuperation",
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("questions", List.of(
                        Map.of("enonce", "Une seule ?", "reponse", "oui monsieur"))), sienne()),
                String.class);

        assertThat(refuse.getStatusCode()).isIn(HttpStatus.BAD_REQUEST, HttpStatus.UNPROCESSABLE_CONTENT,
                HttpStatus.FORBIDDEN);
    }
}
