package ca.vinaitsolution.telesoin.infrastructure.dossierclinique;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.AnnuaireDossierClinique;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Dossier clinique informatisé interrogé en <strong>FHIR R4</strong>.
 *
 * <p>Deux requêtes suffisent, et ce sont les deux que tout serveur FHIR expose :
 * {@code GET {base}/Patient?name=…} pour chercher, {@code GET {base}/Patient?identifier=…} pour
 * retrouver une personne par son numéro d'assurance maladie. Le {@code Bundle} rendu est converti en
 * identités du domaine ; rien n'est jamais écrit dans le dossier clinique — c'est le registre de
 * référence de l'Établissement, et une correction d'identité s'y fait dans le système qui en a la
 * responsabilité.
 *
 * <p><strong>Sans point d'accès configuré</strong>, un annuaire de démonstration prend le relais :
 * quelques personnes fictives, avec des numéros d'assurance maladie valides au sens du chiffre de
 * contrôle. C'est délibéré — la fonction s'exerce dès l'installation, alors que le raccordement au
 * dossier réel relève de l'implantation et suppose une entente technique avec l'Établissement.
 * Le libellé de la source dit lequel des deux répond, faute de quoi on rapatrierait une identité
 * fictive dans un dossier de suivi réel sans s'en apercevoir.
 */
@Component
public class AnnuaireFhirDossierClinique implements AnnuaireDossierClinique {

    private static final Logger JOURNAL = LoggerFactory.getLogger(AnnuaireFhirDossierClinique.class);

    /** Une recherche qui rendrait cent lignes ne serait pas lue : on borne, et on le dit. */
    private static final int RESULTATS_MAXIMUM = 20;

    private final ObjectMapper json;
    private final RestClient client;
    private final String adresse;

    public AnnuaireFhirDossierClinique(ObjectMapper json,
                                       @Value("${telesoin.dossier-clinique.url:}") String adresse) {
        this.json = json;
        this.adresse = adresse == null ? "" : adresse.trim();
        this.client = RestClient.create();
    }

    @Override
    public List<Usager.Identite> rechercher(String terme) {
        String recherche = terme == null ? "" : terme.trim();

        /*
         * Un numéro d'assurance maladie entier se cherche par l'identifiant : la recherche FHIR par nom ne porte que
         * sur les noms, et un serveur réel ne rendrait rien pour un numéro (document 16, évaluation de HAPI FHIR).
         */
        boolean parNumero = NumeroAssuranceMaladie.estValide(recherche);
        String critere = parNumero ? NumeroAssuranceMaladie.normaliser(recherche) : recherche;
        List<Usager.Identite> identites = estRaccorde()
                ? convertir(interroger(parNumero ? "identifier" : "name", critere))
                : demonstration();

        if (recherche.isEmpty()) {
            return identites.stream().limit(RESULTATS_MAXIMUM).toList();
        }
        String aiguille = critere.toLowerCase();
        return identites.stream()
                .filter(identite -> correspond(identite, aiguille))
                .limit(RESULTATS_MAXIMUM)
                .toList();
    }

    @Override
    public Optional<Usager.Identite> parNam(NumeroAssuranceMaladie nam) {
        if (nam == null) {
            return Optional.empty();
        }
        List<Usager.Identite> identites = estRaccorde()
                ? convertir(interroger("identifier", nam.valeur()))
                : demonstration();

        return identites.stream().filter(identite -> identite.nam().equals(nam)).findFirst();
    }

    @Override
    public String libelleSource() {
        return estRaccorde()
                ? "Dossier clinique informatisé de l'Établissement (FHIR R4)"
                : "Annuaire de démonstration — aucun dossier clinique n'est raccordé";
    }

    private boolean estRaccorde() {
        return !adresse.isBlank();
    }

    private boolean correspond(Usager.Identite identite, String aiguille) {
        return contient(identite.nam().valeur(), aiguille)
                || contient(identite.nom(), aiguille)
                || contient(identite.prenom(), aiguille);
    }

    /** Sans égard à la casse ni aux accents, comme la recherche par nom d'un serveur FHIR : « cote » trouve « Côté ». */
    private static boolean contient(String valeur, String aiguille) {
        return valeur != null && sansAccents(valeur).contains(sansAccents(aiguille));
    }

    private static String sansAccents(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /**
     * Interroge le serveur FHIR.
     *
     * <p>Un dossier clinique injoignable ne doit pas faire tomber l'écran d'inscription : l'échec
     * est journalisé et la recherche rend une liste vide, ce que l'écran présente comme « aucun
     * résultat » plutôt que comme une panne. L'équipe garde alors les deux autres voies — fichier et
     * saisie — au lieu d'être bloquée.
     */
    private JsonNode interroger(String parametre, String valeur) {
        try {
            // Le critère cherché — un NAM ou un nom — n'est pas journalisé : seul le paramètre l'est
            // (ADR-0031). La trace de qui a cherché qui est au journal d'utilisation.
            JOURNAL.info("Recherche au dossier clinique {} (paramètre {})", adresse, parametre);
            return client.get()
                    .uri(adresse + "/Patient", uri -> uri.queryParam(parametre, valeur).build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RuntimeException injoignable) {
            // La nature de l'échec seulement : le message d'un client HTTP cite l'adresse demandée,
            // critère de recherche compris.
            JOURNAL.warn("Dossier clinique injoignable : {}", injoignable.getClass().getSimpleName());
            return null;
        }
    }

    private List<Usager.Identite> convertir(JsonNode bundle) {
        if (bundle == null || !bundle.has("entry")) {
            return List.of();
        }

        List<Usager.Identite> identites = new ArrayList<>();
        for (JsonNode entree : bundle.get("entry")) {
            versIdentite(entree.path("resource")).ifPresent(identites::add);
        }
        return identites;
    }

    /**
     * Convertit une ressource {@code Patient} en identité.
     *
     * <p>Une ressource dont le numéro d'assurance maladie est absent ou invalide est
     * <strong>écartée</strong>, sans faire échouer les autres : un dossier clinique contient des
     * personnes hors régime, et refuser tout le lot pour une ligne priverait l'équipe des autres.
     */
    private Optional<Usager.Identite> versIdentite(JsonNode patient) {
        try {
            String nam = numeroAssuranceMaladie(patient);
            if (nam == null) {
                return Optional.empty();
            }

            JsonNode nom = premierNom(patient);
            return Optional.of(new Usager.Identite(
                    new NumeroAssuranceMaladie(nam),
                    nom.path("family").asText(null),
                    nom.path("given").isArray() && !nom.path("given").isEmpty()
                            ? nom.path("given").get(0).asText(null) : null,
                    dateDeNaissance(patient),
                    telecom(patient, "phone"),
                    telecom(patient, "email")));
        } catch (RuntimeException inexploitable) {
            JOURNAL.warn("Ressource Patient écartée : {}", inexploitable.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /** Le NAM est porté par un identifiant de type « JHN » — <em>jurisdictional health number</em>. */
    private static String numeroAssuranceMaladie(JsonNode patient) {
        for (JsonNode identifiant : patient.path("identifier")) {
            for (JsonNode codage : identifiant.path("type").path("coding")) {
                if ("JHN".equalsIgnoreCase(codage.path("code").asText(""))) {
                    return identifiant.path("value").asText(null);
                }
            }
        }
        return null;
    }

    private static JsonNode premierNom(JsonNode patient) {
        for (JsonNode nom : patient.path("name")) {
            if ("official".equals(nom.path("use").asText(""))) {
                return nom;
            }
        }
        return patient.path("name").isArray() && !patient.path("name").isEmpty()
                ? patient.path("name").get(0)
                : patient.path("name");
    }

    private static LocalDate dateDeNaissance(JsonNode patient) {
        String valeur = patient.path("birthDate").asText(null);
        return valeur == null || valeur.isBlank() ? null : LocalDate.parse(valeur);
    }

    private static String telecom(JsonNode patient, String systeme) {
        for (JsonNode contact : patient.path("telecom")) {
            if (systeme.equals(contact.path("system").asText(""))) {
                return contact.path("value").asText(null);
            }
        }
        return null;
    }

    private List<Usager.Identite> demonstration() {
        try {
            return convertir(json.readTree(BUNDLE_DEMONSTRATION));
        } catch (com.fasterxml.jackson.core.JsonProcessingException illisible) {
            JOURNAL.error("Annuaire de démonstration illisible", illisible);
            return List.of();
        }
    }

    /**
     * Annuaire de démonstration, au format d'un {@code Bundle} FHIR de recherche.
     *
     * <p>Les numéros d'assurance maladie sont <strong>valides au sens du chiffre de contrôle</strong> :
     * un jeu de démonstration qui ne passerait pas la validation du domaine ferait échouer la
     * démonstration elle-même, et ferait douter de la validation plutôt que du jeu.
     */
    private static final String BUNDLE_DEMONSTRATION = """
            {"resourceType":"Bundle","type":"searchset","entry":[
              {"resource":{"resourceType":"Patient","id":"dci-1",
                "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"TREL48031212"}],
                "name":[{"use":"official","family":"Tremblay","given":["Louise"]}],
                "gender":"female","birthDate":"1948-03-12",
                "telecom":[{"system":"phone","value":"418-555-0148"}]}},
              {"resource":{"resourceType":"Patient","id":"dci-2",
                "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"GAGR52110518"}],
                "name":[{"use":"official","family":"Gagnon","given":["Robert"]}],
                "gender":"male","birthDate":"1952-11-05",
                "telecom":[{"system":"phone","value":"418-555-0152"}]}},
              {"resource":{"resourceType":"Patient","id":"dci-3",
                "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"BOUS73062012"}],
                "name":[{"use":"official","family":"Boucher","given":["Sophie"]}],
                "gender":"female","birthDate":"1973-06-20",
                "telecom":[{"system":"phone","value":"581-555-0173"}]}},
              {"resource":{"resourceType":"Patient","id":"dci-4",
                "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"COTM60071513"}],
                "name":[{"use":"official","family":"Côté","given":["Marguerite"]}],
                "gender":"female","birthDate":"1960-07-15",
                "telecom":[{"system":"phone","value":"418-555-0160"}]}},
              {"resource":{"resourceType":"Patient","id":"dci-5",
                "identifier":[{"type":{"coding":[{"code":"JHN"}]},"value":"ROYN90101013"}],
                "name":[{"use":"official","family":"Roy","given":["Nathalie"]}],
                "gender":"female","birthDate":"1990-10-10",
                "telecom":[{"system":"phone","value":"581-555-0190"},
                           {"system":"email","value":"n.roy@example.test"}]}}
            ]}
            """;
}
